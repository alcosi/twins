package org.twins.core.dao.twinclass;

import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.CrudRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface TwinClassSearchPredicateRepository extends CrudRepository<TwinClassSearchPredicateEntity, UUID>, JpaSpecificationExecutor<TwinClassSearchPredicateEntity> {
    List<TwinClassSearchPredicateEntity> findByTwinClassSearchId(UUID searchId);

    List<TwinClassSearchPredicateEntity> findByTwinClassSearchIdIn(Collection<UUID> searchIds);
}
