package org.twins.core.service.search;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.apache.commons.collections4.CollectionUtils;
import org.cambium.common.StringList;
import org.cambium.common.exception.ServiceException;
import org.springframework.stereotype.Service;
import org.twins.core.dao.search.TwinSearchEntity;
import org.twins.core.dao.search.TwinSearchPredicateEntity;
import org.twins.core.dao.search.TwinSearchSortEntity;
import org.twins.core.service.EntityExportService;
import org.twins.core.service.twin.TwinSearchConfigService;

@Service
@RequiredArgsConstructor
public class TwinSearchConfigExportService extends EntityExportService<TwinSearchEntity> {
    private final TwinSearchConfigService twinSearchConfigService;
    private final TwinSearchPredicateExportService twinSearchPredicateExportService;
    private final TwinSearchSortExportService twinSearchSortExportService;
    private final TwinSearchPredicateService twinSearchPredicateService;
    private final TwinSearchSortService twinSearchSortService;
    private final TwinSearchAliasExportService twinSearchAliasExportService;

    public String exportToSql(Collection<UUID> ids, boolean includePredicates, boolean includeSorts, boolean includeAliases) throws ServiceException {
        return exportCollectionToSql(twinSearchConfigService.findEntitiesSafe(ids).getCollection(), includePredicates, includeSorts, includeAliases);
    }

    @Override
    public String exportCollectionToSql(Collection<TwinSearchEntity> entities) throws ServiceException {
        return exportCollectionToSql(entities, true, true, true);
    }

    /** FK-safe order: aliases → search header → predicates → sorts. No i18n fields in these tables. */
    public String exportCollectionToSql(Collection<TwinSearchEntity> entities, boolean includePredicates, boolean includeSorts, boolean includeAliases) throws ServiceException {
        if (CollectionUtils.isEmpty(entities))
            return "";
        var sqlParts = new StringList();
        if (includeAliases) {
            // aliases first: twin_search.twin_search_alias_id references them
            Set<UUID> aliasIds = entities.stream()
                    .map(TwinSearchEntity::getTwinSearchAliasId)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toSet());
            if (!aliasIds.isEmpty())
                sqlParts.addNotBlank(twinSearchAliasExportService.exportToSql(aliasIds));
        }
        sqlParts.addNotBlank(buildUpsertsSorted(entities, TwinSearchEntity::getId));
        if (includePredicates) {
            twinSearchPredicateService.loadPredicates(entities);
            List<TwinSearchPredicateEntity> children = new ArrayList<>();
            for (TwinSearchEntity entity : entities) {
                if (entity.getSearchPredicateKit() != null)
                    children.addAll(entity.getSearchPredicateKit().getCollection());
            }
            sqlParts.addNotBlank(twinSearchPredicateExportService.exportCollectionToSql(children));
        }
        if (includeSorts) {
            twinSearchSortService.loadSorts(entities);
            List<TwinSearchSortEntity> children = new ArrayList<>();
            for (TwinSearchEntity entity : entities) {
                if (entity.getSortKit() != null)
                    children.addAll(entity.getSortKit().getCollection());
            }
            sqlParts.addNotBlank(twinSearchSortExportService.exportCollectionToSql(children));
        }
        return String.join("\n", sqlParts);
    }
}
