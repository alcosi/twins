package org.twins.face.domain.widget.wt007;

import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.domain.face.FaceConfigPointed;
import org.twins.core.domain.face.FaceConfigRoot;
import org.twins.face.dao.widget.wt007.FaceWT007ButtonEntity;
import org.twins.face.dao.widget.wt007.FaceWT007Entity;

import java.util.List;

/**
 * A WT007 transition buttons widget resolved for the current request context — the source object of
 * {@code FaceConfigWT007Mapper}, assembled per request by {@code FaceWT007Service.getConfig}: the pointed config
 * row with its button rows — everything the mapping reads, valid for the twin. The config row itself
 * ({@code config}) is a cacheable entity and carries no request-dependent data; the buttons are resolved by the
 * same assembly.
 */
@Data
@Accessors(chain = true)
public class FaceWT007Config implements FaceConfigRoot<FaceWT007Entity>, FaceConfigPointed<FaceWT007Entity> {
    private TwinEntity targetTwin;
    private FaceWT007Entity configEntity;
    /**
     * The buttons of the widget — the active rows of the config. A button row carries no request data of its own,
     * so the rows stay plain entities here (a config class of its own appears only when a row gets such data).
     * Empty when the widget has none.
     */
    private List<FaceWT007ButtonEntity> buttons;
}
