package org.twins.face.domain.widget.wt011;

import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.domain.face.FaceConfigPointed;
import org.twins.core.domain.face.FaceConfigRoot;
import org.twins.face.dao.widget.wt011.FaceWT011Entity;

import java.util.List;

/**
 * A WT011 form widget resolved for the current request context — the source object of
 * {@code FaceConfigWT011Mapper}, assembled per request by {@code FaceWT011Service.getConfig}: the pointed config
 * row with its column tree — everything the mapping reads, valid for the twin. The config row itself
 * ({@code config}) is a cacheable entity and carries no request-dependent data; the columns, and every level
 * below them, are resolved by the same assembly.
 */
@Data
@Accessors(chain = true)
public class FaceWT011Config implements FaceConfigRoot<FaceWT011Entity>, FaceConfigPointed<FaceWT011Entity> {
    private TwinEntity targetTwin;
    private FaceWT011Entity configEntity;
    /**
     * The columns valid for the twin, sorted by order — each resolved with its sections. Empty when the widget
     * has none.
     */
    private List<FaceWT011ColumnConfig> columns;
}
