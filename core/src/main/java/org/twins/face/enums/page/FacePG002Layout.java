package org.twins.face.enums.page;

/**
 * Layout of the PG002 page. Lives in a dedicated enums package (not nested in the entity, not
 * in a dao package) so that the DTO layer can reference it without depending on an Entity
 * class (dto_code_convention §1: "DTOs must not depend on Entity classes").
 */
public enum FacePG002Layout {
    TOP, BOTTOM, LEFT, RIGHT
}
