package org.twins.core.dao.worklog;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.Accessors;
import lombok.experimental.FieldNameConstants;
import org.cambium.common.util.UuidUtils;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.user.UserEntity;
import org.twins.core.domain.Identifiable;
import org.twins.core.enums.worklog.WorklogAction;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;

/**
 * Time log entry on a twin. {@code authorUserId} is who entered the log (always the current user,
 * server-side); {@code userId} is who the time is logged for (may differ when a manager logs time
 * for someone else).
 */
@Entity
@Getter
@Setter
@Table(name = "worklog")
@Accessors(chain = true)
@FieldNameConstants
public class WorklogEntity implements Identifiable<UUID> {
    @Id
    private UUID id;

    @PrePersist
    protected void onCreate() {
        id = UuidUtils.ifNullGenerate(id);
    }

    @Column(name = "twin_id")
    private UUID twinId;

    @Column(name = "user_id")
    private UUID userId;

    @Column(name = "author_user_id")
    private UUID authorUserId;

    /**
     * Business date the work was done (the day the time is logged for). User-provided, defaults
     * to the current date. Deliberately a plain date, not an instant — unlike {@link #changedAt},
     * which is the server-managed timestamp of the last modification of this entry.
     */
    @Column(name = "logged_at")
    private LocalDate loggedAt;

    @Column(name = "minutes_spent")
    private Integer minutesSpent;

    @Column(name = "description")
    private String description;

    /** Server-managed timestamp of the last modification; null until the first update. */
    @Column(name = "changed_at")
    private Timestamp changedAt;

    @Deprecated // for specification only
    @Getter(AccessLevel.NONE)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "twin_id", insertable = false, updatable = false, nullable = false)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private TwinEntity twinSpecOnly;

    @Deprecated // for specification only
    @Getter(AccessLevel.NONE)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", insertable = false, updatable = false, nullable = false)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private UserEntity userSpecOnly;

    @Deprecated // for specification only
    @Getter(AccessLevel.NONE)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "author_user_id", insertable = false, updatable = false, nullable = false)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private UserEntity authorUserSpecOnly;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private TwinEntity twin;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private UserEntity user;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private UserEntity authorUser;

    /** Actions (EDIT/DELETE) available to the current user on this entry; filled by WorklogActionService. */
    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private Set<WorklogAction> worklogActions;
}
