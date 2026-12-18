package org.twins.core.dao.worklog;

import jakarta.persistence.*;
import lombok.Data;
import org.cambium.common.util.UuidUtils;
import org.twins.core.enums.worklog.WorklogAction;

import java.util.UUID;

@Data
@Entity
@Table(name = "worklog_action_alien_permission")
public class WorklogActionAlienPermissionEntity {
    @Id
    private UUID id;

    @PrePersist
    protected void onCreate() {
        id = UuidUtils.ifNullGenerate(id);
    }

    @Column(name = "twin_class_id")
    private UUID twinClassId;

    @Column(name = "worklog_action_id")
    @Enumerated(EnumType.STRING)
    private WorklogAction worklogAction;

    @Column(name = "permission_id")
    private UUID permissionId;
}
