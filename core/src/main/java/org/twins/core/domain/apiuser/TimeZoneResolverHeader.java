package org.twins.core.domain.apiuser;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.twins.core.service.HttpRequestService;

import java.time.DateTimeException;
import java.time.ZoneId;
import java.time.ZoneOffset;

/**
 * Client time zone from the TimeZone header. The gateway passes the frontends'
 * x-timezone-offset value through, so the header carries a minutes offset from UTC
 * (east positive, e.g. 180 for UTC+3) or, tolerantly, an ISO offset string (+03:00)
 * or an IANA zone name (Europe/Minsk). Anything missing/unparseable (or no web
 * context) falls back to the server default zone.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class TimeZoneResolverHeader implements TimeZoneResolver {
    final HttpRequestService httpRequestService;

    @Override
    public ZoneId resolveCurrentTimeZone() {
        try {
            String timeZoneHeader = httpRequestService.getTimeZoneFromRequest();
            if (timeZoneHeader != null && !timeZoneHeader.isBlank()) {
                ZoneId zone = parseTimeZone(timeZoneHeader);
                if (zone != null)
                    return zone;
                log.warn("Incorrect {} header[{}], fallback to server default zone", HttpRequestService.HEADER_TIME_ZONE, timeZoneHeader);
            }
        } catch (Throwable t) {
            log.warn("Time zone header is not accessible (no web context?), fallback to server default zone");
        }
        return ZoneId.systemDefault();
    }

    /**
     * Tolerant header parsing: minutes offset from UTC (east positive) first, then ISO
     * offset string, then IANA zone; null when nothing matches.
     */
    static ZoneId parseTimeZone(String value) {
        if (value == null || value.isBlank())
            return null;
        String v = value.trim();
        if (v.matches("[+-]?\\d{1,5}")) {
            try {
                return ZoneOffset.ofTotalSeconds(Integer.parseInt(v) * 60);
            } catch (DateTimeException ignored) {
                return null;
            }
        }
        try {
            return ZoneOffset.of(v);
        } catch (DateTimeException ignored) {
            // not an offset string, try IANA zone below
        }
        try {
            return ZoneId.of(v);
        } catch (DateTimeException e) {
            return null;
        }
    }
}
