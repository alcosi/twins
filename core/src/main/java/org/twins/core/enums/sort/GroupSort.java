package org.twins.core.enums.sort;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Group result sorting key. The direction is passed separately (SortDirection). " +
        "VALUE ordering is fully deterministic (group key combinations are unique); " +
        "COUNT ordering uses group values ASC as tie-breaker.")
public enum GroupSort {
    VALUE,
    COUNT
}
