package org.twins.face.domain.widget.wt001;

import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.domain.face.FaceConfigVariant;
import org.twins.face.dao.widget.wt001.FaceWT001CreateFormEntity;

import java.util.List;

/**
 * A WT001 create form resolved for the current request context — the source object of
 * {@code FaceConfigWT001CreateFormMapper}, assembled per request by
 * {@code FaceWT001CreateFormService.getCreateFormConfigs}. The form row itself ({@link #configEntity}) is a
 * cacheable entity and carries no request-dependent data; the twin class and the fields kit of the form are
 * loaded by the same assembly.
 */
@Data
@Accessors(chain = true)
public class FaceWT001CreateFormConfig implements FaceConfigVariant<FaceWT001CreateFormEntity> {
    private FaceWT001CreateFormEntity configEntity;

    /**
     * Transient twin the form data is evaluated on — the same state a twin has in the create flow right
     * before its edit-permission checks ({@code TwinService.createTwins}: class loaded). The head, when the
     * form configures one, arrives with the head field row's preset.
     */
    private TwinEntity draftTwin;

    /**
     * The field rows of the form valid for the twin, sorted by order — each with its effective mode and its
     * preset. All the rows of the form are evaluated together: the head field row ({@code base_head}) lands
     * the head of {@link #draftTwin} first, and the sibling presets and the editability read it.
     */
    private List<FaceWT001CreateFormFieldConfig> fields;
}
