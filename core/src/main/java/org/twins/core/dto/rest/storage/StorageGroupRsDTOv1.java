package org.twins.core.dto.rest.storage;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.ResponseGroupDTOv1;

import java.util.List;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = true)
@Schema(name = "StorageGroupRsV1")
public class StorageGroupRsDTOv1 extends ResponseGroupDTOv1 {
    @Schema(description = "count results grouped by requested fields")
    public List<StorageGroupDTOv1> groups;
}
