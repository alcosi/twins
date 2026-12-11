package org.twins.core.dao.permission;

import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

@Repository
public interface PermissionGrantGlobalRepository extends CrudRepository<PermissionGrantGlobalEntity, UUID>, JpaSpecificationExecutor<PermissionGrantGlobalEntity> {

    /**
     * All global grants of the given user groups — the current state needed to reconcile system
     * user group grants (insert missing / delete stale) at startup, see
     * {@code SystemEntityBootstrapService#bootstrapSystemUserGroupPermissions}.
     */
    List<PermissionGrantGlobalEntity> findByUserGroupIdIn(Collection<UUID> userGroupIds);
}
