package org.twins.core.mappers.rest.twin;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.domain.search.TwinSort;
import org.twins.core.dto.rest.twin.TwinSortDTOv1;
import org.twins.core.mappers.rest.SortDTOReverseMapper;

/**
 * Twin sorts by twin class field id (not by an enum) — the map key is the {@link TwinSort} carrying
 * that id, consumed by {@code TwinSearchService.createSortSpecification(TwinSort, SortDirection, Locale)}.
 * The key's field metadata stays null here; it is batch-filled downstream (preloadSortFields).
 */
@Component
@RequiredArgsConstructor
public class TwinSortDTOReverseMapperV2 extends SortDTOReverseMapper<TwinSortDTOv1, TwinSort> {
    @Override
    protected TwinSort sortField(TwinSortDTOv1 dto) {
        return new TwinSort().setTwinClassFieldId(dto.getTwinClassFieldId());
    }
}
