package org.twins.core.service.search;

import java.util.Collection;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.apache.commons.collections4.CollectionUtils;
import org.cambium.common.exception.ServiceException;
import org.springframework.stereotype.Service;
import org.twins.core.dao.search.TwinSearchPredicateEntity;
import org.twins.core.service.EntityExportService;

@Service
@RequiredArgsConstructor
public class TwinSearchPredicateExportService extends EntityExportService<TwinSearchPredicateEntity> {
    private final TwinSearchPredicateService twinSearchPredicateService;

    public String exportToSql(Collection<UUID> ids) throws ServiceException {
        return exportCollectionToSql(twinSearchPredicateService.findEntitiesSafe(ids).getCollection());
    }

    /** twin_search_predicate has no i18n fields: the export is the entity rows only. */
    @Override
    public String exportCollectionToSql(Collection<TwinSearchPredicateEntity> entities) throws ServiceException {
        if (CollectionUtils.isEmpty(entities))
            return "";
        return buildUpsertsSorted(entities, TwinSearchPredicateEntity::getId);
    }
}
