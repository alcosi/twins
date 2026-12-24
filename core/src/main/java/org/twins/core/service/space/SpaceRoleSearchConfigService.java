package org.twins.core.service.space;

import lombok.RequiredArgsConstructor;
import org.cambium.common.exception.ServiceException;
import org.cambium.service.EntitySmartService;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Service;
import org.twins.core.dao.space.*;
import org.twins.core.domain.search.SpaceRoleSearch;
import org.twins.core.enums.consts.SystemIds;
import org.twins.core.enums.sort.SpaceRoleGroupField;
import org.twins.core.enums.sort.SpaceRoleSortField;
import org.twins.core.featurer.search.SearchFinder;
import org.twins.core.featurer.search.SearchSorter;
import org.twins.core.featurer.space.finder.SpaceRoleFinder;
import org.twins.core.featurer.space.sorter.SpaceRoleSorter;
import org.twins.core.service.ConfiguredSearchService;

import java.util.List;
import java.util.UUID;
import java.util.function.Function;

@RequiredArgsConstructor
@Service
public class SpaceRoleSearchConfigService extends ConfiguredSearchService<SpaceRoleSearchEntity, SpaceRoleSearchPredicateEntity, SpaceRoleSearch, SpaceRoleEntity, SpaceRoleSortField, SpaceRoleGroupField> {
    private final SpaceRoleSearchRepository spaceRoleSearchRepository;
    private final SpaceRoleSearchPredicateRepository spaceRoleSearchPredicateRepository;
    private final SpaceRoleRepository spaceRoleRepository;
    private final SpaceRoleSearchService spaceRoleSearchService;

    @Override
    public CrudRepository<SpaceRoleSearchEntity, UUID> entityRepository() {
        return spaceRoleSearchRepository;
    }

    @Override
    public Function<SpaceRoleSearchEntity, UUID> entityGetIdFunction() {
        return SpaceRoleSearchEntity::getId;
    }

    @Override
    public boolean isEntityReadDenied(SpaceRoleSearchEntity entity, EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) throws ServiceException {
        return checkDomainAccessDenied(entity.getDomainId(), entity.logNormal(), readPermissionCheckMode);
    }

    @Override
    public boolean validateEntity(SpaceRoleSearchEntity entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        return true;
    }

    @Override
    protected UUID unlimitedSearchId() {
        return SystemIds.SpaceRoleSearch.UNLIMITED;
    }

    @Override
    protected List<SpaceRoleSearchPredicateEntity> loadPredicates(SpaceRoleSearchEntity searchEntity) {
        return spaceRoleSearchPredicateRepository.findBySpaceRoleSearchId(searchEntity.getId());
    }

    @Override
    protected Class<? extends SearchFinder<SpaceRoleSearch>> finderClass() {
        return SpaceRoleFinder.class;
    }

    @Override
    protected Class<? extends SearchSorter<SpaceRoleEntity>> sorterClass() {
        return SpaceRoleSorter.class;
    }

    @Override
    protected JpaSpecificationExecutor<SpaceRoleEntity> searchExecutor() {
        return spaceRoleRepository;
    }

    @Override
    protected SpaceRoleSearchService entitySearchService() {
        return spaceRoleSearchService;
    }
}
