package org.twins.core.domain.search;

import java.lang.annotation.*;

/**
 * Marks a domain-search field as a client-narrowable filter field: the configured-search flow
 * (ConfiguredSearchService.narrowSearch) narrows it, scanning annotated fields once per class.
 * Narrowed field types: {@code Set} (intersection; union for {@link #exclude} fields),
 * {@code Ternary}, {@code Map<UUID, Boolean>} (flag-wise; key-union for {@link #exclude} maps),
 * {@code Map<UUID, Set<UUID>>} link maps (the mode is derived from the AnyOf/AllOf field name and
 * {@link #exclude}), range types ({@code DataTimeRange}, {@code IntegerRange}, {@code LongRange} —
 * range intersection), {@code TwinFieldFilter} (CNF clause append). An annotated field of an
 * unsupported type is skipped with a scan-time warning; a map with an unresolvable value type
 * fails the scan — extend ConfiguredSearchService.fieldNarrowingFor instead of letting the field
 * narrow silently. For narrowing that the generic scan cannot express, override
 * ConfiguredSearchService.narrowSearchSpecific in the config service.
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
public @interface SearchFilter {
    /**
     * Exclude-semantics field (NOT IN / NOT LIKE / "no such link"): narrowing unions the
     * exclusions instead of intersecting them — intersecting exclusions would silently drop some
     * of them and widen the result beyond the configured search. For link maps it also switches
     * the value merge to union (an empty value set is a wildcard — "no such link at all" — and
     * wins the merge).
     */
    boolean exclude() default false;
}
