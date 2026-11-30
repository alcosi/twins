package org.twins.core.dto.rest.attachment;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.Request;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
@Schema(name = "AttachmentRestrictionCountRqV1")
public class AttachmentRestrictionCountRqDTOv1 extends Request {
    @Schema(description = "Search params")
    public AttachmentRestrictionSearchDTOv1 search;
}
