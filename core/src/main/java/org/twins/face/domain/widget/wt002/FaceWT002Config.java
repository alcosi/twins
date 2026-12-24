package org.twins.face.domain.widget.wt002;

import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.domain.face.FaceConfigPointed;
import org.twins.core.domain.face.FaceConfigRoot;
import org.twins.face.dao.widget.wt002.FaceWT002ButtonEntity;
import org.twins.face.dao.widget.wt002.FaceWT002Entity;

import java.util.List;

/**
 * A WT002 twin-create widget resolved for the current request context — the source object of
 * {@code FaceConfigWT002Mapper}, assembled per request by {@code FaceWT002Service.getConfig}: the pointed config
 * row with its button rows — everything the mapping reads, valid for the twin. The config row itself
 * ({@code config}) is a cacheable entity and carries no request-dependent data; the buttons are resolved by the
 * same assembly.
 */
@Data
@Accessors(chain = true)
public class FaceWT002Config implements FaceConfigRoot<FaceWT002Entity>, FaceConfigPointed<FaceWT002Entity> {
    private TwinEntity targetTwin;
    private FaceWT002Entity configEntity;
    /**
     * The buttons valid for the twin. A button row carries no request data of its own, so the rows stay plain
     * entities here (a config class of its own appears only when a row gets such data). Empty when the widget has
     * none.
     */
    private List<FaceWT002ButtonEntity> buttons;
}
