package org.twins.core.dao.twin;

import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;
import java.util.Collection;

@Repository
public interface TwinStatusSearchPredicateRepository extends CrudRepository<TwinStatusSearchPredicateEntity, UUID>, JpaSpecificationExecutor<TwinStatusSearchPredicateEntity> {
    List<TwinStatusSearchPredicateEntity> findByTwinStatusSearchId(UUID searchId);

    List<TwinStatusSearchPredicateEntity> findByTwinStatusSearchIdIn(Collection<UUID> searchIds);

    void deleteByTwinStatusSearchIdIn(Collection<UUID> searchIds);
}
