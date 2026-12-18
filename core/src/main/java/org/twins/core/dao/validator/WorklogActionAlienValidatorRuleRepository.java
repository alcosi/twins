package org.twins.core.dao.validator;

import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Set;
import java.util.UUID;

@Repository
public interface WorklogActionAlienValidatorRuleRepository extends CrudRepository<WorklogActionAlienValidatorRuleEntity, UUID> {
    List<WorklogActionAlienValidatorRuleEntity> findByTwinClassIdOrderByOrder(UUID twinClassId);

    List<WorklogActionAlienValidatorRuleEntity> findByTwinClassIdIn(Set<UUID> twinClassIds);
}
