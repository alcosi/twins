package org.twins.core.dto.rest.storage;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.Request;
import org.twins.core.enums.SortDirection;
import org.twins.core.enums.sort.StorageSortField;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
@Schema(name = "StorageSearchRqV1")
public class StorageSearchRqDTOv1 extends Request {
    @Valid
    @Schema(description = "search params")
    public StorageSearchDTOv1 search;

    @Schema(description = "Sort field. Default: createdAt")
    public StorageSortField sortField;

    @Schema(description = "Sort direction: ASC or DESC. Default: ASC")
    public SortDirection sortDirection;
}
