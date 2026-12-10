package org.twins.core.dao.worklog;

import jakarta.persistence.*;
import lombok.Data;
import org.cambium.common.util.UuidUtils;
import org.twins.core.enums.worklog.WorklogAction;

import java.util.UUID;

@Entity
@Data
@Table(name = "worklog_action_self")
public class WorklogActionSelfEntity {
    @Id
    private UUID id;

    @PrePersist
    protected void onCreate() {
        id = UuidUtils.ifNullGenerate(id);
    }

    @Column(name = "twin_class_id")
    private UUID twinClassId;

    @Column(name = "restrict_worklog_action_id")
    @Enumerated(EnumType.STRING)
    private WorklogAction restrictWorklogAction;
}
