package org.twins.core.dto.rest.twin;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;

import java.util.Set;
import java.util.UUID;

@Data
@Accessors(fluent = true)
@Schema(name = TwinFieldSearchListDTOv1.KEY)
public class TwinFieldSearchListDTOv1 implements TwinFieldSearchDTOv1 {
    public static final String KEY = "TwinFieldSearchListV1";
    @Override
    public String type() {
        return KEY;
    }

    @Schema(description = "Include options with given ids. OR join. "
            + "The NULLIFY_MARKER uuid (ffffffff-ffff-ffff-ffff-ffffffffffff) means \"the field has no value at all\" (the \"not set\" group); "
            + "it must be passed alone, and not together with option ids in another include list — such combinations are rejected")
    public Set<UUID> optionsAnyOfList;

    @Schema(description = "Include options with given ids. AND join. "
            + "The NULLIFY_MARKER uuid means \"the field has no value at all\" here as well, "
            + "with the same restrictions as in optionsAnyOfList")
    public Set<UUID> optionsAllOfList;

    @Schema(description = "Exclude options with given ids. OR join. "
            + "The NULLIFY_MARKER uuid means \"the field has at least one value\"; it must be passed alone, "
            + "and not together with the marker in an include list")
    public Set<UUID> optionsNoAnyOfList;

    @Schema(description = "Exclude options with given ids. AND join. "
            + "The NULLIFY_MARKER uuid means \"the field has at least one value\" here as well, "
            + "with the same restrictions as in optionsNoAnyOfList")
    public Set<UUID> optionsNoAllOfList;
}
