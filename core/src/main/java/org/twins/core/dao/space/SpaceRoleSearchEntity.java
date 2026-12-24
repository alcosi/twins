package org.twins.core.dao.space;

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

@Entity
@Data
@Accessors(chain = true)
@Table(name = "space_role_search")
@FieldNameConstants
public class SpaceRoleSearchEntity implements EasyLoggable, ConfiguredSearch {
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

    @Column(name = "space_role_sorter_featurer_id")
    private Integer roleSorterFeaturerId;

    @Type(PostgreSQLHStoreType.class)
    @Column(name = "space_role_sorter_params", columnDefinition = "hstore")
    private HashMap<String, String> roleSorterParams;

    @Override
    public Integer getSorterFeaturerId() {
        return roleSorterFeaturerId;
    }

    @Override
    public HashMap<String, String> getSorterParams() {
        return roleSorterParams;
    }

    @Override
    public String easyLog(Level level) {
        switch (level) {
            case SHORT:
                return "spaceRoleSearchEntity[" + id + "]";
            case NORMAL:
                return "spaceRoleSearchEntity[id:" + id + ", name:" + name + "]";
            default:
                return "spaceRoleSearchEntity[id:" + id + ", name:" + name + ", featurerId:" + roleSorterFeaturerId + ", forceSorting:" + forceSorting + "]";
        }
    }
}
