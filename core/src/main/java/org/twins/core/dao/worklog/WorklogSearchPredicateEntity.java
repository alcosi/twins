package org.twins.core.dao.worklog;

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
@Table(name = "worklog_search_predicate")
@FieldNameConstants
public class WorklogSearchPredicateEntity implements EasyLoggable, ConfiguredSearchPredicate, Identifiable<UUID> {
    @Id
    private UUID id;

    @PrePersist
    protected void onCreate() {
        id = UuidUtils.ifNullGenerate(id);
    }

    @Column(name = "worklog_search_id")
    private UUID worklogSearchId;

    @Column(name = "worklog_finder_featurer_id")
    private Integer worklogFinderFeaturerId;

    @Type(PostgreSQLHStoreType.class)
    @Column(name = "worklog_finder_params", columnDefinition = "hstore")
    private HashMap<String, String> worklogFinderParams;

    @Override
    public Integer getFinderFeaturerId() {
        return worklogFinderFeaturerId;
    }

    @Override
    public HashMap<String, String> getFinderParams() {
        return worklogFinderParams;
    }

    @Deprecated // for specification only
    @Getter(AccessLevel.NONE)
    @ManyToOne(fetch = FetchType.LAZY)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    @JoinColumn(name = "worklog_search_id", insertable = false, updatable = false, nullable = false)
    private WorklogSearchEntity worklogSearchSpecOnly;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private WorklogSearchEntity worklogSearch;

    @Override
    public String easyLog(Level level) {
        switch (level) {
            case SHORT:
                return "worklogSearchPredicate[" + id + "]";
            case NORMAL:
                return "worklogSearchPredicate[id:" + id + ", searchId:" + worklogSearchId + "]";
            default:
                return "worklogSearchPredicate[id:" + id + ", searchId:" + worklogSearchId + ", featurerId:" + worklogFinderFeaturerId + "]";
        }
    }
}
