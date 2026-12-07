package org.twins.face.dto.rest.navbar.nb001;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.related.RelatedObject;
import org.twins.core.dto.rest.twinpointer.TwinPointerValidatorRuleDTOv1;

import java.util.List;
import java.util.UUID;

@Data
@Accessors(chain = true)
@Schema(name = "FaceNB001BreadcrumbsV1", description = "NB001 breadcrumbs config variant (admin config listing; NOT embedded into the rendered navbar DTO - a dedicated search API serves it)")
public class FaceNB001BreadcrumbsDTOv1 {

    @Schema(description = "id")
    private UUID id;

    @Schema(description = "name")
    private String name;

    @Schema(description = "menu item to highlight when this variant is applied; " +
            "when null the FE falls back to matching menu item targetTwinId against breadcrumbs twinIds")
    private UUID activeMenuItemId;

    @Schema(description = "configured items in trail order; twins are not resolved here (the variant can apply to many twins)")
    private List<FaceNB001BreadcrumbsItemDTOv1> items;

    @Schema(description = "twin pointer validator rule id selecting this variant")
    @RelatedObject(type = TwinPointerValidatorRuleDTOv1.class, name = "twinPointerValidatorRule")
    private UUID twinPointerValidatorRuleId;
}
