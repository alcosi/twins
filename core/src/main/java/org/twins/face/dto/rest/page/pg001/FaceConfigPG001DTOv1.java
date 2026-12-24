package org.twins.face.dto.rest.page.pg001;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.face.FaceDTOv1;
import org.twins.core.dto.rest.face.RenderedConfig;

import java.util.List;
import java.util.Set;

@Data
@Accessors(chain = true)
@Schema(name = "FaceConfigPG001v1")
@EqualsAndHashCode(callSuper = true)
public class FaceConfigPG001DTOv1 extends FaceDTOv1 {
    @Schema(description = "page title")
    public String title;

    @Schema(description = "page layout")
    public Set<String> styleClasses;

    @Schema(description = "page widgets list")
    @RenderedConfig
    public List<FaceConfigPG001WidgetDTOv1> widgets;
}
