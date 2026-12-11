package org.twins.core.dto.rest.attachment;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.Response;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = true)
@Schema(name = "AttachmentRestrictionCountRsV1")
public class AttachmentRestrictionCountRsDTOv1 extends Response {
    @Schema(description = "attachment restrictions count matching the search")
    public Long count;
}
