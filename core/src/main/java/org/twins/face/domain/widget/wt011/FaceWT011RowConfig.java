package org.twins.face.domain.widget.wt011;

import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.domain.face.FaceConfigVariant;
import org.twins.face.dao.widget.wt011.FaceWT011FieldEntity;
import org.twins.face.dao.widget.wt011.FaceWT011RowEntity;

import java.util.List;

/**
 * A WT011 row resolved for the current request context — the source object of {@code FaceConfigWT011RowMapper},
 * assembled per request by {@code FaceWT011Service.getConfig}. The row row itself ({@link #configEntity}) is a
 * cacheable entity; its fields are resolved by the same assembly.
 */
@Data
@Accessors(chain = true)
public class FaceWT011RowConfig implements FaceConfigVariant<FaceWT011RowEntity> {
    private FaceWT011RowEntity configEntity;

    /**
     * The fields valid for the twin, sorted by order. A field row carries no request data of its own, so the rows
     * stay plain entities here (a config class of its own appears only when a row gets such data). Empty when the
     * row has none.
     */
    private List<FaceWT011FieldEntity> fields;
}
