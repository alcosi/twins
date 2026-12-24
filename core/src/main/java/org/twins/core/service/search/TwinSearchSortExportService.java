package org.twins.core.service.search;

import java.util.Collection;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.apache.commons.collections4.CollectionUtils;
import org.cambium.common.exception.ServiceException;
import org.springframework.stereotype.Service;
import org.twins.core.dao.search.TwinSearchSortEntity;
import org.twins.core.service.EntityExportService;

@Service
@RequiredArgsConstructor
public class TwinSearchSortExportService extends EntityExportService<TwinSearchSortEntity> {
    private final TwinSearchSortService twinSearchSortService;

    public String exportToSql(Collection<UUID> ids) throws ServiceException {
        return exportCollectionToSql(twinSearchSortService.findEntitiesSafe(ids).getCollection());
    }

    /** twin_search_sort has no i18n fields: the export is the entity rows only. */
    @Override
    public String exportCollectionToSql(Collection<TwinSearchSortEntity> entities) throws ServiceException {
        if (CollectionUtils.isEmpty(entities))
            return "";
        return buildUpsertsSorted(entities, TwinSearchSortEntity::getId);
    }
}
