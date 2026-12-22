package org.twins.face.dto.rest.page.pg002;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.DTOExamples;
import org.twins.core.dto.rest.face.RenderedConfig;
import org.twins.core.dto.rest.related.RelatedObject;
import org.twins.core.dto.rest.resource.ResourceDTOv1;
import org.twins.core.dto.rest.twinpointer.TwinPointerValidatorRuleDTOv1;

import java.util.List;
import java.util.Set;
import java.util.UUID;

@Data
@Accessors(chain = true)
@Schema(name = "FacePG002TabV1")
public class FacePG002TabDTOv1 {
    @Schema(description = "id")
    public UUID id;

    @Schema(description = "page title")
    public String title;

    @Schema(description = "Icon url. Might be relative")
    public String icon;

    @Schema(description = "page layout")
    public Set<String> styleClasses;

    @Schema(description = "tab widgets list")
    @RenderedConfig
    public List<FacePG002TabWidgetDTOv1> widgets;

    @Schema(description = "parent face tab id - a tab can be nested in another tab")
    public UUID parentFaceTabId;

    @Schema(description = "children")
    @RenderedConfig
    public List<FacePG002TabDTOv1> children;

    @Schema(description = "saved twin search id for the counter badge", example = DTOExamples.SEARCH_ID)
    public UUID counterTwinSearchId;

    @Schema(description = "when true and no counterTwinSearchId is set, the counter badge is computed as the sum of direct children counters (no extra search execution)")
    public boolean counterAggregate;

    @Schema(description = "twins count matching the saved search; filled only when counterTwinSearchId is set or counterAggregate is true")
    public Long counter;

    @Schema(name = "order")
    public Integer order;

    @Schema(description = "parent page config id (mapped only in MANAGED face mode)")
    public UUID facePG002Id;

    @Schema(description = "twin pointer validator rule id (mapped only in MANAGED face mode)")
    @RelatedObject(type = TwinPointerValidatorRuleDTOv1.class, name = "twinPointerValidatorRule")
    public UUID twinPointerValidatorRuleId;

    @Schema(description = "icon resource id (mapped only in MANAGED face mode)")
    @RelatedObject(type = ResourceDTOv1.class, name = "iconResource")
    public UUID iconResourceId;
}
