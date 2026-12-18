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
 * Storage of the user base fields (owner, assignee, creator). The FK columns ride in the twin row
 * itself; the bulk load only fills the lazy UserEntity relations behind them — a single loadUser
 * covers all three fields (and the loader skips twins whose relation is already attached), so
 * reading the fields afterwards stays query-free. The lazy per-twin fallback for reads that did
 * not bulk-load remains in the typer's deserializeValue.
 */
@Component
@RequiredArgsConstructor
public class TwinFieldStorageTwinUser extends TwinFieldStorageTwin {
    @Lazy
    private final TwinService twinService;

    @Override
    public void load(Kit<TwinEntity, UUID> twinsKit) throws ServiceException {
        twinService.loadUser(twinsKit.getCollection());
    }
}
