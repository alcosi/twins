package org.twins.core.dao.datalist;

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
@Table(name = "data_list_option_search_predicate")
@FieldNameConstants
public class DataListOptionSearchPredicateEntity implements EasyLoggable, ConfiguredSearchPredicate, Identifiable<UUID> {
    @Id
    private UUID id;

    @PrePersist
    protected void onCreate() {
        id = UuidUtils.ifNullGenerate(id);
    }

    @Column(name = "data_list_option_search_id")
    private UUID dataListOptionSearchId;

    @Column(name = "data_list_option_finder_featurer_id")
    private Integer optionFinderFeaturerId;

    @Type(PostgreSQLHStoreType.class)
    @Column(name = "data_list_option_finder_params", columnDefinition = "hstore")
    private HashMap<String, String> optionFinderParams;

    @Override
    public Integer getFinderFeaturerId() {
        return optionFinderFeaturerId;
    }

    @Override
    public HashMap<String, String> getFinderParams() {
        return optionFinderParams;
    }

    @Deprecated // for specification only
    @Getter(AccessLevel.NONE)
    @ManyToOne(fetch = FetchType.LAZY)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    @JoinColumn(name = "data_list_option_search_id", insertable = false, updatable = false, nullable = false)
    private DataListOptionSearchEntity dataListOptionSearchSpecOnly;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private DataListOptionSearchEntity dataListOptionSearch;

    @Override
    public String easyLog(Level level) {
        switch (level) {
            case SHORT:
                return "dataListOptionSearchPredicateEntity[" + id + "]";
            case NORMAL:
                return "dataListOptionSearchPredicateEntity[id" + id + ", searchId:" + dataListOptionSearchId + "]";
            default:
                return "dataListOptionSearchPredicateEntity[id" + id + ", searchId:" + dataListOptionSearchId + ", featurerId:" + optionFinderFeaturerId + "]";
        }
    }
}
