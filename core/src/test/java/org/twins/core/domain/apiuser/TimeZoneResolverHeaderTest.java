package org.twins.core.domain.apiuser;

import org.junit.jupiter.api.Test;

import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class TimeZoneResolverHeaderTest {
    @Test
    void minutesOffsetIsEastPositive() {
        assertEquals(ZoneOffset.ofTotalSeconds(3 * 3600), TimeZoneResolverHeader.parseTimeZone("180"));
        assertEquals(ZoneOffset.ofTotalSeconds(-2 * 3600), TimeZoneResolverHeader.parseTimeZone("-120"));
        assertEquals(ZoneOffset.UTC, TimeZoneResolverHeader.parseTimeZone("0"));
    }

    @Test
    void isoOffsetStringsParse() {
        assertEquals(ZoneOffset.of("+03:00"), TimeZoneResolverHeader.parseTimeZone("+03:00"));
        assertEquals(ZoneOffset.of("-05:00"), TimeZoneResolverHeader.parseTimeZone("-05:00"));
        assertEquals(ZoneOffset.UTC, TimeZoneResolverHeader.parseTimeZone("Z"));
    }

    @Test
    void ianaZoneParses() {
        assertEquals(ZoneId.of("Europe/Minsk"), TimeZoneResolverHeader.parseTimeZone("Europe/Minsk"));
    }

    @Test
    void garbageAndBlankAreNull() {
        assertNull(TimeZoneResolverHeader.parseTimeZone("Minsk/Nowhere"));
        assertNull(TimeZoneResolverHeader.parseTimeZone("180x"));
        assertNull(TimeZoneResolverHeader.parseTimeZone(""));
        assertNull(TimeZoneResolverHeader.parseTimeZone("  "));
        assertNull(TimeZoneResolverHeader.parseTimeZone(null));
    }
}
