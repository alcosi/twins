package org.twins.core.featurer.factory.lookuper;

import org.cambium.common.exception.ServiceException;
import org.springframework.stereotype.Component;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;
import org.twins.core.domain.factory.FactoryItem;
import org.twins.core.domain.factory.FactoryItemsBatch;
import org.twins.core.domain.twinoperation.TwinUpdate;
import org.twins.core.featurer.fieldtyper.value.FieldValue;

import java.util.ArrayList;
import java.util.List;

/**
 * Item output fields first, then the persisted twin's db fields — the twin-update-safe variant of
 * {@link FieldLookuperFromItemOutputFields}. The db fallback resolves through
 * {@link TwinUpdate#getDbTwinEntity()} (the entity loaded from the database), never through the
 * update entity itself: on the REST-update path the update entity is a stub (id + classId only),
 * and wrapping it lazily loads field kits into the stub, re-pointing the shared field rows' owner
 * back-reference — the stub then leaks into recompute/history flows (doc backlog/152 §4).
 */
@Component
public class FieldLookuperFromItemOutputFieldsAndDbTwinFields extends FieldLookuperNearest {

    @Override
    protected void beforeLookup(FactoryItemsBatch batch, TwinClassFieldEntity twinClassField) throws ServiceException {
        List<TwinEntity> dbTwins = new ArrayList<>(batch.size());
        for (FactoryItem factoryItem : batch.getFactoryItems())
            if (factoryItem.getOutput() instanceof TwinUpdate twinUpdate && twinUpdate.getDbTwinEntity() != null)
                dbTwins.add(twinUpdate.getDbTwinEntity());
        if (!dbTwins.isEmpty())
            twinService.loadTwinFields(dbTwins, twinClassField); // one bulk load for the whole batch, persisted twins only
    }

    @Override
    public FieldValue lookupFieldValueOrNull(FactoryItem factoryItem, TwinClassFieldEntity lookupTwinClassField) throws ServiceException {
        FieldValue operationValue = factoryItem.getOutput().getField(lookupTwinClassField); // the operation carries the freshest value
        if (operationValue != null)
            return operationValue;
        TwinEntity persistedTwin = factoryItem.getOutput() instanceof TwinUpdate twinUpdate && twinUpdate.getDbTwinEntity() != null
                ? twinUpdate.getDbTwinEntity()
                : factoryItem.getOutput().getTwinEntity(); // non-update outputs (or extras without a db entity) — the output twin is the real entity there
        return twinService.getTwinFieldValue(persistedTwin, lookupTwinClassField);
    }
}
