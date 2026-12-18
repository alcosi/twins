package org.twins.core.unit.featurer.datalist.finder;

import org.cambium.common.exception.ServiceException;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.twins.core.base.BaseUnitTest;
import org.twins.core.domain.search.DataListOptionSearch;
import org.twins.core.featurer.datalist.finder.DataListOptionFinderByDataListIdGiven;

import java.util.Map;
import java.util.Properties;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class DataListOptionFinderByDataListIdGivenTest extends BaseUnitTest {

    private final DataListOptionFinderByDataListIdGiven finder = new DataListOptionFinderByDataListIdGiven();

    @Nested
    class ConcatSearch {

        @Test
        void concatSearch_addsDataListIds() throws ServiceException {
            UUID listId = UUID.fromString("a639c9f7-91b7-458e-819d-85b44e747943");
            Properties properties = new Properties();
            properties.put("dataListIds", listId.toString());

            DataListOptionSearch search = new DataListOptionSearch();
            finder.concatSearch(properties, search, Map.of());

            assertNotNull(search.getDataListIdList());
            assertTrue(search.getDataListIdList().contains(listId));
            assertNull(search.getDataListIdExcludeList());
        }

        @Test
        void concatSearch_excludeAddsToExcludeList() throws ServiceException {
            UUID listId = UUID.fromString("56d7e32d-7b00-4992-84b0-17042f8ff6ad");
            Properties properties = new Properties();
            properties.put("dataListIds", listId.toString());
            properties.put("exclude", "true");

            DataListOptionSearch search = new DataListOptionSearch();
            finder.concatSearch(properties, search, Map.of());

            assertNull(search.getDataListIdList());
            assertNotNull(search.getDataListIdExcludeList());
            assertTrue(search.getDataListIdExcludeList().contains(listId));
        }
    }
}
