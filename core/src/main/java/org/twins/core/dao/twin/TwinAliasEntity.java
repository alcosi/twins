
package org.twins.core.dao.twin;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.Accessors;
import lombok.experimental.FieldNameConstants;
import org.cambium.common.util.UuidUtils;
import org.twins.core.domain.Identifiable;
import org.twins.core.enums.twin.TwinAliasType;

import java.sql.Timestamp;
import java.util.UUID;

@Entity
@Data
@Accessors(chain = true)
@FieldNameConstants
@Table(name = "twin_alias")
public class TwinAliasEntity implements Identifiable<UUID> {
    @Id
    private UUID id;

    @PrePersist
    protected void onCreate() {
        id = UuidUtils.ifNullGenerate(id);
    }

    @Column(name = "alias_value")
    private String alias;

    @Column(name = "twin_alias_type_id")
    @Enumerated(EnumType.STRING)
    private TwinAliasType aliasTypeId;

    @Column(name = "twin_id")
    private UUID twinId;

    @Column(name = "user_id")
    private UUID userId;

    @Column(name = "domain_id")
    private UUID domainId;

    @Column(name = "business_account_id")
    private UUID businessAccountId;

    @Column(name = "created_at")
    private Timestamp createdAt;

    @Column(name = "archived")
    private boolean archived;

    /**
     * Number allocated by the counter for this alias (D: domain_alias_register.alias_counter, C: twin_class_alias_register.alias_counter,
     * B: twin_business_account_alias_counter.alias_counter, S/K/T: space counters). Allocated once at creation;
     * the alias generator only reads it.
     */
    @Column(name = "counter")
    private Integer counter;

    @Deprecated // for specification only
    @Getter(AccessLevel.NONE)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "twin_id", insertable = false, updatable = false, nullable = true)
    private TwinEntity twinSpecOnly;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private TwinEntity twin;
}
