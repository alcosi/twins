package org.twins.core.domain.search;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;

import java.util.UUID;

/**
 * Group field reference for twin group counts: the twinClassFieldId plus the optionally preloaded
 * field metadata (batch-filled before group provider resolution — see
 * {@code TwinSearchService#resolveGroupProviders}). The metadata lets the result mapping
 * (TwinSearchService#mapGroupedField) wrap entity-referencing group values (data list option /
 * user / linked twin ids) into EntityRef right at fill time, without re-reading the field.
 * Equality is by field id only, so a set entry stays stable when the metadata gets attached
 * to an already inserted key.
 */
@Data
@Accessors(chain = true)
public class TwinGroupField {
    UUID twinClassFieldId;
    @EqualsAndHashCode.Exclude
    TwinClassFieldEntity twinClassField;

    public static TwinGroupField of(UUID twinClassFieldId) {
        return new TwinGroupField().setTwinClassFieldId(twinClassFieldId);
    }
}
