package org.twins.core.dao.twinclass;

import org.springframework.data.repository.CrudRepository;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface TwinClassSearchRepository extends CrudRepository<TwinClassSearchEntity, UUID>, JpaSpecificationExecutor<TwinClassSearchEntity> {
}
