package org.twins.core.service.search;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
        // head searches the exported ones depend on are exported too (with their aliases, predicates and sorts),
        // otherwise the script would not apply to a database that does not have them yet
        Map<UUID, TwinSearchEntity> all = new LinkedHashMap<>();
        for (TwinSearchEntity entity : entities)
            all.put(entity.getId(), entity);
        Set<UUID> missingHeadIds = collectMissingHeadIds(all.values(), all.keySet());
        while (!missingHeadIds.isEmpty()) {
            Collection<TwinSearchEntity> heads = twinSearchConfigService.findEntitiesSafe(missingHeadIds).getCollection();
            for (TwinSearchEntity head : heads)
                all.put(head.getId(), head);
            missingHeadIds = collectMissingHeadIds(heads, all.keySet());
        }
        entities = new ArrayList<>(all.values());
        List<List<TwinSearchEntity>> headLevels = orderByHead(all);
        if (includeAliases) {
            // aliases first: twin_search.twin_search_alias_id references them
            Set<UUID> aliasIds = entities.stream()
                    .map(TwinSearchEntity::getTwinSearchAliasId)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toSet());
            if (!aliasIds.isEmpty())
                sqlParts.addNotBlank(twinSearchAliasExportService.exportToSql(aliasIds));
        }
        // head first: twin_search.head_twin_search_id references another search
        for (List<TwinSearchEntity> level : headLevels)
            sqlParts.addNotBlank(buildUpsertsSorted(level, TwinSearchEntity::getId));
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

    private static Set<UUID> collectMissingHeadIds(Collection<TwinSearchEntity> entities, Set<UUID> knownIds) {
        Set<UUID> missing = new HashSet<>();
        for (TwinSearchEntity entity : entities) {
            if (entity.getHeadTwinSearchId() != null && !knownIds.contains(entity.getHeadTwinSearchId()))
                missing.add(entity.getHeadTwinSearchId());
        }
        return missing;
    }

    /** Groups the searches so that every head search is in an earlier group than the searches that reference it. */
    private static List<List<TwinSearchEntity>> orderByHead(Map<UUID, TwinSearchEntity> all) {
        List<List<TwinSearchEntity>> levels = new ArrayList<>();
        Set<UUID> placed = new HashSet<>();
        while (placed.size() < all.size()) {
            List<TwinSearchEntity> level = new ArrayList<>();
            for (TwinSearchEntity entity : all.values()) {
                if (placed.contains(entity.getId()))
                    continue;
                UUID headId = entity.getHeadTwinSearchId();
                if (headId == null || placed.contains(headId) || headId.equals(entity.getId()))
                    level.add(entity);
            }
            if (level.isEmpty()) { // head cycle: nothing can go first, keep the rest in one group
                for (TwinSearchEntity entity : all.values()) {
                    if (!placed.contains(entity.getId()))
                        level.add(entity);
                }
            }
            for (TwinSearchEntity entity : level)
                placed.add(entity.getId());
            levels.add(level);
        }
        return levels;
    }
}
