package org.twins.core.featurer.fieldtyper;

import org.cambium.common.exception.ServiceException;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;
import org.twins.core.domain.TwinChangesCollector;
import org.twins.core.domain.search.TwinFieldValueSearch;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.featurer.fieldtyper.descriptor.FieldDescriptor;
import org.twins.core.featurer.fieldtyper.storage.TwinFieldStorage;
import org.twins.core.featurer.fieldtyper.value.FieldValue;

import java.util.Properties;

/**
 * Immutable fields never reach the protected serializeValue: values are blocked at parse time
 * (canSerialize = false), echoes are skipped by the unchanged guard in FieldTyper.serializeValue,
 * and real changes are rejected by validation (updateRestricted -> isFieldImmutable, which treats
 * read-only fields as immutable; FieldTyper.isReadOnly defaults to !canSerialize).
 */
public abstract class FieldTyperImmutable<D extends FieldDescriptor, T extends FieldValue, S extends TwinFieldStorage, A extends TwinFieldValueSearch> extends FieldTyper<D, T, S, A> {

    @Override
    protected void serializeValue(Properties properties, TwinEntity twin, T value, TwinChangesCollector twinChangesCollector) throws ServiceException {
        throw new ServiceException(ErrorCodeTwins.TWIN_FIELD_IMMUTABLE, "direct change of {} is not allowed", value.getTwinClassField().logNormal());
    }

    @Override
    public boolean canSerialize(TwinClassFieldEntity twinClassFieldEntity) throws ServiceException {
        return false;
    }
}
