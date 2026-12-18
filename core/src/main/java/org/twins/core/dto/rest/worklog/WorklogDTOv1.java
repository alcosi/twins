package org.twins.core.dto.rest.worklog;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.DTOConfig;
import org.twins.core.dto.rest.DTOExamples;
import org.twins.core.dto.rest.related.RelatedObject;
import org.twins.core.dto.rest.twin.TwinDTOv2;
import org.twins.core.dto.rest.user.UserDTOv1;
import org.twins.core.enums.worklog.WorklogAction;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Set;
import java.util.UUID;

@Data
@Accessors(chain = true)
@Schema(name = "WorklogV1")
public class WorklogDTOv1 {
    @Schema(description = "id", example = DTOExamples.UUID_ID)
    public UUID id;

    @Schema(description = "twin id", example = DTOExamples.TWIN_ID)
    @RelatedObject(type = TwinDTOv2.class, name = "twin")
    public UUID twinId;

    @Schema(description = "user id — who the time is logged for", example = DTOExamples.USER_ID)
    @RelatedObject(type = UserDTOv1.class, name = "user")
    public UUID userId;

    @Schema(description = "author user id — who entered the log", example = DTOExamples.USER_ID)
    @RelatedObject(type = UserDTOv1.class, name = "authorUser")
    public UUID authorUserId;

    @JsonFormat(pattern = DTOConfig.DATE_ONLY_FORMAT)
    @Schema(description = "business date the work was done (the day the time is logged for)", example = DTOExamples.LOCAL_DATE)
    public LocalDate loggedAt;

    @Schema(description = "minutes spent", example = "90")
    public Integer minutesSpent;

    @Schema(description = "work description")
    public String description;

    @JsonFormat(pattern = DTOConfig.DATE_FORMAT)
    @Schema(description = "server-managed timestamp of the last modification of this entry", example = DTOExamples.INSTANT)
    public LocalDateTime changedAt;

    @Schema(description = "worklog actions available to the current user")
    public Set<WorklogAction> worklogActions;
}
