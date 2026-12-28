package org.twins.core.dao.validator;

import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Repository
public interface TwinClassFieldActionValidatorRuleRepository extends CrudRepository<TwinClassFieldActionValidatorRuleEntity, UUID>, JpaSpecificationExecutor<TwinClassFieldActionValidatorRuleEntity> {
    List<TwinClassFieldActionValidatorRuleEntity> findByTwinClassFieldIdInOrderByOrder(Set<UUID> twinClassFieldIds);

    /**
     * TWINS-992: class-scoped rules — all rules configured on the given classes (the extends chains,
     * GLOBAL_ANCESTOR included). Ordered by the rule "order" within each (class, field, action) triple.
     */
    List<TwinClassFieldActionValidatorRuleEntity> findByTwinClassIdInOrderByOrder(Collection<UUID> twinClassIds);
}
