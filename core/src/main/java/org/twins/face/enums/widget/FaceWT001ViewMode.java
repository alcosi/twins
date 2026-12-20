package org.twins.face.enums.widget;

/**
 * View the frontend renders the WT001 widget in by default. Lives in a dedicated enums package
 * (not nested in the entity, not in a dao package) so that the DTO layer can reference it
 * without depending on an Entity class (dto_code_convention §1: "DTOs must not depend on
 * Entity classes").
 */
public enum FaceWT001ViewMode {
    TABLE, CARD, PIE_CHART
}
