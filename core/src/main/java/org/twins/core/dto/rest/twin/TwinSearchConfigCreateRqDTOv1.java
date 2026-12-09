package org.twins.core.dto.rest.twin;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.Request;

import java.util.List;

@EqualsAndHashCode(callSuper = true)
@Data
@Accessors(chain = true)
@Schema(name = "TwinSearchConfigCreateRqV1")
public class TwinSearchConfigCreateRqDTOv1 extends Request {
    @Valid
    @Size(max = 50)
    @Schema(description = "configured searches create list")
    public List<TwinSearchConfigCreateDTOv1> searches;
}
