package org.twins.core.service.twin;

import lombok.RequiredArgsConstructor;
import org.cambium.common.StringList;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.util.CollectionUtils;
import org.springframework.stereotype.Service;
import org.twins.core.dao.search.*;
import org.twins.core.service.EntityExportService;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * Exports twin configured searches (header + predicate + sort rows) as id-stable SQL INSERTs,
 * suitable for copying a configuration between environments.
 */
@Service
@RequiredArgsConstructor
public class TwinSearchConfigExportService extends EntityExportService<TwinSearchEntity> {
    private final TwinSearchPredicateRepository twinSearchPredicateRepository;
    private final TwinSearchSortRepository twinSearchSortRepository;

    @Override
    public String exportCollectionToSql(Collection<TwinSearchEntity> searches) throws ServiceException {
        if (CollectionUtils.isEmpty(searches)) {
            return "";
        }
        var sqlParts = new StringList();
        sqlParts.addNotBlank(buildInsertsSorted(searches, TwinSearchEntity::getId));
        List<UUID> searchIds = searches.stream().map(TwinSearchEntity::getId).toList();
        sqlParts.addNotBlank(buildInsertsSorted(
                twinSearchPredicateRepository.findByTwinSearchIdIn(searchIds),
                TwinSearchPredicateEntity::getId));
        sqlParts.addNotBlank(buildInsertsSorted(
                twinSearchSortRepository.findByTwinSearchIdInOrderByOrderAsc(searchIds),
                TwinSearchSortEntity::getId));
        return String.join("\n", sqlParts);
    }
}
