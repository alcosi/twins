package org.twins.core.dto.rest.twin;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.DTOExamples;
import org.twins.core.dto.rest.GroupDTOv1;
import org.twins.core.dto.rest.businessaccount.BusinessAccountDTOv1;
import org.twins.core.dto.rest.related.RelatedObject;
import org.twins.core.dto.rest.twinclass.TwinClassDTOv1;
import org.twins.core.dto.rest.twinstatus.TwinStatusDTOv1;
import org.twins.core.dto.rest.user.UserDTOv1;

import java.util.Map;
import java.util.UUID;

@EqualsAndHashCode(callSuper = true)
@Data
@Accessors(chain = true)
@Schema(name = "TwinGroupV1")
public class TwinGroupDTOv1 extends GroupDTOv1 {
    @Schema(description = "Twin class id", example = DTOExamples.UUID_ID)
    @RelatedObject(type = TwinClassDTOv1.class, name = "twinClass")
    public UUID twinClassId;

    @Schema(description = "Twin status id", example = DTOExamples.UUID_ID)
    @RelatedObject(type = TwinStatusDTOv1.class, name = "twinStatus")
    public UUID twinStatusId;

    @Schema(description = "Owner business account id", example = DTOExamples.UUID_ID)
    @RelatedObject(type = BusinessAccountDTOv1.class, name = "ownerBusinessAccount")
    public UUID ownerBusinessAccountId;

    @Schema(description = "Owner user id", example = DTOExamples.UUID_ID)
    @RelatedObject(type = UserDTOv1.class, name = "ownerUser")
    public UUID ownerUserId;

    @Schema(description = "Created by user id", example = DTOExamples.UUID_ID)
    @RelatedObject(type = UserDTOv1.class, name = "createdByUser")
    public UUID createdByUserId;

    @Schema(description = "Assigner user id", example = DTOExamples.UUID_ID)
    @RelatedObject(type = UserDTOv1.class, name = "assignerUser")
    public UUID assignerUserId;

    @Schema(description = "Head twin id", example = DTOExamples.UUID_ID)
    @RelatedObject(type = TwinDTOv2.class, name = "headTwin")
    public UUID headTwinId;

    @Schema(description = "Dynamic field values this group is keyed by: twin class field id -> storage value " +
            "(number/text/boolean/timestamp/dataList option id/user id/linked twin id). One entry per dynamic " +
            "group field from the request. Entity-referencing values are resolved into relatedObjects " +
            "(dataListsOptionMap/userMap/twinMap) when the corresponding show mode is requested")
    public Map<UUID, Object> groupedFieldValues;
}
