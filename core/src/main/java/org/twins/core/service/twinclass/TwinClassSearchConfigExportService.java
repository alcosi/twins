package org.twins.core.service.twinclass;

import lombok.RequiredArgsConstructor;
import org.cambium.common.StringList;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.util.CollectionUtils;
import org.springframework.stereotype.Service;
import org.twins.core.dao.twinclass.TwinClassSearchEntity;
import org.twins.core.dao.twinclass.TwinClassSearchPredicateEntity;
import org.twins.core.dao.twinclass.TwinClassSearchPredicateRepository;
import org.twins.core.service.EntityExportService;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * Exports configured searches (header + predicate rows) as id-stable SQL INSERTs, suitable for
 * copying a configuration between environments.
 */
@Service
@RequiredArgsConstructor
public class TwinClassSearchConfigExportService extends EntityExportService<TwinClassSearchEntity> {
    private final TwinClassSearchPredicateRepository classSearchPredicateRepository;

    @Override
    public String exportCollectionToSql(Collection<TwinClassSearchEntity> searches) throws ServiceException {
        if (CollectionUtils.isEmpty(searches)) {
            return "";
        }
        var sqlParts = new StringList();
        sqlParts.addNotBlank(buildInsertsSorted(searches, TwinClassSearchEntity::getId));
        List<UUID> searchIds = searches.stream().map(TwinClassSearchEntity::getId).toList();
        sqlParts.addNotBlank(buildInsertsSorted(
                classSearchPredicateRepository.findByTwinClassSearchIdIn(searchIds),
                TwinClassSearchPredicateEntity::getId));
        return String.join("\n", sqlParts);
    }
}
