package org.twins.core.dto.rest.user;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.Request;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
@Schema(name = "UserSearchPredicateCountRqV1")
public class UserSearchPredicateCountRqDTOv1 extends Request {
    @Schema(description = "search params")
    public UserSearchPredicateSearchDTOv1 search;
}
