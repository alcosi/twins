package org.twins.core.service.twin;

import org.cambium.common.pagination.SimplePagination;
import org.cambium.common.util.PaginationUtils;
import org.junit.jupiter.api.Test;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.domain.search.TwinSort;
import org.twins.core.enums.SortDirection;
import org.twins.core.enums.consts.SystemIds;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TwinSearchPaginationSortTest {

    @Test
    void sortAscTrue_mapsToCreatedAtAscending() {
        SimplePagination pagination = new SimplePagination()
                .setSort(PaginationUtils.sortType(true, TwinEntity.Fields.createdAt));

        Map<TwinSort, SortDirection> sorts = TwinSearchService.sortsFromPagination(pagination);

        assertEquals(SortDirection.ASC, TwinSearchService.createdAtDirection(sorts));
        assertEquals(SystemIds.TwinClassField.Base.CREATED_AT,
                sorts.keySet().iterator().next().getTwinClassFieldId());
    }

    @Test
    void sortAscFalse_mapsToCreatedAtDescending() {
        SimplePagination pagination = new SimplePagination()
                .setSort(PaginationUtils.sortType(false, TwinEntity.Fields.createdAt));

        Map<TwinSort, SortDirection> sorts = TwinSearchService.sortsFromPagination(pagination);

        assertEquals(SortDirection.DESC, TwinSearchService.createdAtDirection(sorts));
    }

    @Test
    void missingSort_keepsNewestFirstDefault() {
        assertTrue(TwinSearchService.sortsFromPagination(new SimplePagination()).isEmpty());
        assertEquals(SortDirection.DESC, TwinSearchService.createdAtDirection(Map.of()));
        assertEquals(SortDirection.DESC, TwinSearchService.createdAtDirection(null));
    }
}
