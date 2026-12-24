package org.twins.face.domain.navbar.nb001;

import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.domain.face.FaceConfigRoot;
import org.twins.face.dao.navbar.nb001.FaceNB001Entity;

import java.util.List;

/**
 * An NB001 navbar variant resolved for the current request context — the source object of
 * {@code FaceConfigNB001Mapper}, assembled per request by {@code FaceNB001Service.getConfig}: the navbar row with
 * its menu tree and — when the request carries a current twin — the breadcrumbs variant valid for that twin.
 * The navbar row itself ({@link #configEntity}) is a cacheable entity and carries no request-dependent data; the menu
 * items and the breadcrumbs are resolved by the same assembly.
 */
@Data
@Accessors(chain = true)
public class FaceNB001Config implements FaceConfigRoot<FaceNB001Entity> {
    private FaceNB001Entity configEntity;

    /**
     * The root menu items valid for the twin, sorted by order — each resolved with its children and its counter
     * badge. Empty when the navbar has none.
     */
    private List<FaceNB001MenuItemConfig> menuItems;

    /**
     * The breadcrumbs variant valid for the current twin, with its item configs. Null when the request carries no
     * current twin or no breadcrumbs variant suits it — no breadcrumbs block is served then.
     */
    private FaceNB001BreadcrumbsConfig breadcrumbs;
}
