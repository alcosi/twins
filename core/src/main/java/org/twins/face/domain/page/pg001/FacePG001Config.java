package org.twins.face.domain.page.pg001;

import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.domain.face.FaceConfigRoot;
import org.twins.face.dao.page.pg001.FacePG001Entity;
import org.twins.face.dao.page.pg001.FacePG001WidgetEntity;

import java.util.List;

/**
 * A PG001 page variant resolved for the current request context — the source object of
 * {@code FaceConfigPG001Mapper}, assembled per request by {@code FacePG001Service.getConfig}: the page row with
 * its widget rows — everything the mapping reads. The page row itself ({@link #configEntity}) is a cacheable entity and
 * carries no request-dependent data; the widgets are resolved by the same assembly.
 */
@Data
@Accessors(chain = true)
public class FacePG001Config implements FaceConfigRoot<FacePG001Entity> {
    private FacePG001Entity configEntity;

    /**
     * The widgets of the page valid for the twin. A widget row carries no request data of its own, so the rows
     * stay plain entities here (a config class of its own appears only when a row gets such data). Empty when the
     * page has none.
     */
    private List<FacePG001WidgetEntity> widgets;
}
