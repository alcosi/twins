package org.twins.core.dao.face;

/**
 * Variant entity rendered as an ordered collection: the config keeps ALL suitable variants
 * (menu items, tabs, columns, buttons, ...), not a single resolved one. The {@code order} column
 * defines their rendering order; see {@link org.twins.core.service.face.FaceMultiVariantsService}
 * for the sorting built on top of it.
 */
public interface FaceMultiVariantEntity extends FaceVariantEntity {
    Integer getOrder();
}
