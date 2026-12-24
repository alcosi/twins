package org.twins.core.service.twinclass;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.apache.commons.collections4.CollectionUtils;
import org.cambium.common.StringList;
import org.cambium.common.exception.ServiceException;
import org.springframework.stereotype.Service;
import org.twins.core.dao.twinclass.TwinClassSearchEntity;
import org.twins.core.dao.twinclass.TwinClassSearchPredicateEntity;
import org.twins.core.service.EntityExportService;

@Service
@RequiredArgsConstructor
public class TwinClassSearchConfigExportService extends EntityExportService<TwinClassSearchEntity> {
    private final TwinClassSearchConfigService twinClassSearchConfigService;
    private final TwinClassSearchPredicateExportService twinClassSearchPredicateExportService;

    public String exportToSql(Collection<UUID> ids, boolean includePredicates) throws ServiceException {
        return exportCollectionToSql(twinClassSearchConfigService.findEntitiesSafe(ids).getCollection(), includePredicates);
    }

    @Override
    public String exportCollectionToSql(Collection<TwinClassSearchEntity> entities) throws ServiceException {
        return exportCollectionToSql(entities, true);
    }

    /** FK-safe order: search header → predicates. No i18n fields in these tables. */
    public String exportCollectionToSql(Collection<TwinClassSearchEntity> entities, boolean includePredicates) throws ServiceException {
        if (CollectionUtils.isEmpty(entities))
            return "";
        var sqlParts = new StringList();
        sqlParts.addNotBlank(buildUpsertsSorted(entities, TwinClassSearchEntity::getId));
        if (includePredicates) {
            twinClassSearchConfigService.loadPredicateKit(entities);
            List<TwinClassSearchPredicateEntity> children = new ArrayList<>();
            for (TwinClassSearchEntity entity : entities) {
                if (entity.getPredicateKit() != null)
                    children.addAll(entity.getPredicateKit().getCollection());
            }
            sqlParts.addNotBlank(twinClassSearchPredicateExportService.exportCollectionToSql(children));
        }
        return String.join("\n", sqlParts);
    }
}
