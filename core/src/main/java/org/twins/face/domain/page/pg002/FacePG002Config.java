package org.twins.face.domain.page.pg002;

import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.domain.face.FaceConfigRoot;
import org.twins.face.dao.page.pg002.FacePG002Entity;
import org.twins.face.dao.page.pg002.FacePG002WidgetEntity;

import java.util.List;

/**
 * A PG002 page variant resolved for the current request context — the source object of
 * {@code FaceConfigPG002Mapper}, assembled per request by {@code FacePG002Service.getConfig}: the page row with
 * its page-level widgets and its tab tree — everything the mapping reads. The page row itself ({@link #configEntity})
 * is a cacheable entity and carries no request-dependent data; the widgets and the tabs are resolved by the
 * same assembly.
 */
@Data
@Accessors(chain = true)
public class FacePG002Config implements FaceConfigRoot<FacePG002Entity> {
    private FacePG002Entity configEntity;

    /**
     * The page-level widgets valid for the twin — rendered above the tabs. A widget row carries no request
     * data of its own, so the rows stay plain entities here (a config class of its own appears only when a row
     * gets such data). Empty when the page has none.
     */
    private List<FacePG002WidgetEntity> widgets;

    /**
     * The tabs of the page valid for the twin, sorted by order — each resolved with its widgets, its nested
     * tabs and its counter badge. Empty when the page has none.
     */
    private List<FacePG002TabConfig> tabs;
}
