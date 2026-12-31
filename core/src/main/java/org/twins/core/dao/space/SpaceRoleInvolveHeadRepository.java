package org.twins.core.dao.space;

import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface SpaceRoleInvolveHeadRepository extends CrudRepository<SpaceRoleInvolveHeadEntity, UUID>,
        JpaSpecificationExecutor<SpaceRoleInvolveHeadEntity> {

    List<SpaceRoleInvolveHeadEntity> findAllByPropagationBySpaceRoleId(UUID propagationBySpaceRoleId);

    boolean existsByPropagationBySpaceRoleIdAndSpaceRoleId(UUID propagationBySpaceRoleId, UUID spaceRoleId);

    boolean existsByPropagationBySpaceRoleIdAndSpaceRoleIdAndIdNot(
            UUID propagationBySpaceRoleId, UUID spaceRoleId, UUID id);
}
