package org.twins.face.domain.tc.tc001;

import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.domain.face.FaceConfigVariant;
import org.twins.face.dao.tc.tc001.FaceTC001OptionEntity;

/**
 * A TC001 option resolved for the current request context — the source object of
 * {@code FaceConfigTC001OptionMapper}, assembled per request by {@code FaceTC001Service.getConfig}. The option row
 * itself ({@link #configEntity}) is a cacheable entity; the head twin is resolved from the request twin by the pointer
 * of the option (a distinct pointer is resolved once per request). Null when the option has no head twin pointer.
 */
@Data
@Accessors(chain = true)
public class FaceTC001OptionConfig implements FaceConfigVariant<FaceTC001OptionEntity> {
    private FaceTC001OptionEntity configEntity;

    /**
     * The head twin the option points at, resolved by the pointer for the current request twin. Null when the
     * option has no head twin pointer.
     */
    private TwinEntity headTwin;
}
