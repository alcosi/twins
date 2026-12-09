package org.twins.core.dao.comment;

import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

@Repository
public interface TwinCommentSearchPredicateRepository extends CrudRepository<TwinCommentSearchPredicateEntity, UUID>, JpaSpecificationExecutor<TwinCommentSearchPredicateEntity> {
    List<TwinCommentSearchPredicateEntity> findByTwinCommentSearchId(UUID searchId);

    List<TwinCommentSearchPredicateEntity> findByTwinCommentSearchIdIn(Collection<UUID> searchIds);
}
