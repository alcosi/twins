package org.twins.core.dao.user;

import io.hypersistence.utils.hibernate.type.basic.PostgreSQLHStoreType;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.Accessors;
import lombok.experimental.FieldNameConstants;
import org.cambium.common.EasyLoggable;
import org.hibernate.annotations.Type;
import org.twins.core.dao.annotation.ConfiguredSearchPredicate;

import java.util.HashMap;
import java.util.UUID;
import org.twins.core.domain.Identifiable;

@Entity
@Data
@Accessors(chain = true)
@Table(name = "user_search_predicate")
@FieldNameConstants
public class UserSearchPredicateEntity implements EasyLoggable, ConfiguredSearchPredicate, Identifiable<UUID> {
    @Id
    private UUID id;

    @Column(name = "user_search_id")
    private UUID userSearchId;

    @Column(name = "user_finder_featurer_id")
    private Integer userFinderFeaturerId;

    @Deprecated // for specification only
    @Getter(AccessLevel.NONE)
    @ManyToOne(fetch = FetchType.LAZY)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @JoinColumn(name = "user_search_id", insertable = false, updatable = false, nullable = false)
    private UserSearchEntity userSearchSpecOnly;

    @Transient
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private UserSearchEntity userSearch;

    @Type(PostgreSQLHStoreType.class)
    @Column(name = "user_finder_params", columnDefinition = "hstore")
    private HashMap<String, String> userFinderParams;

    @Override
    public Integer getFinderFeaturerId() {
        return userFinderFeaturerId;
    }

    @Override
    public HashMap<String, String> getFinderParams() {
        return userFinderParams;
    }

    public String easyLog(Level level) {
        return switch (level) {
            case SHORT -> "userSearchPredicate[" + id + "]";
            default -> "userSearchPredicate[id:" + id + ", userSearchId:" + userSearchId + "]";
        };
    }
}

