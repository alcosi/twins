-- TWINS-953: Add composite index on twin(created_at, id) to support the platform default sort.
--
-- Context:
-- TwinSearchService (EntitySearchService.defaultSortMap) applies CREATED_AT DESC as the entity default
-- sort for all paged twin searches without an explicit client/configured sort, plus an id ASC tie-breaker
-- (EntitySearchService.addSortTieBreaker) appended as the last ORDER BY key for deterministic pagination.
-- Before TWINS-953 this default lived at endpoint level (@SimplePaginationParams on TwinSearchController);
-- the refactoring promotes it to a platform-level default executed by every paged twin search.
--
-- No index exists on twin.created_at (verified across all migrations up to V1.4.99.x), so the default
-- listing degrades to a full scan + top-N heapsort as the twin table grows. The composite index
-- (created_at DESC, id ASC) lets PostgreSQL serve the default ORDER BY created_at DESC, id ASC LIMIT page
-- directly from the index (index-ordered scan, no sort node) and is keyset-pagination ready
-- for a future roadmap item.
--
-- Note on CONCURRENTLY:
-- Flyway wraps migrations in a transaction, so CREATE INDEX CONCURRENTLY cannot be used here.
-- For large twin tables (>1M rows), consider running this statement manually with
-- CONCURRENTLY out-of-band before deploying the application version that depends on this index.
-- Build time on a typical dev table (<100k rows) is well under a second.

CREATE INDEX IF NOT EXISTS twin_created_at_id_index
    ON twin (created_at DESC, id ASC);
