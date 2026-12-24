package org.twins.core.dao.worklog;

import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;
import java.util.Collection;

@Repository
public interface WorklogSearchPredicateRepository extends CrudRepository<WorklogSearchPredicateEntity, UUID>, JpaSpecificationExecutor<WorklogSearchPredicateEntity> {
    List<WorklogSearchPredicateEntity> findByWorklogSearchId(UUID searchId);

    List<WorklogSearchPredicateEntity> findByWorklogSearchIdIn(Collection<UUID> searchIds);

    void deleteByWorklogSearchIdIn(Collection<UUID> searchIds);
}
