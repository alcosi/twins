package org.twins.core.dto.rest.twin;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.experimental.Accessors;

import java.util.Set;
import java.util.UUID;

@Data
@Accessors(fluent = true)
@Schema(name = TwinFieldSearchIdDTOv1.KEY)
public class TwinFieldSearchIdDTOv1 implements TwinFieldSearchDTOv1 {
    public static final String KEY = "TwinFieldSearchIdV1";
    @Override
    public String type() {
        return KEY;
    }

    @Schema(description = "Id list. For link-typed fields (fieldTyper 1310): dst twin ids the searched twin is linked to via the field's link. "
            + "The NULLIFY_MARKER uuid (ffffffff-ffff-ffff-ffff-ffffffffffff) means \"no link of this field's link at all\"; "
            + "it must be passed alone — combining it with other twin ids is rejected")
    @Size(max = 100)
    public Set<UUID> idList;

    @Schema(description = "Id exclude list. For link-typed fields (fieldTyper 1310): twins the searched twin must NOT be linked to via the field's link. "
            + "The NULLIFY_MARKER uuid (ffffffff-ffff-ffff-ffff-ffffffffffff) means \"has at least one link of this field's link\"; "
            + "it must be passed alone, and not together with the marker in idList — both markers at once are rejected")
    @Size(max = 100)
    public Set<UUID> idExcludeList;
}
