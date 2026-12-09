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
@Table(name = "twin_class_search")
@FieldNameConstants
public class TwinClassSearchEntity implements EasyLoggable, ConfiguredSearch, Identifiable<UUID> {
    @Id
    private UUID id;

    @PrePersist
    protected void onCreate() {
        id = UuidUtils.ifNullGenerate(id);
    }

    @Column(name = "domain_id")
    private UUID domainId;

    @Column(name = "name")
    private String name;

    @Column(name = "force_sorting")
    private Boolean forceSorting;

    @Column(name = "class_sorter_featurer_id")
    private Integer classSorterFeaturerId;

    @Type(PostgreSQLHStoreType.class)
    @Column(name = "class_sorter_params", columnDefinition = "hstore")
    private HashMap<String, String> classSorterParams;

    /** Loaded on demand (batch) for the management API DTO mapping — never persisted. */
    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private Kit<TwinClassSearchPredicateEntity, UUID> predicateKit;

    @Override
    public Integer getSorterFeaturerId() {
        return classSorterFeaturerId;
    }

    @Override
    public HashMap<String, String> getSorterParams() {
        return classSorterParams;
    }

    @Override
    public String easyLog(Level level) {
        switch (level) {
            case SHORT:
                return "twinClassSearch[" + id + "]";
            case NORMAL:
                return "TwinClassSearch[id:" + id + ", name:" + name + "]";
            case DETAILED:
                return "TwinClassSearch[id:" + id + ", name:" + name + ", domainId:" + domainId + "]";
            default:
                return "TwinClassSearch[" + id + "]";
        }
    }
}
