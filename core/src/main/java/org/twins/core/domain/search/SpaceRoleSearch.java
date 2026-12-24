package org.twins.core.domain.search;

import lombok.Data;
import lombok.experimental.Accessors;
import lombok.experimental.FieldNameConstants;
import org.cambium.common.util.SetUtils;
import org.twins.core.dao.space.SpaceRoleEntity;
import org.twins.core.dao.space.SpaceRoleSearchEntity;

import java.util.Collection;
import java.util.Set;
import java.util.UUID;

@Data
@Accessors(chain = true)
@FieldNameConstants
public class SpaceRoleSearch extends EntitySearch<SpaceRoleEntity> implements ConfiguredSearchHolder<SpaceRoleSearchEntity> {
    @SearchFilter
    private Set<UUID> idList;

    @SearchFilter(exclude = true)
    private Set<UUID> idExcludeList;

    @SearchFilter
    private Set<UUID> twinClassIdList;

    @SearchFilter(exclude = true)
    private Set<UUID> twinClassIdExcludeList;

    @SearchFilter
    private Set<UUID> businessAccountIdList;

    @SearchFilter(exclude = true)
    private Set<UUID> businessAccountIdExcludeList;

    @SearchFilter
    private Set<String> keyLikeList;

    @SearchFilter(exclude = true)
    private Set<String> keyNotLikeList;

    @SearchFilter
    private Set<String> nameI18nLikeList;

    @SearchFilter(exclude = true)
    private Set<String> nameI18nNotLikeList;

    @SearchFilter
    private Set<String> descriptionI18nLikeList;

    @SearchFilter(exclude = true)
    private Set<String> descriptionI18nNotLikeList;

    private SpaceRoleSearchEntity configuredSearch;
    private boolean emptySearch = false;

    public SpaceRoleSearch addTwinClassId(UUID twinClassId, boolean exclude) {
        return SetUtils.safeAdd(this, twinClassId, exclude,
                this::getTwinClassIdList, this::setTwinClassIdList,
                this::getTwinClassIdExcludeList, this::setTwinClassIdExcludeList);
    }

    public SpaceRoleSearch addTwinClassId(Collection<UUID> twinClassIds, boolean exclude) {
        if (twinClassIds == null) {
            return this;
        }
        for (UUID twinClassId : twinClassIds) {
            addTwinClassId(twinClassId, exclude);
        }
        return this;
    }
}
