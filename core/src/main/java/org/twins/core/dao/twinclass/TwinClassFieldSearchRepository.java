package org.twins.core.dao.twinclass;

import org.springframework.data.repository.CrudRepository;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface TwinClassFieldSearchRepository extends CrudRepository<TwinClassFieldSearchEntity, UUID>, JpaSpecificationExecutor<TwinClassFieldSearchEntity> {
}
