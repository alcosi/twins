package org.twins.core.dao.twin;

import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface TwinStatusSearchRepository extends CrudRepository<TwinStatusSearchEntity, UUID>, JpaSpecificationExecutor<TwinStatusSearchEntity> {
}
