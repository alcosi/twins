package org.twins.face.domain.widget.wt011;

import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.domain.face.FaceConfigVariant;
import org.twins.face.dao.widget.wt011.FaceWT011ColumnEntity;

import java.util.List;

/**
 * A WT011 column resolved for the current request context — the source object of
 * {@code FaceConfigWT011ColumnMapper}, assembled per request by {@code FaceWT011Service.getConfig}. The column
 * row itself ({@link #configEntity}) is a cacheable entity; its sections are resolved by the same assembly.
 */
@Data
@Accessors(chain = true)
public class FaceWT011ColumnConfig implements FaceConfigVariant<FaceWT011ColumnEntity> {
    private FaceWT011ColumnEntity configEntity;

    /**
     * The sections valid for the twin, sorted by order — each resolved with its rows. Empty when the column has
     * none.
     */
    private List<FaceWT011SectionConfig> sections;
}
