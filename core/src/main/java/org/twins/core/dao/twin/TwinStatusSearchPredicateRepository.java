package org.twins.core.dao.twin;

import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

@Repository
public interface TwinStatusSearchPredicateRepository extends CrudRepository<TwinStatusSearchPredicateEntity, UUID>, JpaSpecificationExecutor<TwinStatusSearchPredicateEntity> {
    List<TwinStatusSearchPredicateEntity> findByTwinStatusSearchId(UUID searchId);

    List<TwinStatusSearchPredicateEntity> findByTwinStatusSearchIdIn(Collection<UUID> searchIds);
}
