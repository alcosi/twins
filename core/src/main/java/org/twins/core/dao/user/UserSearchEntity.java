package org.twins.core.dao.user;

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
@Table(name = "user_search")
@FieldNameConstants
public class UserSearchEntity implements EasyLoggable, ConfiguredSearch, Identifiable<UUID> {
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

    @Column(name = "user_sorter_featurer_id")
    private Integer userSorterFeaturerId;

    @Type(PostgreSQLHStoreType.class)
    @Column(name = "user_sorter_params", columnDefinition = "hstore")
    private HashMap<String, String> userSorterParams;

    /** Loaded on demand (batch) for the management API DTO mapping — never persisted. */
    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private Kit<UserSearchPredicateEntity, UUID> predicateKit;

    @Override
    public Integer getSorterFeaturerId() {
        return userSorterFeaturerId;
    }

    @Override
    public HashMap<String, String> getSorterParams() {
        return userSorterParams;
    }

    @Override
    public String easyLog(Level level) {
        return switch (level) {
            case SHORT -> "userSearch[id:" + id + "]";
            default -> "userSearch[id:" + id + ", name: " + name + "]";
        };
    }
}

