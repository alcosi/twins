package org.twins.face.dto.rest.widget.wt005;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.face.RenderedConfig;
import org.twins.core.dto.rest.related.RelatedObject;
import org.twins.core.dto.rest.twinclass.TwinClassFieldDTOv1;
import org.twins.face.dto.rest.widget.FaceConfigWidgetDTOv1;

import java.util.List;
import java.util.UUID;

@Data
@Accessors(chain = true)
@Schema(name = "FaceConfigWT005v1", description = "Twin i18n field accordion widget")
public class FaceConfigWT005DTOv1 extends FaceConfigWidgetDTOv1 {
    @Schema(description = "uniq key")
    public String key;

    @Schema(description = "label for widget")
    public String label;

    @RelatedObject(type = TwinClassFieldDTOv1.class, name = "i18nTwinClassField")
    @Schema(description = "widget should display an accordion with translations for given field [by id]")
    public UUID i18nTwinClassFieldId;

    @Schema(description = "")
    @RenderedConfig
    public List<FaceConfigWT005AccordionItemDTOv1> accordionItems;
}
