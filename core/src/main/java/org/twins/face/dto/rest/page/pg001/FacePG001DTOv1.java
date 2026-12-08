package org.twins.face.dto.rest.page.pg001;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.face.FaceDTOv1;
import org.twins.core.dto.rest.face.RenderedConfig;
import org.twins.core.dto.rest.related.RelatedObject;
import org.twins.core.dto.rest.twinpointer.TwinPointerValidatorRuleDTOv1;

import java.util.List;
import java.util.Set;
import java.util.UUID;

@Data
@Accessors(chain = true)
@Schema(name = "FacePG001v1")
@EqualsAndHashCode(callSuper = true)
public class FacePG001DTOv1 extends FaceDTOv1 {
    @Schema(description = "page title")
    public String title;

    @Schema(description = "page layout")
    public Set<String> styleClasses;

    @Schema(description = "page widgets list")
    @RenderedConfig
    public List<FacePG001WidgetDTOv1> widgets;

    @Schema(description = "twin pointer validator rule id (mapped only in MANAGED face mode)")
    @RelatedObject(type = TwinPointerValidatorRuleDTOv1.class, name = "twinPointerValidatorRule")
    public UUID twinPointerValidatorRuleId;
}
