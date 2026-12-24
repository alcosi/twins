package org.twins.core.dao.search;

import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;
import lombok.experimental.Accessors;
import org.cambium.common.EasyLoggable;
import org.hibernate.query.SortDirection;

import java.util.UUID;
import org.twins.core.domain.Identifiable;
import lombok.experimental.FieldNameConstants;
import lombok.Getter;
import lombok.AccessLevel;

@Entity
@Data
@Accessors(chain = true)
@Table(name = "twin_search_sort")
@FieldNameConstants
public class TwinSearchSortEntity implements EasyLoggable, Identifiable<UUID> {
    @Id
    private UUID id;

    @Column(name = "twin_search_id")
    private UUID twinSearchId;

    @Column(name = "`order`")
    @Basic
    private Integer order; // use wrapper to avoid primitive default

    @Column(name = "twin_class_field_id")
    private UUID twinClassFieldId;

    @Enumerated(EnumType.STRING)
    @Column(name = "direction")
    private SortDirection direction;

    @Deprecated // for specification only
    @Getter(AccessLevel.NONE)
    @ManyToOne(fetch = FetchType.LAZY)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    @JoinColumn(name = "twin_search_id", insertable = false, updatable = false, nullable = false)
    private TwinSearchEntity searchSpecOnly;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private TwinSearchEntity search;

    public String easyLog(Level level) {
        switch (level) {
            case SHORT:
                return "twinSearchSort[" + id + "]";
            default:
                return "twinSearchSort[id:" + id + ", twinSearchId:" + twinSearchId + ", twinClassFieldId:" + twinClassFieldId + ", dir:" + direction + "]";
        }
    }
}
