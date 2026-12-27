package org.twins.core.service.space;

import lombok.RequiredArgsConstructor;
import org.cambium.common.exception.ServiceException;
import org.cambium.service.EntitySmartService;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Service;
import org.twins.core.dao.space.*;
import org.twins.core.domain.search.SpaceRoleUserSearch;
import org.twins.core.enums.consts.SystemIds;
import org.twins.core.enums.sort.SpaceRoleUserGroupField;
import org.twins.core.enums.sort.SpaceRoleUserSortField;
import org.twins.core.featurer.search.SearchFinder;
import org.twins.core.featurer.search.SearchSorter;
import org.twins.core.featurer.space.finder.SpaceRoleUserFinder;
import org.twins.core.featurer.space.sorter.SpaceRoleUserSorter;
import org.twins.core.service.ConfiguredSearchService;

import java.util.List;
import java.util.UUID;
import java.util.function.Function;

@RequiredArgsConstructor
@Service
public class SpaceRoleUserSearchConfigService extends ConfiguredSearchService<SpaceRoleUserSearchEntity, SpaceRoleUserSearchPredicateEntity, SpaceRoleUserSearch, SpaceRoleUserEntity, SpaceRoleUserSortField, SpaceRoleUserGroupField> {
    private final SpaceRoleUserSearchRepository spaceRoleUserSearchRepository;
    private final SpaceRoleUserSearchPredicateRepository spaceRoleUserSearchPredicateRepository;
    private final SpaceRoleUserRepository spaceRoleUserRepository;
    private final SpaceRoleUserSearchService spaceRoleUserSearchService;

    @Override
    public CrudRepository<SpaceRoleUserSearchEntity, UUID> entityRepository() {
        return spaceRoleUserSearchRepository;
    }

    @Override
    public Function<SpaceRoleUserSearchEntity, UUID> entityGetIdFunction() {
        return SpaceRoleUserSearchEntity::getId;
    }

    @Override
    public boolean isEntityReadDenied(SpaceRoleUserSearchEntity entity, EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) throws ServiceException {
        return checkDomainAccessDenied(entity.getDomainId(), entity.logNormal(), readPermissionCheckMode);
    }

    @Override
    public boolean validateEntity(SpaceRoleUserSearchEntity entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        return true;
    }

    @Override
    protected UUID unlimitedSearchId() {
        return SystemIds.SpaceRoleUserSearch.UNLIMITED;
    }

    @Override
    protected List<SpaceRoleUserSearchPredicateEntity> loadPredicates(SpaceRoleUserSearchEntity searchEntity) {
        return spaceRoleUserSearchPredicateRepository.findBySpaceRoleUserSearchId(searchEntity.getId());
    }

    @Override
    protected Class<? extends SearchFinder<SpaceRoleUserSearch>> finderClass() {
        return SpaceRoleUserFinder.class;
    }

    @Override
    protected Class<? extends SearchSorter<SpaceRoleUserEntity>> sorterClass() {
        return SpaceRoleUserSorter.class;
    }

    @Override
    protected JpaSpecificationExecutor<SpaceRoleUserEntity> searchExecutor() {
        return spaceRoleUserRepository;
    }

    @Override
    protected SpaceRoleUserSearchService entitySearchService() {
        return spaceRoleUserSearchService;
    }
}
