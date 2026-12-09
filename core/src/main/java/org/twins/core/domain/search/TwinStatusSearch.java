package org.twins.core.domain.search;

import lombok.Data;
import lombok.experimental.Accessors;
import lombok.experimental.FieldNameConstants;
import org.cambium.common.util.Ternary;
import org.twins.core.dao.twin.TwinStatusEntity;
import org.twins.core.dao.twin.TwinStatusSearchEntity;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Data
@Accessors(chain = true)
@FieldNameConstants
public class TwinStatusSearch extends EntitySearch<TwinStatusEntity> implements ConfiguredSearchHolder<TwinStatusSearchEntity> {
    @SearchFilter
    private Set<UUID> idList;

    @SearchFilter(exclude = true)
    private Set<UUID> idExcludeList;

    @SearchFilter
    private Map<UUID, Boolean> twinClassIdMap;

    @SearchFilter(exclude = true)
    private Map<UUID, Boolean> twinClassIdExcludeMap;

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

    @SearchFilter
    private Ternary inheritable;

    private TwinStatusSearchEntity configuredSearch;
    private boolean emptySearch = false;

    public TwinStatusSearch addTwinClassId(final UUID id, final boolean searchExtends, boolean exclude) {
        if (exclude) {
            if (twinClassIdExcludeMap == null) {
                twinClassIdExcludeMap = new HashMap<>();
            }
            twinClassIdExcludeMap.put(id, searchExtends);
        } else {
            if (twinClassIdMap == null) {
                twinClassIdMap = new HashMap<>();
            }
            twinClassIdMap.put(id, searchExtends);
        }
        return this;
    }

    public TwinStatusSearch addTwinClassId(final Collection<UUID> ids, final boolean searchExtends, boolean exclude) {
        if (ids == null) {
            return this;
        }
        for (UUID id : ids) {
            addTwinClassId(id, searchExtends, exclude);
        }
        return this;
    }
}
