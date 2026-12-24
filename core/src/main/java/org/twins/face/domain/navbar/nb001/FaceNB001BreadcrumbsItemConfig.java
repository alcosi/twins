package org.twins.face.domain.navbar.nb001;

import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.domain.face.FaceConfigPointed;
import org.twins.face.dao.navbar.nb001.FaceNB001BreadcrumbsItemEntity;

import java.util.UUID;

/**
 * An NB001 breadcrumbs item resolved for the current request context — the source object of
 * {@code FaceConfigNB001BreadcrumbsItemMapper}, assembled per request by
 * {@code FaceNB001BreadcrumbsItemService.getItemConfigs}. The item row itself ({@link #configEntity}) is a cacheable
 * entity; the target twin is resolved from the request twin by the pointer of the item, and the label is computed
 * — the stringifier featurer result with the static i18n label as the fallback.
 */
@Data
@Accessors(chain = true)
public class FaceNB001BreadcrumbsItemConfig implements FaceConfigPointed<FaceNB001BreadcrumbsItemEntity> {
    private FaceNB001BreadcrumbsItemEntity configEntity;
    private UUID targetTwinId;
    /**
     * The twin the user navigates to on click, resolved by the pointer for the current request twin. Null when
     * the pointer resolved to nothing (an unresolved pointer must not fail the whole navbar response).
     */
    private TwinEntity targetTwin;

    /**
     * The rendered label: the stringifier featurer result derived from the target twin, or — when no stringifier
     * is set, it returned null, or no twin was resolved — the static i18n label.
     */
    private String label;
}
