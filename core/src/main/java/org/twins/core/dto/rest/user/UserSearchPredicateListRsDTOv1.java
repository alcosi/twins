package org.twins.core.dto.rest.user;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.ResponseRelatedObjectsDTOv1;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
@Schema(name = "UserSearchPredicateListRsV1")
public class UserSearchPredicateListRsDTOv1 extends ResponseRelatedObjectsDTOv1 {
    @Schema(description = "results - user search predicate list")
    public List<UserSearchPredicateDTOv1> userSearchPredicates;
}
