package org.twins.core.dto.rest.storage;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.ResponseRelatedObjectsDTOv1;
import org.twins.core.dto.rest.resource.StorageDTOv1;

import java.util.List;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
@Schema(name = "StorageListRsV1")
public class StorageListRsDTOv1 extends ResponseRelatedObjectsDTOv1 {
    @Schema(description = "storages list")
    public List<StorageDTOv1> storages;
}
