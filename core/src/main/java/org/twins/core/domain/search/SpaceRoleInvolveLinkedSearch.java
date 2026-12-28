package org.twins.core.domain.search;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import lombok.experimental.FieldNameConstants;
import org.twins.core.dao.space.SpaceRoleInvolveLinkedEntity;

import java.util.Set;
import java.util.UUID;

@Data
@EqualsAndHashCode(callSuper = false)
@Accessors(chain = true)
@FieldNameConstants
public class SpaceRoleInvolveLinkedSearch extends EntitySearch<SpaceRoleInvolveLinkedEntity> {
    private Set<UUID> idList;
    private Set<UUID> idExcludeList;
    private Set<UUID> propagationBySpaceRoleIdList;
    private Set<UUID> propagationBySpaceRoleIdExcludeList;
    private Set<UUID> spaceRoleIdList;
    private Set<UUID> spaceRoleIdExcludeList;
    private Set<UUID> linkIdList;
    private Set<UUID> linkIdExcludeList;
    private Boolean forwardElseBackward;
    private Set<String> nameI18nLikeList;
    private Set<String> nameI18nNotLikeList;
    private Set<String> descriptionI18nLikeList;
    private Set<String> descriptionI18nNotLikeList;
}
