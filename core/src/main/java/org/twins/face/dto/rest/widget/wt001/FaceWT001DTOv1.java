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

    @Schema(description = "fields of the top-level filter forms of this table, in form order then field order. " +
            "A link field bound to a chain filter form carries that panel as its chainFilterForm; chain forms " +
            "are not listed as separate top-level filters")
    @RenderedConfig
    public List<FaceWT001FilterFormFieldDTOv1> filters;

    @Schema(description = "top-level twin create forms of this table (one per creatable twin class): fields with " +
            "required / preset flags. Chain create forms (a form chained to a field through its " +
            "chain_face_wt001_create_form_field_id) are not listed here - they arrive only nested as the " +
            "chainCreateForm of the field they are bound to")
    @RenderedConfig
    public List<FaceWT001CreateFormDTOv1> createForms;

    @Schema(description = "face modal id")
    @RelatedObject(type = FaceDTOv1.class, name = "modalFace")
    public UUID modalFaceId;

    @Schema(description = "context id, providing named search params values (mapped only in MANAGED face mode)")
    public UUID contextId;
}
