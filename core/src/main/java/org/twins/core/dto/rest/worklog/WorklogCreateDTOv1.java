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
@Schema(name = "WorklogCreateV1")
public class WorklogCreateDTOv1 {
    @NotNull
    @Schema(description = "twin id", example = DTOExamples.TWIN_ID)
    public UUID twinId;

    @NotNull
    @Min(1)
    @Schema(description = "minutes spent", example = "90")
    public Integer minutesSpent;

    @JsonFormat(pattern = DTOConfig.DATE_ONLY_FORMAT)
    @Schema(description = "business date the work was done; defaults to today", example = DTOExamples.LOCAL_DATE)
    public LocalDate loggedAt;

    @Schema(description = "work description")
    public String description;

    @Schema(description = "log time for another user; requires the WORKLOG_MANAGE permission or the WORKLOG_ADD_ALIEN twin action granted on the twin's class; defaults to the current user", example = DTOExamples.USER_ID)
    public UUID userId;
}
