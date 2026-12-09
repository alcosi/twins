package org.twins.core.service.datalist;

import lombok.RequiredArgsConstructor;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.util.CollectionUtils;
import org.springframework.stereotype.Service;
import org.twins.core.dao.datalist.DataListOptionSearchPredicateEntity;
import org.twins.core.service.EntityExportService;

import java.util.Collection;

/**
 * Exports configured search predicate rows as id-stable SQL INSERTs, suitable for copying
 * a configuration between environments.
 */
@Service
@RequiredArgsConstructor
public class DataListOptionSearchPredicateExportService extends EntityExportService<DataListOptionSearchPredicateEntity> {

    @Override
    public String exportCollectionToSql(Collection<DataListOptionSearchPredicateEntity> predicates) throws ServiceException {
        if (CollectionUtils.isEmpty(predicates)) {
            return "";
        }
        return buildInsertsSorted(predicates, DataListOptionSearchPredicateEntity::getId);
    }
}
