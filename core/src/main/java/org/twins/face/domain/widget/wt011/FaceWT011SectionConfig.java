package org.twins.face.domain.widget.wt011;

import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.domain.face.FaceConfigVariant;
import org.twins.face.dao.widget.wt011.FaceWT011SectionEntity;

import java.util.List;

/**
 * A WT011 section resolved for the current request context — the source object of
 * {@code FaceConfigWT011SectionMapper}, assembled per request by {@code FaceWT011Service.getConfig}. The section
 * row itself ({@link #configEntity}) is a cacheable entity; its rows are resolved by the same assembly.
 */
@Data
@Accessors(chain = true)
public class FaceWT011SectionConfig implements FaceConfigVariant<FaceWT011SectionEntity> {
    private FaceWT011SectionEntity configEntity;

    /**
     * The rows valid for the twin, sorted by order — each resolved with its fields. Empty when the section has
     * none.
     */
    private List<FaceWT011RowConfig> rows;
}
