package org.twins.core.dao.space;

import io.hypersistence.utils.hibernate.type.basic.PostgreSQLHStoreType;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.Accessors;
import lombok.experimental.FieldNameConstants;
import org.cambium.common.EasyLoggable;
import org.cambium.common.util.UuidUtils;
import org.hibernate.annotations.Type;
import org.twins.core.dao.annotation.ConfiguredSearchPredicate;

import java.util.HashMap;
import java.util.UUID;

@Entity
@Data
@Accessors(chain = true)
@Table(name = "space_role_user_search_predicate")
@FieldNameConstants
public class SpaceRoleUserSearchPredicateEntity implements EasyLoggable, ConfiguredSearchPredicate {
    @Id
    private UUID id;

    @PrePersist
    protected void onCreate() {
        id = UuidUtils.ifNullGenerate(id);
    }

    @Column(name = "space_role_user_search_id")
    private UUID spaceRoleUserSearchId;

    @Column(name = "space_role_user_finder_featurer_id")
    private Integer spaceRoleUserFinderFeaturerId;

    @Type(PostgreSQLHStoreType.class)
    @Column(name = "space_role_user_finder_params", columnDefinition = "hstore")
    private HashMap<String, String> spaceRoleUserFinderParams;

    @Override
    public Integer getFinderFeaturerId() {
        return spaceRoleUserFinderFeaturerId;
    }

    @Override
    public HashMap<String, String> getFinderParams() {
        return spaceRoleUserFinderParams;
    }

    @Deprecated // for specification only
    @Getter(AccessLevel.NONE)
    @ManyToOne(fetch = FetchType.LAZY)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    @JoinColumn(name = "space_role_user_search_id", insertable = false, updatable = false, nullable = false)
    private SpaceRoleUserSearchEntity spaceRoleUserSearchSpecOnly;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private SpaceRoleUserSearchEntity spaceRoleUserSearch;

    @Override
    public String easyLog(Level level) {
        switch (level) {
            case SHORT:
                return "spaceRoleUserSearchPredicateEntity[" + id + "]";
            case NORMAL:
                return "spaceRoleUserSearchPredicateEntity[id:" + id + ", searchId:" + spaceRoleUserSearchId + "]";
            default:
                return "spaceRoleUserSearchPredicateEntity[id:" + id + ", searchId:" + spaceRoleUserSearchId + ", featurerId:" + spaceRoleUserFinderFeaturerId + "]";
        }
    }
}
