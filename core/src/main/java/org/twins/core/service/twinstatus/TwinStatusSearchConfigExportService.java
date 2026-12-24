package org.twins.core.service.twinstatus;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.apache.commons.collections4.CollectionUtils;
import org.cambium.common.StringList;
import org.cambium.common.exception.ServiceException;
import org.springframework.stereotype.Service;
import org.twins.core.dao.twin.TwinStatusSearchEntity;
import org.twins.core.dao.twin.TwinStatusSearchPredicateEntity;
import org.twins.core.service.EntityExportService;

@Service
@RequiredArgsConstructor
public class TwinStatusSearchConfigExportService extends EntityExportService<TwinStatusSearchEntity> {
    private final TwinStatusSearchConfigService twinStatusSearchConfigService;
    private final TwinStatusSearchPredicateExportService twinStatusSearchPredicateExportService;

    public String exportToSql(Collection<UUID> ids, boolean includePredicates) throws ServiceException {
        return exportCollectionToSql(twinStatusSearchConfigService.findEntitiesSafe(ids).getCollection(), includePredicates);
    }

    @Override
    public String exportCollectionToSql(Collection<TwinStatusSearchEntity> entities) throws ServiceException {
        return exportCollectionToSql(entities, true);
    }

    /** FK-safe order: search header → predicates. No i18n fields in these tables. */
    public String exportCollectionToSql(Collection<TwinStatusSearchEntity> entities, boolean includePredicates) throws ServiceException {
        if (CollectionUtils.isEmpty(entities))
            return "";
        var sqlParts = new StringList();
        sqlParts.addNotBlank(buildUpsertsSorted(entities, TwinStatusSearchEntity::getId));
        if (includePredicates) {
            twinStatusSearchConfigService.loadPredicateKit(entities);
            List<TwinStatusSearchPredicateEntity> children = new ArrayList<>();
            for (TwinStatusSearchEntity entity : entities) {
                if (entity.getPredicateKit() != null)
                    children.addAll(entity.getPredicateKit().getCollection());
            }
            sqlParts.addNotBlank(twinStatusSearchPredicateExportService.exportCollectionToSql(children));
        }
        return String.join("\n", sqlParts);
    }
}
