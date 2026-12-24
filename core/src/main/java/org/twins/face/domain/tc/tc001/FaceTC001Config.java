package org.twins.face.domain.tc.tc001;

import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.domain.face.FaceConfigRoot;
import org.twins.face.dao.tc.tc001.FaceTC001Entity;

import java.util.List;

/**
 * A TC001 twin-create widget variant resolved for the current request context — the source object of
 * {@code FaceConfigTC001Mapper}, assembled per request by {@code FaceTC001Service.getConfig}: the config row with
 * its option rows — everything the mapping reads. The config row itself ({@link #configEntity}) is a cacheable entity
 * and carries no request-dependent data; the options are resolved by the same assembly.
 */
@Data
@Accessors(chain = true)
public class FaceTC001Config implements FaceConfigRoot<FaceTC001Entity> {
    private FaceTC001Entity configEntity;

    /**
     * The options valid for the twin — each with its head twin resolved by the pointer. Empty when the widget has
     * none.
     */
    private List<FaceTC001OptionConfig> options;
}
