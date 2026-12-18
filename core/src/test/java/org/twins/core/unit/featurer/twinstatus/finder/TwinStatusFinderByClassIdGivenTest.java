package org.twins.core.unit.featurer.twinstatus.finder;

import org.cambium.common.exception.ServiceException;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.twins.core.base.BaseUnitTest;
import org.twins.core.domain.search.TwinStatusSearch;
import org.twins.core.featurer.twinstatus.finder.TwinStatusFinderByClassIdGiven;

import java.util.Map;
import java.util.Properties;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class TwinStatusFinderByClassIdGivenTest extends BaseUnitTest {

    private final TwinStatusFinderByClassIdGiven finder = new TwinStatusFinderByClassIdGiven();

    @Nested
    class ConcatSearch {

        @Test
        void concatSearch_addsClassIdsToMap() throws ServiceException {
            UUID classId = UUID.fromString("7c027b60-0f6c-445c-9889-8ee3855d2c59");
            Properties properties = new Properties();
            properties.put("classIds", classId.toString());

            TwinStatusSearch search = new TwinStatusSearch();
            finder.concatSearch(properties, search, Map.of());

            assertNotNull(search.getTwinClassIdMap());
            assertEquals(Boolean.FALSE, search.getTwinClassIdMap().get(classId));
            assertNull(search.getTwinClassIdExcludeMap());
        }

        @Test
        void concatSearch_excludeAndSearchExtends() throws ServiceException {
            UUID classId = UUID.fromString("458c6d7d-99c8-4d87-89c6-2f72d0f5d673");
            Properties properties = new Properties();
            properties.put("classIds", classId.toString());
            properties.put("exclude", "true");
            properties.put("searchExtends", "true");

            TwinStatusSearch search = new TwinStatusSearch();
            finder.concatSearch(properties, search, Map.of());

            assertNull(search.getTwinClassIdMap());
            assertNotNull(search.getTwinClassIdExcludeMap());
            assertEquals(Boolean.TRUE, search.getTwinClassIdExcludeMap().get(classId));
        }
    }
}
