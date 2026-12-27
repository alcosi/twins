package org.twins.face.dto.rest.widget.wt008;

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
@Schema(name = "FaceConfigWT008v1")
public class FaceConfigWT008DTOv1 extends FaceConfigWidgetDTOv1 {
    @Schema(description = "widget key")
    public String key;

    @Schema(description = "widget label, empty falls back to FE default \"Comments\"")
    public String label;

    @Schema(description = "configured comment search id; comments are fetched via /private/comment/search/{searchId}/v1 with params = twinCommentSearchParams")
    public UUID twinCommentSearchId;

    @Schema(description = "comment search named params values — the ready-to-re-send comment search context: the FE passes this map as params without changes; the pointed twin restriction is already applied here by the backend")
    public Map<String, String> twinCommentSearchParams;

    @Schema(description = "styles, converted to css classes")
    public Set<String> styleClasses;
}
