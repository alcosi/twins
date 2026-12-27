package org.twins.face.domain.widget.wt001;

import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.domain.face.FaceConfigVariant;
import org.twins.core.featurer.fieldtyper.value.FieldValue;
import org.twins.face.dao.widget.wt001.FaceWT001CreateFormFieldEntity;
import org.twins.face.dao.widget.wt001.FaceWT001CreateFormFieldMode;

import java.util.Map;

/**
 * A field row of a WT001 create form resolved for the current request context (inside a
 * {@link FaceWT001CreateFormConfig}) — the source object of the field mapping of
 * {@code FaceConfigWT001CreateFormMapper}.
 */
@Data
@Accessors(chain = true)
public class FaceWT001CreateFormFieldConfig implements FaceConfigVariant<FaceWT001CreateFormFieldEntity> {
    private FaceWT001CreateFormFieldEntity configEntity;

    /**
     * The params of the field's dropdown search — the values collected from the field's configured search
     * context ({@code face_wt001_create_form_field.search_context_id}) for the current request twin; empty
     * when the field configures no context. The FE re-sends the map as the params of the search call.
     */
    private Map<String, String> searchParams;

    /**
     * Mode sent to the client: the configured one, or {@link FaceWT001CreateFormFieldMode#TRANSIENT TRANSIENT}
     * when the current user cannot edit the twin class field (the create-flow check on the draft twin of the
     * form).
     */
    private FaceWT001CreateFormFieldMode mode;

    /**
     * Preset of the field — its initializer evaluated on the draft twin of the form; null when the field has
     * none.
     */
    private FieldValue presetValue;

    /**
     * The chain create form bound to the field (the "+ create" affordance), resolved for the twin together
     * with its own fields. Null when the field has no chain form bound or the bound form's variant rule is
     * not valid for the twin.
     */
    private FaceWT001CreateFormConfig chainCreateForm;

    /**
     * The chain filter form bound to the field ({@code chain_face_wt001_filter_form_id} — the panel narrowing
     * the dropdown options of the field), resolved for the twin together with its own fields. Null when the
     * field has no filter form bound or the bound form's variant rule is not valid for the twin.
     */
    private FaceWT001FilterFormConfig chainFilterForm;
}
