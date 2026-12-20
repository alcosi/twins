package org.twins.face.dto.rest.widget.wt001;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.DTOExamples;
import org.twins.core.dto.rest.face.FaceDTOv1;
import org.twins.core.dto.rest.face.RenderedConfig;
import org.twins.core.dto.rest.related.RelatedObject;
import org.twins.face.dao.widget.wt001.FaceWT001Entity;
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

    @Schema(description = "default view mode of the widget, TABLE if not configured")
    public FaceWT001Entity.DefaultViewMode defaultViewMode;

    @Schema(description = "show given columns from table and filter")
    @RenderedConfig
    public List<FaceWT001ColumnDTOv1> columns;

    @Schema(description = "twin class fields, available for row grouping")
    @RenderedConfig
    public List<FaceWT001GroupingDTOv1> groupings;

    @Schema(description = "twin class fields, available in the filter panel")
    @RenderedConfig
    public List<FaceWT001FilterDTOv1> filters;

    @Schema(description = "face modal id")
    @RelatedObject(type = FaceDTOv1.class, name = "modalFace")
    public UUID modalFaceId;

    @Schema(description = "context id, providing named search params values (mapped only in MANAGED face mode)")
    public UUID contextId;
}
