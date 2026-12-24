package org.twins.face.dto.rest.widget.wt004;


import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.attachment.AttachmentRestrictionDTOv1;
import org.twins.core.dto.rest.related.RelatedObject;
import org.twins.core.dto.rest.twinclass.TwinClassFieldDTOv1;
import org.twins.face.dto.rest.widget.FaceConfigWidgetDTOv1;

import java.util.UUID;

@Data
@EqualsAndHashCode(callSuper = true)
@Accessors(chain = true)
@Schema(name = "FaceConfigWT004v1", description = "Twin images simple gallery widget")
public class FaceConfigWT004DTOv1 extends FaceConfigWidgetDTOv1 {
    @Schema(description = "uniq key")
    public String key;

    @Schema(description = "some label for widget")
    public String label;

    @RelatedObject(type = TwinClassFieldDTOv1.class, name = "imagesTwinClassField")
    @Schema(description = "only images from given field [by id] should be taken, if empty - then all twins images")
    public UUID imagesTwinClassFieldId;

    @Schema(description = "boolean upload flag")
    public boolean uploadable;

    @RelatedObject(type = AttachmentRestrictionDTOv1.class, name = "attachmentRestriction")
    @Schema(description = "restriction id")
    public UUID restrictionId;
}
