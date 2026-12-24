package org.twins.face.domain.widget.wt003;

import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.domain.face.FaceConfigPointed;
import org.twins.core.domain.face.FaceConfigRoot;
import org.twins.face.dao.widget.wt003.FaceWT003Entity;

import java.util.Map;

/**
 * A WT003 alert widget resolved for the current request context — the source object of
 * {@code FaceConfigWT003Mapper}, assembled per request by {@code FaceWT003Service.getConfig}: the pointed config
 * row with the substitution contexts of the title and the message, resolved from the twin the pointer of the
 * widget points at (a distinct pointer is resolved once per request). The config row itself ({@code config}) is a
 * cacheable entity and carries no request-dependent data. The mapper registers the i18n ids of the title and the
 * message with these contexts in {@code I18nCacheHolder} — the localized strings are then resolved for the whole
 * response in one batch.
 */
@Data
@Accessors(chain = true)
public class FaceWT003Config implements FaceConfigRoot<FaceWT003Entity>, FaceConfigPointed<FaceWT003Entity> {
    private TwinEntity targetTwin;
    private FaceWT003Entity configEntity;
    /**
     * The {@code field.value} substitution context of the title, or null when the widget substitutes nothing.
     */
    private Map<String, String> titleContext;

    /**
     * The {@code field.value} substitution context of the message, or null when the widget substitutes nothing.
     */
    private Map<String, String> messageContext;
}
