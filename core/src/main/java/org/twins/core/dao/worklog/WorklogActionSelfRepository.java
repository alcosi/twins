package org.twins.core.dao.worklog;

import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Set;
import java.util.UUID;

@Repository
public interface WorklogActionSelfRepository extends CrudRepository<WorklogActionSelfEntity, UUID> {
    List<WorklogActionSelfEntity> findByTwinClassId(UUID twinClassId);

    List<WorklogActionSelfEntity> findByTwinClassIdIn(Set<UUID> twinClassIds);
}
