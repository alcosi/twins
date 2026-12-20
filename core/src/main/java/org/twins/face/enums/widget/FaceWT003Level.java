package org.twins.face.enums.widget;

/**
 * Severity level of the WT003 widget. Lives in a dedicated enums package (not nested in the
 * entity, not in a dao package) so that the DTO layer can reference it without depending on an
 * Entity class (dto_code_convention §1: "DTOs must not depend on Entity classes").
 */
public enum FaceWT003Level {
    INFO,
    WARN,
    ERROR,
    SUCCESS,
    DEFAULT
}
