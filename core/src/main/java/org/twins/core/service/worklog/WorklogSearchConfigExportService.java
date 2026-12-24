package org.twins.core.service.worklog;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.apache.commons.collections4.CollectionUtils;
import org.cambium.common.StringList;
import org.cambium.common.exception.ServiceException;
import org.springframework.stereotype.Service;
import org.twins.core.dao.worklog.WorklogSearchEntity;
import org.twins.core.dao.worklog.WorklogSearchPredicateEntity;
import org.twins.core.service.EntityExportService;

@Service
@RequiredArgsConstructor
public class WorklogSearchConfigExportService extends EntityExportService<WorklogSearchEntity> {
    private final WorklogSearchConfigService worklogSearchConfigService;
    private final WorklogSearchPredicateExportService worklogSearchPredicateExportService;

    public String exportToSql(Collection<UUID> ids, boolean includePredicates) throws ServiceException {
        return exportCollectionToSql(worklogSearchConfigService.findEntitiesSafe(ids).getCollection(), includePredicates);
    }

    @Override
    public String exportCollectionToSql(Collection<WorklogSearchEntity> entities) throws ServiceException {
        return exportCollectionToSql(entities, true);
    }

    /** FK-safe order: search header → predicates. No i18n fields in these tables. */
    public String exportCollectionToSql(Collection<WorklogSearchEntity> entities, boolean includePredicates) throws ServiceException {
        if (CollectionUtils.isEmpty(entities))
            return "";
        var sqlParts = new StringList();
        sqlParts.addNotBlank(buildUpsertsSorted(entities, WorklogSearchEntity::getId));
        if (includePredicates) {
            worklogSearchConfigService.loadPredicateKit(entities);
            List<WorklogSearchPredicateEntity> children = new ArrayList<>();
            for (WorklogSearchEntity entity : entities) {
                if (entity.getPredicateKit() != null)
                    children.addAll(entity.getPredicateKit().getCollection());
            }
            sqlParts.addNotBlank(worklogSearchPredicateExportService.exportCollectionToSql(children));
        }
        return String.join("\n", sqlParts);
    }
}
