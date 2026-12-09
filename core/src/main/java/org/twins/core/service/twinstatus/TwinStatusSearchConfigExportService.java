package org.twins.core.service.twinstatus;

import lombok.RequiredArgsConstructor;
import org.cambium.common.StringList;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.util.CollectionUtils;
import org.springframework.stereotype.Service;
import org.twins.core.dao.twin.TwinStatusSearchEntity;
import org.twins.core.dao.twin.TwinStatusSearchPredicateEntity;
import org.twins.core.dao.twin.TwinStatusSearchPredicateRepository;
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
public class TwinStatusSearchConfigExportService extends EntityExportService<TwinStatusSearchEntity> {
    private final TwinStatusSearchPredicateRepository twinStatusSearchPredicateRepository;

    @Override
    public String exportCollectionToSql(Collection<TwinStatusSearchEntity> searches) throws ServiceException {
        if (CollectionUtils.isEmpty(searches)) {
            return "";
        }
        var sqlParts = new StringList();
        sqlParts.addNotBlank(buildInsertsSorted(searches, TwinStatusSearchEntity::getId));
        List<UUID> searchIds = searches.stream().map(TwinStatusSearchEntity::getId).toList();
        sqlParts.addNotBlank(buildInsertsSorted(
                twinStatusSearchPredicateRepository.findByTwinStatusSearchIdIn(searchIds),
                TwinStatusSearchPredicateEntity::getId));
        return String.join("\n", sqlParts);
    }
}
