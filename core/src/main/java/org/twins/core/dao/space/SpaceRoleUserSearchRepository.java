package org.twins.core.dao.space;

import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface SpaceRoleUserSearchRepository extends CrudRepository<SpaceRoleUserSearchEntity, UUID>, JpaSpecificationExecutor<SpaceRoleUserSearchEntity> {
}
