package org.twins.core.dto.rest.twin;

import io.swagger.v3.oas.annotations.media.Schema;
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
            + "The NULLIFY_MARKER uuid (ffffffff-ffff-ffff-ffff-ffffffffffff) alone means \"no link of this field's link at all\"")
    public Set<UUID> idList;

    @Schema(description = "Id exclude list. For link-typed fields (fieldTyper 1310): twins the searched twin must NOT be linked to via the field's link. "
            + "The NULLIFY_MARKER uuid (ffffffff-ffff-ffff-ffff-ffffffffffff) alone means \"has at least one link of this field's link\"")
    public Set<UUID> idExcludeList;
}
