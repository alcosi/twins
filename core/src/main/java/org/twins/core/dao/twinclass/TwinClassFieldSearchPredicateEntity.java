package org.twins.core.dao.twinclass;

import io.hypersistence.utils.hibernate.type.basic.PostgreSQLHStoreType;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.Accessors;
import org.cambium.common.EasyLoggable;
import org.hibernate.annotations.Type;
import org.twins.core.dao.annotation.ConfiguredSearchPredicate;

import java.util.HashMap;
import java.util.UUID;
import org.twins.core.domain.Identifiable;
import lombok.experimental.FieldNameConstants;

@Entity
@Data
@Accessors(chain = true)
@Table(name = "twin_class_field_search_predicate")
@FieldNameConstants
public class TwinClassFieldSearchPredicateEntity implements EasyLoggable, ConfiguredSearchPredicate, Identifiable<UUID> {
    @Id
    private UUID id;

    @Column(name = "twin_class_field_search_id")
    private UUID twinClassFieldSearchId;

    @Column(name = "field_finder_featurer_id")
    private Integer fieldFinderFeaturerId;

    @Type(PostgreSQLHStoreType.class)
    @Column(name = "field_finder_params", columnDefinition = "hstore")
    private HashMap<String, String> fieldFinderParams;

    @Override
    public Integer getFinderFeaturerId() {
        return fieldFinderFeaturerId;
    }

    @Override
    public HashMap<String, String> getFinderParams() {
        return fieldFinderParams;
    }

    @Deprecated // for specification only
    @Getter(AccessLevel.NONE)
    @ManyToOne(fetch = FetchType.LAZY)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    @JoinColumn(name = "twin_class_field_search_id", insertable = false, updatable = false, nullable = false)
    private TwinClassFieldSearchEntity twinClassFieldSearchSpecOnly;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private TwinClassFieldSearchEntity twinClassFieldSearch;


    @Override
    public String easyLog(Level level) {
        switch (level) {
            case SHORT:
                return "twinClassFieldSearchPredicate[" + id + "]";
            case NORMAL:
                return "twinClassFieldSearchPredicate[id:" + id + ", searchId:" + twinClassFieldSearchId + "]";
            default:
                return "twinClassFieldSearchPredicate[id:" + id + ", searchId:" + twinClassFieldSearchId + ", featurerId:" + fieldFinderFeaturerId + "]";
        }
    }
}
