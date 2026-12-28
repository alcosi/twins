package org.twins.core.dao.space;

import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface SpaceRoleInvolveLinkedRepository extends CrudRepository<SpaceRoleInvolveLinkedEntity, UUID>,
        JpaSpecificationExecutor<SpaceRoleInvolveLinkedEntity> {

    List<SpaceRoleInvolveLinkedEntity> findAllByPropagationBySpaceRoleId(UUID propagationBySpaceRoleId);

    boolean existsByPropagationBySpaceRoleIdAndLinkIdAndForwardElseBackwardAndSpaceRoleId(
            UUID propagationBySpaceRoleId, UUID linkId, Boolean forwardElseBackward, UUID spaceRoleId);

    boolean existsByPropagationBySpaceRoleIdAndLinkIdAndForwardElseBackwardAndSpaceRoleIdAndIdNot(
            UUID propagationBySpaceRoleId, UUID linkId, Boolean forwardElseBackward, UUID spaceRoleId, UUID id);
}
