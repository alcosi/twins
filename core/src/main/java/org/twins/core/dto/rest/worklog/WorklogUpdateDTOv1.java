package org.twins.core.dto.rest.worklog;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.DTOConfig;
import org.twins.core.dto.rest.DTOExamples;

import java.time.LocalDate;
import java.util.UUID;

@Data
@Accessors(chain = true)
@Schema(name = "WorklogUpdateV1")
public class WorklogUpdateDTOv1 {
    @NotNull
    @Schema(description = "id", example = DTOExamples.UUID_ID)
    public UUID id;

    @Min(1)
    @Schema(description = "minutes spent; null = do not change", example = "90")
    public Integer minutesSpent;

    @JsonFormat(pattern = DTOConfig.DATE_ONLY_FORMAT)
    @Schema(description = "business date the work was done; null = do not change", example = DTOExamples.LOCAL_DATE)
    public LocalDate loggedAt;

    @Schema(description = "work description; null = do not change")
    public String description;

    @Schema(description = "reassign the log to another user; requires the WORKLOG_MANAGE permission or the WORKLOG_ADD_ALIEN twin action granted on the twin's class; null = do not change", example = DTOExamples.USER_ID)
    public UUID userId;
}
