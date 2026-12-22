package org.twins.face.dto.rest.widget.wt001;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.face.FaceDTOv1;
import org.twins.core.dto.rest.face.RenderedConfig;
import org.twins.core.dto.rest.related.RelatedObject;
import org.twins.face.dto.rest.widget.FaceWidgetDTOv1;
import org.twins.face.enums.widget.FaceWT001ViewMode;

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

    @Schema(description = "default view mode of the widget, TABLE if not configured")
    public FaceWT001ViewMode defaultViewMode;

    @Schema(description = "show given columns from table and filter")
    @RenderedConfig
    public List<FaceWT001ColumnDTOv1> columns;

    @Schema(description = "twin class fields, available for row grouping")
    @RenderedConfig
    public List<FaceWT001GroupingDTOv1> groupings;

    @Schema(description = "top-level filter forms of this table: the root forms (root = true) valid for the twin. " +
            "A filter form that is no root is reached only as the chainFilterForm of the field it is bound to " +
            "(a filter form field or a create form field); a root can be such a chain form at the same time and " +
            "then arrives both ways")
    @RenderedConfig
    public List<FaceWT001FilterFormDTOv1> filterForms;

    @Schema(description = "top-level twin create forms of this table: the root forms (root = true) valid for the twin " +
            "(one per creatable twin class), with fields with required / preset flags. A create form that is no root " +
            "is reached only as the chainCreateForm of the field it is bound to; a root can be such a chain form " +
            "at the same time and then arrives both ways")
    @RenderedConfig
    public List<FaceWT001CreateFormDTOv1> createForms;

    @Schema(description = "face modal id")
    @RelatedObject(type = FaceDTOv1.class, name = "modalFace")
    public UUID modalFaceId;

    @Schema(description = "context id, providing named search params values (mapped only in MANAGED face mode)")
    public UUID contextId;
}
