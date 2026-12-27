package org.twins.core.dao.space;

import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface SpaceRoleUserSearchPredicateRepository extends CrudRepository<SpaceRoleUserSearchPredicateEntity, UUID>, JpaSpecificationExecutor<SpaceRoleUserSearchPredicateEntity> {
    List<SpaceRoleUserSearchPredicateEntity> findBySpaceRoleUserSearchId(UUID searchId);
}
