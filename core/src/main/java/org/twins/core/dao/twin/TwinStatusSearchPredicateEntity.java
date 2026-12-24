package org.twins.core.dao.twin;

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
import org.twins.core.domain.Identifiable;

@Entity
@Data
@Accessors(chain = true)
@Table(name = "twin_status_search_predicate")
@FieldNameConstants
public class TwinStatusSearchPredicateEntity implements EasyLoggable, ConfiguredSearchPredicate, Identifiable<UUID> {
    @Id
    private UUID id;

    @PrePersist
    protected void onCreate() {
        id = UuidUtils.ifNullGenerate(id);
    }

    @Column(name = "twin_status_search_id")
    private UUID twinStatusSearchId;

    @Column(name = "twin_status_finder_featurer_id")
    private Integer statusFinderFeaturerId;

    @Type(PostgreSQLHStoreType.class)
    @Column(name = "twin_status_finder_params", columnDefinition = "hstore")
    private HashMap<String, String> statusFinderParams;

    @Override
    public Integer getFinderFeaturerId() {
        return statusFinderFeaturerId;
    }

    @Override
    public HashMap<String, String> getFinderParams() {
        return statusFinderParams;
    }

    @Deprecated // for specification only
    @Getter(AccessLevel.NONE)
    @ManyToOne(fetch = FetchType.LAZY)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    @JoinColumn(name = "twin_status_search_id", insertable = false, updatable = false, nullable = false)
    private TwinStatusSearchEntity twinStatusSearchSpecOnly;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private TwinStatusSearchEntity twinStatusSearch;

    @Override
    public String easyLog(Level level) {
        switch (level) {
            case SHORT:
                return "twinStatusSearchPredicate[" + id + "]";
            case NORMAL:
                return "twinStatusSearchPredicate[id:" + id + ", searchId:" + twinStatusSearchId + "]";
            default:
                return "twinStatusSearchPredicate[id:" + id + ", searchId:" + twinStatusSearchId + ", featurerId:" + statusFinderFeaturerId + "]";
        }
    }
}
