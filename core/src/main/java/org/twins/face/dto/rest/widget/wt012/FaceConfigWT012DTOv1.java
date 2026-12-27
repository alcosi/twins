package org.twins.face.dto.rest.widget.wt012;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.face.dto.rest.widget.FaceConfigWidgetDTOv1;

import java.util.Set;
import java.util.UUID;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = true)
@Schema(name = "FaceConfigWT012v1")
public class FaceConfigWT012DTOv1 extends FaceConfigWidgetDTOv1 {
    @Schema(description = "widget key")
    public String key;

    @Schema(description = "widget label, empty falls back to FE default \"Worklog\"")
    public String label;

    @Schema(description = "configured worklog search id; worklog entries are fetched via /private/worklog/search/{searchId}/v1 with params.twinId = pointedTwinId (WorklogFinder.PARAM_CURRENT_TWIN_ID)")
    public UUID worklogSearchId;

    @Schema(description = "styles, converted to css classes")
    public Set<String> styleClasses;
}
