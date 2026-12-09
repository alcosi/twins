package org.twins.core.dao.worklog;

import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Set;
import java.util.UUID;

@Repository
public interface WorklogActionAlienPermissionRepository extends CrudRepository<WorklogActionAlienPermissionEntity, UUID> {
    List<WorklogActionAlienPermissionEntity> findByTwinClassId(UUID twinClassId);

    List<WorklogActionAlienPermissionEntity> findByTwinClassIdIn(Set<UUID> twinClassIds);
}
