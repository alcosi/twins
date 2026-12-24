package org.twins.core.service.worklog;

import java.util.Collection;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.apache.commons.collections4.CollectionUtils;
import org.cambium.common.exception.ServiceException;
import org.springframework.stereotype.Service;
import org.twins.core.dao.worklog.WorklogSearchPredicateEntity;
import org.twins.core.service.EntityExportService;

@Service
@RequiredArgsConstructor
public class WorklogSearchPredicateExportService extends EntityExportService<WorklogSearchPredicateEntity> {
    private final WorklogSearchPredicateService worklogSearchPredicateService;

    public String exportToSql(Collection<UUID> ids) throws ServiceException {
        return exportCollectionToSql(worklogSearchPredicateService.findEntitiesSafe(ids).getCollection());
    }

    /** worklog_search_predicate has no i18n fields: the export is the entity rows only. */
    @Override
    public String exportCollectionToSql(Collection<WorklogSearchPredicateEntity> entities) throws ServiceException {
        if (CollectionUtils.isEmpty(entities))
            return "";
        return buildUpsertsSorted(entities, WorklogSearchPredicateEntity::getId);
    }
}
