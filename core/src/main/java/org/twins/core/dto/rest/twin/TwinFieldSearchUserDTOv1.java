package org.twins.core.dto.rest.twin;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;

import java.util.Set;
import java.util.UUID;

@Data
@Accessors(fluent = true)
@Schema(name = TwinFieldSearchUserDTOv1.KEY)
public class TwinFieldSearchUserDTOv1 implements TwinFieldSearchDTOv1 {
    public static final String KEY = "TwinFieldSearchUserV1";
    @Override
    public String type() {
        return KEY;
    }

    @Schema(description = "User id list. "
            + "The NULLIFY_MARKER uuid (ffffffff-ffff-ffff-ffff-ffffffffffff) means \"the field has no value at all\" (the \"not set\" group); "
            + "it must be passed alone — combining it with other user ids is rejected")
    public Set<UUID> idList;

    @Schema(description = "User id exclude list. "
            + "The NULLIFY_MARKER uuid means \"the field has at least one user\"; it must be passed alone, "
            + "and not together with the marker in idList — both markers at once are rejected")
    public Set<UUID> idExcludeList;
}
