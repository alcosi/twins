package org.twins.face.domain.widget.wt005;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.domain.face.FaceConfigRootPointed;
import org.twins.face.dao.widget.wt005.FaceWT005AccordionItemEntity;
import org.twins.face.dao.widget.wt005.FaceWT005Entity;

import java.util.List;

/**
 * A WT005 i18n accordion widget resolved for the current request context — the source object of
 * {@code FaceConfigWT005Mapper}, assembled per request by {@code FaceWT005Service.getConfig}: the pointed config
 * row with its accordion item rows — everything the mapping reads, valid for the twin. The config row itself
 * ({@code config}) is a cacheable entity and carries no request-dependent data; the items are resolved by the
 * same assembly.
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Accessors(chain = true)
public class FaceWT005Config extends FaceConfigRootPointed<FaceWT005Entity> {
    /**
     * The accordion items of the widget — the active rows of the config. An item row carries no request data of
     * its own, so the rows stay plain entities here (a config class of its own appears only when a row gets such
     * data). Empty when the widget has none.
     */
    private List<FaceWT005AccordionItemEntity> accordionItems;
}
