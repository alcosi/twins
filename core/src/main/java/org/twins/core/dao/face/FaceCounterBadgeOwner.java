package org.twins.core.dao.face;

import org.cambium.common.kit.Kit;

import java.util.UUID;

/**
 * Multi-variant config row carrying a counter badge in its rendered header (navbar menu items,
 * page tabs, ...). The badge is either counted from the saved twin search referenced by
 * {@code counterTwinSearchId}, or - when {@code counterAggregate} is set and no own search is
 * configured - aggregated from the direct {@code children} counters. All accessors are supplied
 * by Lombok on the implementing entity (chain setters return the entity type, covariant with
 * {@link #setCounter(Long)}); implementers only add the implements clause.
 * <p>
 * Counter loading and aggregation live once in
 * {@link org.twins.core.service.face.FaceCounterBadgeService}.
 */
public interface FaceCounterBadgeOwner extends FaceConfigEntity {
    UUID getCounterTwinSearchId();

    Boolean getCounterAggregate();

    Long getCounter();

    FaceCounterBadgeOwner setCounter(Long counter);

    /** Children kit the aggregate badge is summed over; kits are ordered per the config order. */
    Kit<? extends FaceCounterBadgeOwner, UUID> getChildren();
}
