package org.twins.core.mappers.rest.twin;

import org.springframework.stereotype.Component;
import org.twins.core.domain.search.TwinGroupField;
import org.twins.core.mappers.rest.RestSimpleDTOConverter;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Twin group fields by twin class field id (not by an enum) — the request DTOs carry raw id sets,
 * converted here into {@link TwinGroupField} keys consumed by the TwinSearchService group pipeline.
 * A LinkedHashSet keeps the request order, so the group columns are read back deterministically.
 * The key's field metadata stays null here; it is batch-filled downstream (resolveGroupProviders).
 */
@Component
public class TwinGroupFieldDTOReverseMapper extends RestSimpleDTOConverter<Set<UUID>, Set<TwinGroupField>> {
    @Override
    public Set<TwinGroupField> convert(Set<UUID> src, MapperContext mapperContext) throws Exception {
        if (src == null)
            return null;
        Set<TwinGroupField> dst = new LinkedHashSet<>(src.size());
        for (UUID twinClassFieldId : src)
            dst.add(TwinGroupField.of(twinClassFieldId));
        return dst;
    }
}
