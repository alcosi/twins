package org.twins.core.featurer.twin.finder;

import org.cambium.common.exception.ServiceException;
import org.junit.jupiter.api.Test;
import org.twins.core.exception.ErrorCodeTwins;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TwinFinderByFieldDateCurrentDateTest {
    private static final LocalDate DAY = LocalDate.of(2026, 11, 26);
    private static final ZoneId ZONE = ZoneId.of("Europe/Minsk");

    @Test
    void startOfDayIsMidnight() throws ServiceException {
        assertEquals(LocalDateTime.of(2026, 11, 26, 0, 0),
                TwinFinderByFieldDateCurrentDate.resolveBound(DAY, TwinFinderByFieldDateCurrentDate.BOUNDARY_START_OF_DAY, ZONE));
    }

    @Test
    void endOfDayIsMaxTime() throws ServiceException {
        assertEquals(LocalDateTime.of(2026, 11, 26, 23, 59, 59, 999_999_999),
                TwinFinderByFieldDateCurrentDate.resolveBound(DAY, TwinFinderByFieldDateCurrentDate.BOUNDARY_END_OF_DAY, ZONE));
    }

    @Test
    void nowIsBetweenBeforeAndAfterInGivenZone() throws ServiceException {
        LocalDateTime before = LocalDateTime.now(ZONE);
        LocalDateTime bound = TwinFinderByFieldDateCurrentDate.resolveBound(DAY, TwinFinderByFieldDateCurrentDate.BOUNDARY_NOW, ZONE);
        LocalDateTime after = LocalDateTime.now(ZONE);
        assertTrue(!bound.isBefore(before) && !bound.isAfter(after));
    }

    @Test
    void unknownBoundaryFails() {
        ServiceException se = assertThrows(ServiceException.class,
                () -> TwinFinderByFieldDateCurrentDate.resolveBound(DAY, "YESTERDAY", ZONE));
        assertEquals(ErrorCodeTwins.TWIN_SEARCH_CONFIG_INCORRECT.getCode(), se.getErrorCode());
    }
}
