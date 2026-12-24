package org.twins.core.dto.rest.datalist;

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
@Schema(name = "DataListOptionSearchConfigDeleteRqV1")
public class DataListOptionSearchConfigDeleteRqDTOv1 extends Request {
    @NotEmpty
    @Schema(description = "data list option search config id list to delete")
    public Set<UUID> dataListOptionSearchConfigIdList;
}
