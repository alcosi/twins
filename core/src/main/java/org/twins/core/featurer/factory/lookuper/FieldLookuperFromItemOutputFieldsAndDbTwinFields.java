package org.twins.core.featurer.factory.lookuper;

import org.cambium.common.exception.ServiceException;
import org.springframework.stereotype.Component;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;
import org.twins.core.domain.factory.FactoryItem;
import org.twins.core.domain.factory.FactoryItemsBatch;
import org.twins.core.domain.twinoperation.TwinUpdate;
import org.twins.core.featurer.fieldtyper.value.FieldValue;
import org.twins.core.service.twin.TwinService;

/**
 * Item output fields first, then the persisted twin's db fields — the twin-update-safe variant of
 * {@link FieldLookuperFromItemOutputFields}. The db fallback resolves through
 * {@link FactoryItem#getTwin()} ({@link TwinUpdate#getDbTwinEntity()} on update), never through the
 * update entity itself: on the REST-update path the update entity is a stub (id + classId only),
 * and wrapping it lazily loads field kits into the stub, re-pointing the shared field rows' owner
 * back-reference — the stub then leaks into recompute/history flows (doc backlog/152 §4).
 */
@Component
public class FieldLookuperFromItemOutputFieldsAndDbTwinFields extends FieldLookuperNearest {

    @Override
    protected void beforeLookup(FactoryItemsBatch batch, TwinClassFieldEntity twinClassField) throws ServiceException {
        twinService.loadTwinFields(batch.getTwins(), twinClassField); // FactoryItem.getTwin() — dbTwinEntity on TwinUpdate
    }

    @Override
    public FieldValue lookupFieldValueOrNull(FactoryItem factoryItem, TwinClassFieldEntity lookupTwinClassField) throws ServiceException {
        FieldValue operationValue = factoryItem.getOutput().getField(lookupTwinClassField);
        if (TwinService.isFilled(operationValue))
            return operationValue;
        TwinEntity twin = factoryItem.getTwin(); // TwinUpdate -> dbTwinEntity; TwinCreate -> twinEntity; never the REST stub
        if (twin == null)
            return null;
        return twinService.getTwinFieldValue(twin, lookupTwinClassField);
    }
}
