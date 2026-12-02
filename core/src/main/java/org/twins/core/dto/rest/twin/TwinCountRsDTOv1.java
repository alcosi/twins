package org.twins.core.dto.rest.twin;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.ResponseGroupDTOv1;

import java.util.List;

/**
 * @deprecated kept for backward compatibility of the legacy grouped-count endpoint
 * ({@code POST /private/twin/count/v1}): same payload as {@code TwinGroupRsDTOv1} but with
 * the legacy {@code counts} field name. Use {@code TwinGroupRsDTOv1} instead.
 */
@Deprecated
@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = true)
@Schema(name = "TwinCountRsV1", deprecated = true)
public class TwinCountRsDTOv1 extends ResponseGroupDTOv1 {
    @Schema(description = "Count results grouped by requested fields")
    public List<TwinGroupDTOv1> counts;
}
