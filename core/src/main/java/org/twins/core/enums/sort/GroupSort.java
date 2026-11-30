package org.twins.core.enums.sort;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Group result sorting. Groups are always unique by their value combination, " +
        "so VALUE_* ordering is fully deterministic; COUNT_* ordering uses group values ASC as tie-breaker.")
public enum GroupSort {
    VALUE_ASC,
    VALUE_DESC,
    COUNT_ASC,
    COUNT_DESC
}
