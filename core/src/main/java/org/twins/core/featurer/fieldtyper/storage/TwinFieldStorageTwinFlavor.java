package org.twins.core.featurer.fieldtyper.storage;

import lombok.RequiredArgsConstructor;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.service.twin.TwinService;

import java.util.UUID;

/**
 * Storage of the flavor base field. The FK column rides in the twin row itself; the bulk load only
 * fills the lazy flavorDataListOption relation behind it (skipping twins whose relation is already
 * attached), so reading the field afterwards stays query-free. The lazy per-twin fallback for
 * reads that did not bulk-load remains in the typer's deserializeValue.
 */
@Component
@RequiredArgsConstructor
public class TwinFieldStorageTwinFlavor extends TwinFieldStorageTwin {
    @Lazy
    private final TwinService twinService;

    @Override
    public void load(Kit<TwinEntity, UUID> twinsKit) throws ServiceException {
        twinService.loadFlavorDataListOption(twinsKit.getCollection());
    }
}
