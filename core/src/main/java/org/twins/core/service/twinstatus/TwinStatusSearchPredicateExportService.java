package org.twins.core.service.twinstatus;

import java.util.Collection;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.apache.commons.collections4.CollectionUtils;
import org.cambium.common.exception.ServiceException;
import org.springframework.stereotype.Service;
import org.twins.core.dao.twin.TwinStatusSearchPredicateEntity;
import org.twins.core.service.EntityExportService;

@Service
@RequiredArgsConstructor
public class TwinStatusSearchPredicateExportService extends EntityExportService<TwinStatusSearchPredicateEntity> {
    private final TwinStatusSearchPredicateService twinStatusSearchPredicateService;

    public String exportToSql(Collection<UUID> ids) throws ServiceException {
        return exportCollectionToSql(twinStatusSearchPredicateService.findEntitiesSafe(ids).getCollection());
    }

    /** twin_status_search_predicate has no i18n fields: the export is the entity rows only. */
    @Override
    public String exportCollectionToSql(Collection<TwinStatusSearchPredicateEntity> entities) throws ServiceException {
        if (CollectionUtils.isEmpty(entities))
            return "";
        return buildUpsertsSorted(entities, TwinStatusSearchPredicateEntity::getId);
    }
}
