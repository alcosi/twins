package org.twins.core.dto.rest.datalist;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.DTOExamples;
import org.twins.core.dto.rest.GroupDTOv1;
import org.twins.core.dto.rest.related.RelatedObject;

import java.util.UUID;

@EqualsAndHashCode(callSuper = true)
@Data
@Accessors(chain = true)
@Schema(name = "DataListSubsetGroupV1")
public class DataListSubsetGroupDTOv1 extends GroupDTOv1 {
    @Schema(description = "data list id", example = DTOExamples.UUID_ID)
    @RelatedObject(type = DataListDTOv1.class, name = "dataList")
    public UUID dataListId;
}
