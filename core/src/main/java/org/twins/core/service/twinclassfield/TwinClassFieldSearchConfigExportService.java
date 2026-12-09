package org.twins.core.service.twinclassfield;

import lombok.RequiredArgsConstructor;
import org.cambium.common.StringList;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.util.CollectionUtils;
import org.springframework.stereotype.Service;
import org.twins.core.dao.twinclass.TwinClassFieldSearchEntity;
import org.twins.core.dao.twinclass.TwinClassFieldSearchPredicateEntity;
import org.twins.core.dao.twinclass.TwinClassFieldSearchPredicateRepository;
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
public class TwinClassFieldSearchConfigExportService extends EntityExportService<TwinClassFieldSearchEntity> {
    private final TwinClassFieldSearchPredicateRepository fieldSearchPredicateRepository;

    @Override
    public String exportCollectionToSql(Collection<TwinClassFieldSearchEntity> searches) throws ServiceException {
        if (CollectionUtils.isEmpty(searches)) {
            return "";
        }
        var sqlParts = new StringList();
        sqlParts.addNotBlank(buildInsertsSorted(searches, TwinClassFieldSearchEntity::getId));
        List<UUID> searchIds = searches.stream().map(TwinClassFieldSearchEntity::getId).toList();
        sqlParts.addNotBlank(buildInsertsSorted(
                fieldSearchPredicateRepository.findByTwinClassFieldSearchIdIn(searchIds),
                TwinClassFieldSearchPredicateEntity::getId));
        return String.join("\n", sqlParts);
    }
}
