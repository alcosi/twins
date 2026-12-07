package org.twins.core.domain.twinstatus;

import lombok.Data;
import lombok.experimental.Accessors;
import org.cambium.common.file.FileData;
import org.twins.core.dao.i18n.I18nEntity;
import org.twins.core.dao.twin.TwinStatusEntity;

/**
 * Base composition object for twin_status save operations — mirrors the TwinClassSave/TwinLinkSave pattern:
 * wraps the {@link TwinStatusEntity} plus inputs that must not live on the entity itself
 * (i18n translations and icon files of the request). Shared by the create and update paths.
 */
@Data
@Accessors(chain = true)
public class TwinStatusSave {
    private TwinStatusEntity twinStatus;
    private I18nEntity nameI18n;
    private I18nEntity descriptionI18n;
    private FileData iconLight;
    private FileData iconDark;
}
