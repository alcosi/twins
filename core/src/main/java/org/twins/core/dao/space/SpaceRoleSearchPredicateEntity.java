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
@Table(name = "space_role_search_predicate")
@FieldNameConstants
public class SpaceRoleSearchPredicateEntity implements EasyLoggable, ConfiguredSearchPredicate {
    @Id
    private UUID id;

    @PrePersist
    protected void onCreate() {
        id = UuidUtils.ifNullGenerate(id);
    }

    @Column(name = "space_role_search_id")
    private UUID spaceRoleSearchId;

    @Column(name = "space_role_finder_featurer_id")
    private Integer roleFinderFeaturerId;

    @Type(PostgreSQLHStoreType.class)
    @Column(name = "space_role_finder_params", columnDefinition = "hstore")
    private HashMap<String, String> roleFinderParams;

    @Override
    public Integer getFinderFeaturerId() {
        return roleFinderFeaturerId;
    }

    @Override
    public HashMap<String, String> getFinderParams() {
        return roleFinderParams;
    }

    @Deprecated // for specification only
    @Getter(AccessLevel.NONE)
    @ManyToOne(fetch = FetchType.LAZY)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    @JoinColumn(name = "space_role_search_id", insertable = false, updatable = false, nullable = false)
    private SpaceRoleSearchEntity spaceRoleSearchSpecOnly;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private SpaceRoleSearchEntity spaceRoleSearch;

    @Override
    public String easyLog(Level level) {
        switch (level) {
            case SHORT:
                return "spaceRoleSearchPredicateEntity[" + id + "]";
            case NORMAL:
                return "spaceRoleSearchPredicateEntity[id:" + id + ", searchId:" + spaceRoleSearchId + "]";
            default:
                return "spaceRoleSearchPredicateEntity[id:" + id + ", searchId:" + spaceRoleSearchId + ", featurerId:" + roleFinderFeaturerId + "]";
        }
    }
}
