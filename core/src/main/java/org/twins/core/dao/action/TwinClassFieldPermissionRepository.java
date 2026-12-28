package org.twins.core.dao.action;

import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

@Repository
public interface TwinClassFieldPermissionRepository extends CrudRepository<TwinClassFieldPermissionEntity, UUID>, JpaSpecificationExecutor<TwinClassFieldPermissionEntity> {
    List<TwinClassFieldPermissionEntity> findByTwinClassIdIn(Collection<UUID> twinClassIds);
}
