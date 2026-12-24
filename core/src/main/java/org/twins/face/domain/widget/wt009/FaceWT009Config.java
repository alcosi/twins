package org.twins.face.domain.widget.wt009;

import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.domain.face.FaceConfigPointed;
import org.twins.core.domain.face.FaceConfigRoot;
import org.twins.face.dao.widget.wt009.FaceWT009ActionEntity;
import org.twins.face.dao.widget.wt009.FaceWT009Entity;

import java.util.List;

/**
 * A WT009 actions widget resolved for the current request context — the source object of
 * {@code FaceConfigWT009Mapper}, assembled per request by {@code FaceWT009Service.getConfig}: the pointed config
 * row with its action rows — everything the mapping reads, valid for the twin. The config row itself
 * ({@code config}) is a cacheable entity and carries no request-dependent data; the actions are resolved by the
 * same assembly.
 */
@Data
@Accessors(chain = true)
public class FaceWT009Config implements FaceConfigRoot<FaceWT009Entity>, FaceConfigPointed<FaceWT009Entity> {
    private TwinEntity targetTwin;
    private FaceWT009Entity configEntity;
    /**
     * The actions of the widget — the active rows of the config. An action row carries no request data of its
     * own, so the rows stay plain entities here (a config class of its own appears only when a row gets such
     * data). Empty when the widget has none.
     */
    private List<FaceWT009ActionEntity> actions;
}
