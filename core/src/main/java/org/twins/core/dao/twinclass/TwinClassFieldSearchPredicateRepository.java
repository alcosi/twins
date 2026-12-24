package org.twins.core.dao.twinclass;

import org.springframework.data.repository.CrudRepository;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import java.util.Collection;

public interface TwinClassFieldSearchPredicateRepository extends CrudRepository<TwinClassFieldSearchPredicateEntity, UUID>, JpaSpecificationExecutor<TwinClassFieldSearchPredicateEntity> {
    List<TwinClassFieldSearchPredicateEntity> findByTwinClassFieldSearchId(UUID searchId);

    List<TwinClassFieldSearchPredicateEntity> findByTwinClassFieldSearchIdIn(Collection<UUID> searchIds);

    void deleteByTwinClassFieldSearchIdIn(Collection<UUID> searchIds);
}
