package org.twins.core.dto.rest.worklog;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.DataDateRangeDTOv1;
import org.twins.core.dto.rest.DataTimeRangeDTOv1;
import org.twins.core.dto.rest.IntegerRangeDTOv1;

import java.util.Set;
import java.util.UUID;

@Data
@Accessors(chain = true)
@Schema(name = "WorklogSearchV1")
public class WorklogSearchDTOv1 {
    @Schema(description = "List of ids to select")
    private Set<UUID> idList;

    @Schema(description = "List of ids to exclude")
    private Set<UUID> idExcludeList;

    @Schema(description = "List of twin ids to select")
    private Set<UUID> twinIdList;

    @Schema(description = "List of twin ids to exclude")
    private Set<UUID> twinIdExcludeList;

    @Schema(description = "List of user ids (who the time is logged for) to select")
    private Set<UUID> userIdList;

    @Schema(description = "List of user ids (who the time is logged for) to exclude")
    private Set<UUID> userIdExcludeList;

    @Schema(description = "List of author user ids (who entered the log) to select")
    private Set<UUID> authorUserIdList;

    @Schema(description = "List of author user ids (who entered the log) to exclude")
    private Set<UUID> authorUserIdExcludeList;

    @Schema(description = "Description search strings to select")
    private Set<String> descriptionLikeList;

    @Schema(description = "Description search strings to exclude")
    private Set<String> descriptionNotLikeList;

    @Schema(description = "business date the work was done")
    public DataDateRangeDTOv1 loggedAt;

    @Schema(description = "server-managed timestamp of the last modification")
    public DataTimeRangeDTOv1 changedAt;

    @Schema(description = "minutes spent range")
    public IntegerRangeDTOv1 minutesSpent;
}
