package org.twins.face.dto.rest.page.pg002;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.DTOExamples;
import org.twins.core.dto.rest.face.RenderedConfig;
import org.twins.core.dto.rest.related.RelatedObject;
import org.twins.core.dto.rest.resource.ResourceDTOv1;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Data
@Accessors(chain = true)
@Schema(name = "FaceConfigPG002TabV1")
public class FaceConfigPG002TabDTOv1 {
    @Schema(description = "id")
    public UUID id;

    @Schema(description = "page title")
    public String title;

    @Schema(description = "page layout")
    public Set<String> styleClasses;

    @Schema(description = "tab widgets list")
    @RenderedConfig
    public List<FaceConfigPG002TabWidgetDTOv1> widgets;

    @Schema(description = "parent face tab id - a tab can be nested in another tab")
    public UUID parentFaceTabId;

    @Schema(description = "children")
    @RenderedConfig
    public List<FaceConfigPG002TabDTOv1> children;

    @Schema(description = "saved twin search id for the counter badge", example = DTOExamples.SEARCH_ID)
    public UUID counterTwinSearchId;

    @Schema(description = "the params of the counter badge search: the values collected from the tab's configured " +
            "search context for the current request twin - the backend counts the badge with the same params; " +
            "re-send the map as the params of the twin search call to recount a single badge; " +
            "empty when the tab configures no search context")
    public Map<String, String> counterTwinSearchParams;

    @Schema(description = "twins count matching the saved search; null when the tab has no own search and no aggregate")
    public Long counter;

    @Schema(name = "order")
    public Integer order;

    @Schema(description = "parent page config id")
    public UUID facePG002Id;

    @Deprecated
    @Schema(deprecated = true, description = "icon url. Deprecated: use iconResourceId with the iconResource related object; never filled today")
    public String icon;

    @Schema(description = "icon resource id")
    @RelatedObject(type = ResourceDTOv1.class, name = "iconResource")
    public UUID iconResourceId;
}
