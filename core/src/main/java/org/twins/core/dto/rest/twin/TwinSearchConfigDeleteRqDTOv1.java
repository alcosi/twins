package org.twins.core.dto.rest.twin;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import java.util.Set;
import java.util.UUID;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.Request;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
@Schema(name = "TwinSearchConfigDeleteRqV1")
public class TwinSearchConfigDeleteRqDTOv1 extends Request {
    @NotEmpty
    @Schema(description = "twin search config id list to delete")
    public Set<UUID> twinSearchConfigIdList;
}
