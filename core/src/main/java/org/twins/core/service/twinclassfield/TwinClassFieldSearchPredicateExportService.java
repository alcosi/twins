package org.twins.core.service.twinclassfield;

import java.util.Collection;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.apache.commons.collections4.CollectionUtils;
import org.cambium.common.exception.ServiceException;
import org.springframework.stereotype.Service;
import org.twins.core.dao.twinclass.TwinClassFieldSearchPredicateEntity;
import org.twins.core.service.EntityExportService;

@Service
@RequiredArgsConstructor
public class TwinClassFieldSearchPredicateExportService extends EntityExportService<TwinClassFieldSearchPredicateEntity> {
    private final TwinClassFieldSearchPredicateService twinClassFieldSearchPredicateService;

    public String exportToSql(Collection<UUID> ids) throws ServiceException {
        return exportCollectionToSql(twinClassFieldSearchPredicateService.findEntitiesSafe(ids).getCollection());
    }

    /** twin_class_field_search_predicate has no i18n fields: the export is the entity rows only. */
    @Override
    public String exportCollectionToSql(Collection<TwinClassFieldSearchPredicateEntity> entities) throws ServiceException {
        if (CollectionUtils.isEmpty(entities))
            return "";
        return buildUpsertsSorted(entities, TwinClassFieldSearchPredicateEntity::getId);
    }
}
