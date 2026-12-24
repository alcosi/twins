package org.twins.face.domain.page.pg002;

import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.domain.face.FaceConfigVariant;
import org.twins.face.dao.page.pg002.FacePG002TabEntity;
import org.twins.face.dao.page.pg002.FacePG002TabWidgetEntity;

import java.util.List;

/**
 * A PG002 tab resolved for the current request context — the source object of
 * {@code FaceConfigPG002TabMapper}, assembled per request by {@code FacePG002TabService.getTabConfigs}. The
 * tab row itself ({@link #configEntity}) is a cacheable entity and carries no request-dependent data; its widgets,
 * the nested tabs and the counter badge are resolved by the same assembly.
 */
@Data
@Accessors(chain = true)
public class FacePG002TabConfig implements FaceConfigVariant<FacePG002TabEntity> {
    private FacePG002TabEntity configEntity;

    /**
     * The widgets of the tab valid for the twin — rendered inside the tab. A widget row carries no request data
     * of its own, so the rows stay plain entities here (a config class of its own appears only when a row gets
     * such data). Empty when the tab has none.
     */
    private List<FacePG002TabWidgetEntity> widgets;

    /**
     * The nested tabs valid for the twin, sorted by order — each resolved the same way, with its own widgets,
     * children and counter. Empty when the tab has none.
     */
    private List<FacePG002TabConfig> children;

    /**
     * The counter badge of the tab: the twins count of its own saved search, or — when the tab aggregates
     * them and has no own search — the sum of the counters of its direct children. Null when the tab
     * produced no counter.
     */
    private Long counter;
}
