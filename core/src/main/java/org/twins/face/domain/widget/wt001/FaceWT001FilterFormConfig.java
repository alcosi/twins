package org.twins.face.domain.widget.wt001;

import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.domain.face.FaceConfigVariant;
import org.twins.face.dao.widget.wt001.FaceWT001FilterFormEntity;

import java.util.List;

/**
 * A WT001 filter form resolved for the current request context — the source object of
 * {@code FaceConfigWT001FilterFormMapper}, assembled per request by
 * {@code FaceWT001FilterFormService.getFilterFormConfigs}. The form row itself ({@link #configEntity}) is a
 * cacheable entity and carries no request-dependent data; the fields kit of the form is loaded by the
 * same assembly.
 */
@Data
@Accessors(chain = true)
public class FaceWT001FilterFormConfig implements FaceConfigVariant<FaceWT001FilterFormEntity> {
    private FaceWT001FilterFormEntity configEntity;

    /**
     * The field rows of the form valid for the twin, sorted by order — each with the chain filter form
     * resolved for the twin.
     */
    private List<FaceWT001FilterFormFieldConfig> fields;
}
