package org.twins.core.domain.space;

import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dao.i18n.I18nEntity;
import org.twins.core.dao.space.SpaceRoleInvolveHeadEntity;

@Data
@Accessors(chain = true)
public class SpaceRoleInvolveHeadSave {
    public SpaceRoleInvolveHeadEntity spaceRoleInvolveHead;
    public I18nEntity nameI18n;
    public I18nEntity descriptionI18n;
}
