package org.twins.core.dao.worklog;

import io.hypersistence.utils.hibernate.type.basic.PostgreSQLHStoreType;
import jakarta.persistence.*;
import lombok.Data;
import lombok.experimental.Accessors;
import lombok.experimental.FieldNameConstants;
import org.cambium.common.EasyLoggable;
import org.cambium.common.util.UuidUtils;
import org.hibernate.annotations.Type;
import org.twins.core.dao.annotation.ConfiguredSearch;

import java.util.HashMap;
import java.util.UUID;
import org.twins.core.domain.Identifiable;
import lombok.EqualsAndHashCode;
import lombok.ToString;
import org.cambium.common.kit.Kit;

@Entity
@Data
@Accessors(chain = true)
@Table(name = "worklog_search")
@FieldNameConstants
public class WorklogSearchEntity implements EasyLoggable, ConfiguredSearch, Identifiable<UUID> {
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

    @Column(name = "worklog_sorter_featurer_id")
    private Integer worklogSorterFeaturerId;

    @Type(PostgreSQLHStoreType.class)
    @Column(name = "worklog_sorter_params", columnDefinition = "hstore")
    private HashMap<String, String> worklogSorterParams;

    @Override
    public Integer getSorterFeaturerId() {
        return worklogSorterFeaturerId;
    }

    @Override
    public HashMap<String, String> getSorterParams() {
        return worklogSorterParams;
    }

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private Kit<WorklogSearchPredicateEntity, UUID> predicateKit;

    @Override
    public String easyLog(Level level) {
        switch (level) {
            case SHORT:
                return "worklogSearchEntity[" + id + "]";
            case NORMAL:
                return "worklogSearchEntity[id:" + id + ", name:" + name + "]";
            default:
                return "worklogSearchEntity[id:" + id + ", name:" + name + ", featurerId:" + worklogSorterFeaturerId + ", forceSorting:" + forceSorting + "]";
        }
    }
}
