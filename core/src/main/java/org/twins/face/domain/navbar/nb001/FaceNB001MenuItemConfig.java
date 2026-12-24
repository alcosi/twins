package org.twins.face.domain.navbar.nb001;

import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.domain.face.FaceConfigVariant;
import org.twins.face.dao.navbar.nb001.FaceNB001MenuItemEntity;

import java.util.List;

/**
 * An NB001 menu item resolved for the current request context — the source object of
 * {@code FaceConfigNB001MenuItemMapper}, assembled per request by {@code FaceNB001MenuItemService.getMenuItemConfigs}.
 * The item row itself ({@link #configEntity}) is a cacheable entity and carries no request-dependent data; its children
 * and its counter badge are resolved by the same assembly.
 */
@Data
@Accessors(chain = true)
public class FaceNB001MenuItemConfig implements FaceConfigVariant<FaceNB001MenuItemEntity> {
    private FaceNB001MenuItemEntity configEntity;

    /**
     * The nested menu items valid for the twin, sorted by order — each resolved the same way, with its own
     * children and counter. Empty when the item has none.
     */
    private List<FaceNB001MenuItemConfig> children;

    /**
     * The counter badge of the item: the twins count of its own saved search, or — when the item aggregates them
     * and has no own search — the sum of the counters of its direct children. Null when the item produced no
     * counter.
     */
    private Long counter;
}
