package org.twins.face.dto.rest.page.pg002;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.face.FaceDTOv1;
import org.twins.core.dto.rest.face.RenderedConfig;
import org.twins.face.enums.page.FacePG002Layout;

import java.util.List;

@Data
@EqualsAndHashCode(callSuper = true)
@Accessors(chain = true)
@Schema(name = "FaceConfigPG002v1")
public class FaceConfigPG002DTOv1 extends FaceDTOv1 {
    @Schema(description = "page title")
    public String title;

    @Schema(description = "page layout")
    public FacePG002Layout layout;

    @Schema(description = "page widgets list - rendered above the tabs")
    @RenderedConfig
    public List<FaceConfigPG002WidgetDTOv1> widgets;

    @Schema(description = "page tabs list")
    @RenderedConfig
    public List<FaceConfigPG002TabDTOv1> tabs;
}
