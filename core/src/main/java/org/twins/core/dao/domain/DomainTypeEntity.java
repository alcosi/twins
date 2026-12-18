package org.twins.core.dao.domain;

import io.hypersistence.utils.hibernate.type.basic.PostgreSQLHStoreType;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.Accessors;
import org.cambium.common.EasyLoggable;
import org.cambium.featurer.annotations.FeaturerList;
import org.cambium.featurer.dao.FeaturerEntity;
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.Type;
import org.twins.core.dao.idp.IdentityProviderEntity;
import org.twins.core.featurer.domain.initiator.DomainInitiator;

import java.util.HashMap;
import java.util.UUID;

@Entity
@Table(name = "domain_type")
@DynamicUpdate
@Data
@Accessors(chain = true)
public class DomainTypeEntity implements EasyLoggable {
    @Id
    private String id;

    @Column(name = "name")
    private String name;

    @Column(name = "description")
    private String description;

    @Column(name = "default_user_group_manager_featurer_id")
    private Integer defaultUserGroupManagerFeaturerId;

    @Column(name = "domain_initiator_featurer_id")
    private Integer domainInitiatorFeaturerId;

    // no @Transient runtime twin for featurer legs: the runtime representation is the Featurer instance
    // resolved from the raw id via featurerService.getFeaturer(Integer, Class), not the FeaturerEntity
    @Deprecated // for specification only
    @Getter(AccessLevel.NONE)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    @FeaturerList(type = DomainInitiator.class)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "domain_initiator_featurer_id", insertable = false, updatable = false)
    private FeaturerEntity domainInitiatorFeaturerSpecOnly;

    @Type(PostgreSQLHStoreType.class)
    @Column(name = "domain_initiator_params", columnDefinition = "hstore")
    private HashMap<String, String> domainInitiatorParams;

    @Column(name = "default_identity_provider_id")
    private UUID defaultIdentityProviderId;

    @Deprecated // for specification only
    @Getter(AccessLevel.NONE)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "default_identity_provider_id", insertable = false, updatable = false)
    private IdentityProviderEntity defaultIdentityProviderSpecOnly;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private IdentityProviderEntity defaultIdentityProvider;

    @Type(PostgreSQLHStoreType.class)
    @Column(name = "default_user_group_manager_params", columnDefinition = "hstore")
    private HashMap<String, String> defaultUserGroupManagerParams;

    public String easyLog(Level level) {
        return "domainType[id:" + id + "]";
    }
}
