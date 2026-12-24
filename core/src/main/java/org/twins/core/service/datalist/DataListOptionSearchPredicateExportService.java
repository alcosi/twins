package org.twins.core.service.datalist;

import java.util.Collection;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.apache.commons.collections4.CollectionUtils;
import org.cambium.common.exception.ServiceException;
import org.springframework.stereotype.Service;
import org.twins.core.dao.datalist.DataListOptionSearchPredicateEntity;
import org.twins.core.service.EntityExportService;

@Service
@RequiredArgsConstructor
public class DataListOptionSearchPredicateExportService extends EntityExportService<DataListOptionSearchPredicateEntity> {
    private final DataListOptionSearchPredicateService dataListOptionSearchPredicateService;

    public String exportToSql(Collection<UUID> ids) throws ServiceException {
        return exportCollectionToSql(dataListOptionSearchPredicateService.findEntitiesSafe(ids).getCollection());
    }

    /** data_list_option_search_predicate has no i18n fields: the export is the entity rows only. */
    @Override
    public String exportCollectionToSql(Collection<DataListOptionSearchPredicateEntity> entities) throws ServiceException {
        if (CollectionUtils.isEmpty(entities))
            return "";
        return buildUpsertsSorted(entities, DataListOptionSearchPredicateEntity::getId);
    }
}
