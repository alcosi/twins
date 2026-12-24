package org.twins.core.dao.search;

import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

@Repository
public interface TwinSearchSortRepository extends CrudRepository<TwinSearchSortEntity, UUID>, JpaSpecificationExecutor<TwinSearchSortEntity> {

    List<TwinSearchSortEntity> findByTwinSearchIdInOrderByOrderAsc(Collection<UUID> searchId);

    void deleteByTwinSearchIdIn(Collection<UUID> searchIds);
}
