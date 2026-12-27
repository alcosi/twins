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
@Table(name = "space_role_user_search")
@FieldNameConstants
public class SpaceRoleUserSearchEntity implements EasyLoggable, ConfiguredSearch {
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

    @Column(name = "space_role_user_sorter_featurer_id")
    private Integer spaceRoleUserSorterFeaturerId;

    @Type(PostgreSQLHStoreType.class)
    @Column(name = "space_role_user_sorter_params", columnDefinition = "hstore")
    private HashMap<String, String> spaceRoleUserSorterParams;

    @Override
    public Integer getSorterFeaturerId() {
        return spaceRoleUserSorterFeaturerId;
    }

    @Override
    public HashMap<String, String> getSorterParams() {
        return spaceRoleUserSorterParams;
    }

    @Override
    public String easyLog(Level level) {
        switch (level) {
            case SHORT:
                return "spaceRoleUserSearchEntity[" + id + "]";
            case NORMAL:
                return "spaceRoleUserSearchEntity[id:" + id + ", name:" + name + "]";
            default:
                return "spaceRoleUserSearchEntity[id:" + id + ", name:" + name + ", featurerId:" + spaceRoleUserSorterFeaturerId + ", forceSorting:" + forceSorting + "]";
        }
    }
}
