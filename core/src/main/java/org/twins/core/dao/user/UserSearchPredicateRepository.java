package org.twins.core.dao.user;

import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

@Repository
public interface UserSearchPredicateRepository extends CrudRepository<UserSearchPredicateEntity, UUID>, JpaSpecificationExecutor<UserSearchPredicateEntity> {
    List<UserSearchPredicateEntity> findByUserSearchId(UUID searchId);

    List<UserSearchPredicateEntity> findByUserSearchIdIn(Collection<UUID> searchIds);
}
