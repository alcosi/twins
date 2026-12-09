package org.twins.core.dao.twinclass;

import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.CrudRepository;

import java.util.UUID;

public interface TwinClassFieldSearchRepository extends CrudRepository<TwinClassFieldSearchEntity, UUID>, JpaSpecificationExecutor<TwinClassFieldSearchEntity> {
}
