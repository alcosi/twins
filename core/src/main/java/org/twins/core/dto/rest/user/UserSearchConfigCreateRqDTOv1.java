package org.twins.core.dto.rest.user;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.Request;

import java.util.List;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
@Schema(name = "UserSearchConfigCreateRqV1")
public class UserSearchConfigCreateRqDTOv1 extends Request {
    @Valid
    @Size(max = 50)
    @Schema(description = "configured searches create list")
    public List<UserSearchConfigCreateDTOv1> searches;
}
