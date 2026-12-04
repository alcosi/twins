package org.twins.core.domain.search;

import java.lang.annotation.*;

/**
 * Marks a domain-search field as a client-narrowable filter field: the configured-search flow
 * (ConfiguredSearchService.narrowSearch) narrows it, scanning annotated fields once per class.
 * Narrowed field types: {@code Set} (intersection), {@code Ternary},
 * {@code Map<UUID, Boolean>} (flag-wise), {@code Map<UUID, Set<UUID>>} (key-wise intersect,
 * main-only keys survive), range types ({@code DataTimeRange}, {@code IntegerRange},
 * {@code LongRange} — range intersection), {@code TwinFieldFilter} (CNF clause append).
 * Fields of any other type (e.g. hierarchy objects, composite lists) are skipped — the
 * annotation marks them as filter fields, but narrowing is not implemented for them yet.
 * For narrowing that the generic scan cannot express, override
 * ConfiguredSearchService.narrowSearchSpecific in the config service.
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
public @interface SearchFilter {
}
