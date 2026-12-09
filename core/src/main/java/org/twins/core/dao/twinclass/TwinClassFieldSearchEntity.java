package org.twins.core.dao.twinclass;

import io.hypersistence.utils.hibernate.type.basic.PostgreSQLHStoreType;
import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;
import lombok.experimental.Accessors;
import lombok.experimental.FieldNameConstants;
import org.cambium.common.EasyLoggable;
import org.cambium.common.kit.Kit;
import org.cambium.common.util.UuidUtils;
import org.hibernate.annotations.Type;
import org.twins.core.dao.annotation.ConfiguredSearch;
import org.twins.core.domain.Identifiable;

import java.util.HashMap;
import java.util.UUID;

@Entity
@Data
@Accessors(chain = true)
@Table(name = "twin_class_field_search")
@FieldNameConstants
public class TwinClassFieldSearchEntity implements EasyLoggable, ConfiguredSearch, Identifiable<UUID> {
    @Id
    private UUID id;

    @Column(name = "domain_id")
    private UUID domainId;

    @Column(name = "name")
    private String name;

    @Column(name = "force_sorting")
    private Boolean forceSorting;

    @Column(name = "field_sorter_featurer_id")
    private Integer fieldSorterFeaturerId;

    @Type(PostgreSQLHStoreType.class)
    @Column(name = "field_sorter_params", columnDefinition = "hstore")
    private HashMap<String, String> fieldSorterParams;

    /** Loaded on demand (batch) for the management API DTO mapping — never persisted. */
    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private Kit<TwinClassFieldSearchPredicateEntity, UUID> predicateKit;

    @PrePersist
    public void onCreate() {
        id = UuidUtils.ifNullGenerate(id);
    }

    @Override
    public Integer getSorterFeaturerId() {
        return fieldSorterFeaturerId;
    }

    @Override
    public HashMap<String, String> getSorterParams() {
        return fieldSorterParams;
    }

    @Override
    public String easyLog(Level level) {
        switch (level) {
            case SHORT:
                return "twinClassFieldSearchEntity[" + id + "]";
            case NORMAL:
                return "twinClassFieldSearchEntity[id" + id + ", name:" + name + "]";
            default:
                return "twinClassFieldSearchEntity[id" + id + ", name:" + name + ", featurerId:" + fieldSorterFeaturerId + ", forseSotring:" + forceSorting + "]";
        }
    }
}