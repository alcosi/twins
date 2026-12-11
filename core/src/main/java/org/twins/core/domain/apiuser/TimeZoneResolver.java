package org.twins.core.domain.apiuser;

import java.time.ZoneId;

public interface TimeZoneResolver {
    ZoneId resolveCurrentTimeZone();
}
