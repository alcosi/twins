package org.twins.face.domain.widget.wt001;

import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.domain.face.FaceConfigVariant;
import org.twins.face.dao.widget.wt001.FaceWT001FilterFormFieldEntity;

import java.util.Map;

/**
 * A field row of a WT001 filter form resolved for the current request context (inside a
 * {@link FaceWT001FilterFormConfig}) — the source object of the field mapping of
 * {@code FaceConfigWT001FilterFormMapper}.
 */
@Data
@Accessors(chain = true)
public class FaceWT001FilterFormFieldConfig implements FaceConfigVariant<FaceWT001FilterFormFieldEntity> {
    private FaceWT001FilterFormFieldEntity configEntity;

    /**
     * The params of the field's dropdown search — the values collected from the field's configured search
     * context ({@code face_wt001_filter_form_field.search_context_id}) for the current request twin; empty
     * when the field configures no context. The FE re-sends the map as the params of the search call.
     */
    private Map<String, String> searchParams;

    /**
     * The chain filter form bound to the field (the panel narrowing the dropdown of a link field), resolved
     * for the twin together with its own fields. Null when the field has no chain form bound or the bound
     * form's variant rule is not valid for the twin.
     */
    private FaceWT001FilterFormConfig chainFilterForm;
}
