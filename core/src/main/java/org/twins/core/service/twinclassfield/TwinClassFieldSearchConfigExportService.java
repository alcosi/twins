package org.twins.core.service.twinclassfield;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.apache.commons.collections4.CollectionUtils;
import org.cambium.common.StringList;
import org.cambium.common.exception.ServiceException;
import org.springframework.stereotype.Service;
import org.twins.core.dao.twinclass.TwinClassFieldSearchEntity;
import org.twins.core.dao.twinclass.TwinClassFieldSearchPredicateEntity;
import org.twins.core.service.EntityExportService;

@Service
@RequiredArgsConstructor
public class TwinClassFieldSearchConfigExportService extends EntityExportService<TwinClassFieldSearchEntity> {
    private final TwinClassFieldSearchConfigService twinClassFieldSearchConfigService;
    private final TwinClassFieldSearchPredicateExportService twinClassFieldSearchPredicateExportService;

    public String exportToSql(Collection<UUID> ids, boolean includePredicates) throws ServiceException {
        return exportCollectionToSql(twinClassFieldSearchConfigService.findEntitiesSafe(ids).getCollection(), includePredicates);
    }

    @Override
    public String exportCollectionToSql(Collection<TwinClassFieldSearchEntity> entities) throws ServiceException {
        return exportCollectionToSql(entities, true);
    }

    /** FK-safe order: search header → predicates. No i18n fields in these tables. */
    public String exportCollectionToSql(Collection<TwinClassFieldSearchEntity> entities, boolean includePredicates) throws ServiceException {
        if (CollectionUtils.isEmpty(entities))
            return "";
        var sqlParts = new StringList();
        sqlParts.addNotBlank(buildUpsertsSorted(entities, TwinClassFieldSearchEntity::getId));
        if (includePredicates) {
            twinClassFieldSearchConfigService.loadPredicateKit(entities);
            List<TwinClassFieldSearchPredicateEntity> children = new ArrayList<>();
            for (TwinClassFieldSearchEntity entity : entities) {
                if (entity.getPredicateKit() != null)
                    children.addAll(entity.getPredicateKit().getCollection());
            }
            sqlParts.addNotBlank(twinClassFieldSearchPredicateExportService.exportCollectionToSql(children));
        }
        return String.join("\n", sqlParts);
    }
}
