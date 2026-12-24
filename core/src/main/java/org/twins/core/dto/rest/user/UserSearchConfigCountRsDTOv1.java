package org.twins.core.dto.rest.user;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.Response;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = true)
@Schema(name = "UserSearchConfigCountRsV1")
public class UserSearchConfigCountRsDTOv1 extends Response {
    @Schema(description = "user search configs count matching the search")
    public Long count;
}
