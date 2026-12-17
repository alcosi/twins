package org.twins.core.service.twin;

import org.cambium.common.exception.ServiceException;
import org.junit.jupiter.api.Test;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.domain.search.TwinSort;
import org.twins.core.enums.SortDirection;
import org.twins.core.enums.consts.SystemIds;

import java.sql.Timestamp;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TwinSearchMergedSortTest {

    private static final TwinEntity OLD = twin("old", 1_000L);
    private static final TwinEntity MID = twin("mid", 2_000L);
    private static final TwinEntity NEW = twin("new", 3_000L);

    @Test
    void noSorts_newestFirst() throws ServiceException {
        assertEquals(List.of(NEW, MID, OLD), sorted(null));
        assertEquals(List.of(NEW, MID, OLD), sorted(Map.of()));
    }

    @Test
    void createdAtAsc_oldestFirst() throws ServiceException {
        assertEquals(List.of(OLD, MID, NEW), sorted(sort(SystemIds.TwinClassField.Base.CREATED_AT, SortDirection.ASC)));
    }

    @Test
    void createdAtDesc_newestFirst() throws ServiceException {
        assertEquals(List.of(NEW, MID, OLD), sorted(sort(SystemIds.TwinClassField.Base.CREATED_AT, SortDirection.DESC)));
    }

    @Test
    void nullValues_goLast() throws ServiceException {
        TwinEntity unnamed = twin(null, 4_000L);
        List<TwinEntity> result = Stream.of(unnamed, MID, OLD)
                .sorted(TwinSearchService.mergedSearchComparator(sort(SystemIds.TwinClassField.Base.NAME, SortDirection.ASC)))
                .toList();
        assertEquals(List.of(MID, OLD, unnamed), result);
    }

    @Test
    void nonColumnField_rejected() {
        assertThrows(ServiceException.class,
                () -> TwinSearchService.mergedSearchComparator(sort(UUID.randomUUID(), SortDirection.ASC)));
    }

    private static List<TwinEntity> sorted(Map<TwinSort, SortDirection> sorts) throws ServiceException {
        return Stream.of(MID, OLD, NEW).sorted(TwinSearchService.mergedSearchComparator(sorts)).toList();
    }

    private static Map<TwinSort, SortDirection> sort(UUID twinClassFieldId, SortDirection direction) {
        Map<TwinSort, SortDirection> sorts = new LinkedHashMap<>();
        sorts.put(new TwinSort().setTwinClassFieldId(twinClassFieldId), direction);
        return sorts;
    }

    private static TwinEntity twin(String name, long createdAt) {
        return new TwinEntity()
                .setId(UUID.randomUUID())
                .setName(name)
                .setCreatedAt(new Timestamp(createdAt));
    }
}
