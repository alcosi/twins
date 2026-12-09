package org.twins.core.service.datalist;

import lombok.RequiredArgsConstructor;
import org.cambium.common.StringList;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.util.CollectionUtils;
import org.springframework.stereotype.Service;
import org.twins.core.dao.datalist.DataListOptionSearchEntity;
import org.twins.core.dao.datalist.DataListOptionSearchPredicateEntity;
import org.twins.core.dao.datalist.DataListOptionSearchPredicateRepository;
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
public class DataListOptionSearchConfigExportService extends EntityExportService<DataListOptionSearchEntity> {
    private final DataListOptionSearchPredicateRepository dataListOptionSearchPredicateRepository;

    @Override
    public String exportCollectionToSql(Collection<DataListOptionSearchEntity> searches) throws ServiceException {
        if (CollectionUtils.isEmpty(searches)) {
            return "";
        }
        var sqlParts = new StringList();
        sqlParts.addNotBlank(buildInsertsSorted(searches, DataListOptionSearchEntity::getId));
        List<UUID> searchIds = searches.stream().map(DataListOptionSearchEntity::getId).toList();
        sqlParts.addNotBlank(buildInsertsSorted(
                dataListOptionSearchPredicateRepository.findByDataListOptionSearchIdIn(searchIds),
                DataListOptionSearchPredicateEntity::getId));
        return String.join("\n", sqlParts);
    }
}
