package org.twins.core.dao.twinclass;

import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.CrudRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface TwinClassFieldSearchPredicateRepository extends CrudRepository<TwinClassFieldSearchPredicateEntity, UUID>, JpaSpecificationExecutor<TwinClassFieldSearchPredicateEntity> {
    List<TwinClassFieldSearchPredicateEntity> findByTwinClassFieldSearchId(UUID searchId);

    List<TwinClassFieldSearchPredicateEntity> findByTwinClassFieldSearchIdIn(Collection<UUID> searchIds);
}
