package org.twins.core.domain.space;

import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dao.i18n.I18nEntity;
import org.twins.core.dao.space.SpaceRoleInvolveLinkedEntity;

@Data
@Accessors(chain = true)
public class SpaceRoleInvolveLinkedSave {
    public SpaceRoleInvolveLinkedEntity spaceRoleInvolveLinked;
    public I18nEntity nameI18n;
    public I18nEntity descriptionI18n;
}
