package org.twins.core.dao.worklog;

import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface WorklogSearchPredicateRepository extends CrudRepository<WorklogSearchPredicateEntity, UUID>, JpaSpecificationExecutor<WorklogSearchPredicateEntity> {
    List<WorklogSearchPredicateEntity> findByWorklogSearchId(UUID searchId);
}
