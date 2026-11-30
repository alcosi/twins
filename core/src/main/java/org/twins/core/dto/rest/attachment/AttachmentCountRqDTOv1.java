package org.twins.core.dto.rest.attachment;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.Request;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
@Schema(name = "AttachmentCountRqV1")
public class AttachmentCountRqDTOv1 extends Request {
    @Schema(description = "Search params")
    public AttachmentSearchDTOv1 search;
}
