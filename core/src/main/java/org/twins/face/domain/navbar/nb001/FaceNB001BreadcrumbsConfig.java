package org.twins.face.domain.navbar.nb001;

import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.domain.face.FaceConfigVariant;
import org.twins.face.dao.navbar.nb001.FaceNB001BreadcrumbsEntity;

import java.util.List;

/**
 * An NB001 breadcrumbs variant resolved for the current request context — assembled per request by
 * {@code FaceNB001BreadcrumbsService.getBreadcrumbsConfig}: the breadcrumbs row with its item configs valid for
 * the twin. The breadcrumbs row itself ({@link #configEntity}) is a cacheable entity; the items are resolved by the
 * same assembly.
 */
@Data
@Accessors(chain = true)
public class FaceNB001BreadcrumbsConfig implements FaceConfigVariant<FaceNB001BreadcrumbsEntity> {
    private FaceNB001BreadcrumbsEntity configEntity;

    /**
     * The breadcrumb items valid for the twin, sorted by order — each with its target twin resolved by the
     * pointer and its label computed. Empty when the breadcrumbs variant has none.
     */
    private List<FaceNB001BreadcrumbsItemConfig> items;
}
