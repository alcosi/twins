package org.twins.core.service.worklog;

import lombok.RequiredArgsConstructor;
import org.cambium.common.exception.ServiceException;
import org.cambium.service.EntitySmartService;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Service;
import org.twins.core.dao.worklog.*;
import org.twins.core.domain.search.WorklogSearch;
import org.twins.core.enums.consts.SystemIds;
import org.twins.core.enums.sort.WorklogGroupField;
import org.twins.core.enums.sort.WorklogSortField;
import org.twins.core.featurer.search.SearchFinder;
import org.twins.core.featurer.search.SearchSorter;
import org.twins.core.featurer.worklog.finder.WorklogFinder;
import org.twins.core.featurer.worklog.sorter.WorklogSorter;
import org.twins.core.service.ConfiguredSearchService;

import java.util.List;
import java.util.UUID;
import java.util.function.Function;

@RequiredArgsConstructor
@Service
public class WorklogSearchConfigService extends ConfiguredSearchService<WorklogSearchEntity, WorklogSearchPredicateEntity, WorklogSearch, WorklogEntity, WorklogSortField, WorklogGroupField> {
    private final WorklogSearchRepository worklogSearchRepository;
    private final WorklogSearchPredicateRepository worklogSearchPredicateRepository;
    private final WorklogRepository worklogRepository;
    private final WorklogSearchService worklogSearchService;

    @Override
    public CrudRepository<WorklogSearchEntity, UUID> entityRepository() {
        return worklogSearchRepository;
    }

    @Override
    public Function<WorklogSearchEntity, UUID> entityGetIdFunction() {
        return WorklogSearchEntity::getId;
    }

    @Override
    public boolean isEntityReadDenied(WorklogSearchEntity entity, EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) throws ServiceException {
        return checkDomainAccessDenied(entity.getDomainId(), entity.logShort(), readPermissionCheckMode);
    }

    @Override
    public boolean validateEntity(WorklogSearchEntity entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        return true;
    }

    @Override
    protected UUID unlimitedSearchId() {
        return SystemIds.WorklogSearch.UNLIMITED;
    }

    @Override
    protected List<WorklogSearchPredicateEntity> loadPredicates(WorklogSearchEntity searchEntity) {
        return worklogSearchPredicateRepository.findByWorklogSearchId(searchEntity.getId());
    }

    @Override
    protected Class<? extends SearchFinder<WorklogSearch>> finderClass() {
        return WorklogFinder.class;
    }

    @Override
    protected Class<? extends SearchSorter<WorklogEntity>> sorterClass() {
        return WorklogSorter.class;
    }

    @Override
    protected JpaSpecificationExecutor<WorklogEntity> searchExecutor() {
        return worklogRepository;
    }

    @Override
    protected WorklogSearchService entitySearchService() {
        return worklogSearchService;
    }
}
