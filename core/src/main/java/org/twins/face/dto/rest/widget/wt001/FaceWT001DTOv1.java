package org.twins.face.dto.rest.widget.wt001;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.DTOExamples;
import org.twins.core.dto.rest.face.FaceDTOv1;
import org.twins.core.dto.rest.related.RelatedObject;
import org.twins.core.dto.rest.twinclass.TwinClassFieldDTOv1;
import org.twins.core.dto.rest.twinclass.TwinClassFieldSearchConfigDTOv1;
import org.twins.face.dto.rest.widget.FaceWidgetDTOv1;

import java.util.List;
import java.util.Map;
import java.util.UUID;


@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = true)
@Schema(name = "FaceWT001v1")
public class FaceWT001DTOv1 extends FaceWidgetDTOv1 {
    @Schema(description = "uniq key")
    public String key;

    @Schema(description = "UI label for item")
    public String label;

    @Schema(description = "twins of given twin class id")
    public UUID twinClassId;

    @Schema(description = "searchId")
    public UUID searchId;

    @Schema(description = "Search named params values")
    public Map<String, String> searchParams;

    @Schema(description = "show create button", example = DTOExamples.BOOLEAN_TRUE)
    public boolean showCreateButton = true;

    @Schema(description = "show given columns from table and filter")
    public List<FaceWT001ColumnDTOv1> columns;

    @Schema(description = "twin class field ids, available for row grouping (resolved from the configured group-by field search)")
    @RelatedObject(type = TwinClassFieldDTOv1.class, name = "groupByTwinClassField")
    public List<UUID> groupByTwinClassFieldIds;

    @Schema(description = "face modal id")
    @RelatedObject(type = FaceDTOv1.class, name = "modalFace")
    public UUID modalFaceId;

    @Schema(description = "context id, providing named search params values (mapped only in MANAGED face mode)")
    public UUID contextId;

    @Schema(description = "twin class field search id, selecting the group-by field set (mapped only in MANAGED face mode)")
    @RelatedObject(type = TwinClassFieldSearchConfigDTOv1.class, name = "groupByTwinClassFieldSearch")
    public UUID groupByTwinClassFieldSearchId;
}
