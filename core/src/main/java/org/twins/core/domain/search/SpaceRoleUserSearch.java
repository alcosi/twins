package org.twins.core.domain.search;

import lombok.Data;
import lombok.experimental.Accessors;
import lombok.experimental.FieldNameConstants;
import org.cambium.common.util.SetUtils;
import org.twins.core.dao.space.SpaceRoleUserEntity;
import org.twins.core.dao.space.SpaceRoleUserSearchEntity;

import java.util.Collection;
import java.util.Set;
import java.util.UUID;

@Data
@Accessors(chain = true)
@FieldNameConstants
public class SpaceRoleUserSearch extends EntitySearch<SpaceRoleUserEntity> implements ConfiguredSearchHolder<SpaceRoleUserSearchEntity> {
    @SearchFilter
    private Set<UUID> idList;

    @SearchFilter(exclude = true)
    private Set<UUID> idExcludeList;

    /**
     * The space twin the membership rows belong to. The WT013 widget passes the pointed twin id
     * here as the twinId named param.
     */
    @SearchFilter
    private Set<UUID> twinIdList;

    @SearchFilter(exclude = true)
    private Set<UUID> twinIdExcludeList;

    @SearchFilter
    private Set<UUID> spaceRoleIdList;

    @SearchFilter(exclude = true)
    private Set<UUID> spaceRoleIdExcludeList;

    @SearchFilter
    private Set<UUID> userIdList;

    @SearchFilter(exclude = true)
    private Set<UUID> userIdExcludeList;

    @SearchFilter
    private Set<String> userNameLikeList;

    @SearchFilter(exclude = true)
    private Set<String> userNameNotLikeList;

    private SpaceRoleUserSearchEntity configuredSearch;
    private boolean emptySearch = false;

    public SpaceRoleUserSearch addTwinId(UUID twinId, boolean exclude) {
        return SetUtils.safeAdd(this, twinId, exclude,
                this::getTwinIdList, this::setTwinIdList,
                this::getTwinIdExcludeList, this::setTwinIdExcludeList);
    }

    public SpaceRoleUserSearch addSpaceRoleId(UUID spaceRoleId, boolean exclude) {
        return SetUtils.safeAdd(this, spaceRoleId, exclude,
                this::getSpaceRoleIdList, this::setSpaceRoleIdList,
                this::getSpaceRoleIdExcludeList, this::setSpaceRoleIdExcludeList);
    }

    public SpaceRoleUserSearch addSpaceRoleId(Collection<UUID> spaceRoleIds, boolean exclude) {
        if (spaceRoleIds == null) {
            return this;
        }
        for (UUID spaceRoleId : spaceRoleIds) {
            addSpaceRoleId(spaceRoleId, exclude);
        }
        return this;
    }
}
