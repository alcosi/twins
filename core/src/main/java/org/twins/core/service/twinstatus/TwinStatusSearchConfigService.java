package org.twins.core.service.twinstatus;

import lombok.RequiredArgsConstructor;
import org.cambium.common.exception.ServiceException;
import org.cambium.service.EntitySmartService;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Service;
import org.twins.core.dao.twin.*;
import org.twins.core.domain.search.TwinStatusSearch;
import org.twins.core.enums.consts.SystemIds;
import org.twins.core.enums.sort.TwinStatusGroupField;
import org.twins.core.enums.sort.TwinStatusSortField;
import org.twins.core.featurer.search.SearchFinder;
import org.twins.core.featurer.search.SearchSorter;
import org.twins.core.featurer.twinstatus.finder.TwinStatusFinder;
import org.twins.core.featurer.twinstatus.sorter.TwinStatusSorter;
import org.twins.core.service.ConfiguredSearchService;

import java.util.List;
import java.util.UUID;
import java.util.function.Function;

@RequiredArgsConstructor
@Service
public class TwinStatusSearchConfigService extends ConfiguredSearchService<TwinStatusSearchEntity, TwinStatusSearchPredicateEntity, TwinStatusSearch, TwinStatusEntity, TwinStatusSortField, TwinStatusGroupField> {
    private final TwinStatusSearchRepository twinStatusSearchRepository;
    private final TwinStatusSearchPredicateRepository twinStatusSearchPredicateRepository;
    private final TwinStatusRepository twinStatusRepository;
    private final TwinStatusSearchService twinStatusSearchService;

    @Override
    public CrudRepository<TwinStatusSearchEntity, UUID> entityRepository() {
        return twinStatusSearchRepository;
    }

    @Override
    public Function<TwinStatusSearchEntity, UUID> entityGetIdFunction() {
        return TwinStatusSearchEntity::getId;
    }

    @Override
    public boolean isEntityReadDenied(TwinStatusSearchEntity entity, EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) throws ServiceException {
        return checkDomainAccessDenied(entity.getDomainId(), entity.logNormal(), readPermissionCheckMode);
    }

    @Override
    public boolean validateEntity(TwinStatusSearchEntity entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        return true;
    }

    @Override
    protected UUID unlimitedSearchId() {
        return SystemIds.TwinStatusSearch.UNLIMITED;
    }

    @Override
    protected List<TwinStatusSearchPredicateEntity> loadPredicates(TwinStatusSearchEntity searchEntity) {
        return twinStatusSearchPredicateRepository.findByTwinStatusSearchId(searchEntity.getId());
    }

    @Override
    protected Class<? extends SearchFinder<TwinStatusSearch>> finderClass() {
        return TwinStatusFinder.class;
    }

    @Override
    protected Class<? extends SearchSorter<TwinStatusEntity>> sorterClass() {
        return TwinStatusSorter.class;
    }

    @Override
    protected JpaSpecificationExecutor<TwinStatusEntity> searchExecutor() {
        return twinStatusRepository;
    }

    @Override
    protected TwinStatusSearchService entitySearchService() {
        return twinStatusSearchService;
    }
}
