package org.twins.face.dto.rest.widget.wt012;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.face.dto.rest.widget.FaceConfigWidgetDTOv1;

import java.util.Map;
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

    @Schema(description = "configured worklog search id; worklog entries are fetched via /private/worklog/search/{searchId}/v1 with params = worklogSearchParams")
    public UUID worklogSearchId;

    @Schema(description = "worklog search named params values — the ready-to-re-send worklog search context: the FE passes this map as params without changes; the pointed twin restriction is already applied here by the backend")
    public Map<String, String> worklogSearchParams;

    @Schema(description = "configured user search id feeding the \"log time for another user\" input (the input is shown only when the pointed twin's actions contain WORKLOG_ADD_ALIEN); options are fetched via /private/user/search/{searchId}/v1 with params = alienUserSearchParams")
    public UUID alienUserSearchId;

    @Schema(description = "user search named params values — the ready-to-re-send context of the \"log time for another user\" options search: the FE passes this map as params without changes")
    public Map<String, String> alienUserSearchParams;

    @Schema(description = "styles, converted to css classes")
    public Set<String> styleClasses;
}
