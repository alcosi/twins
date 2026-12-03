-- TWINS-857: Covering indexes for the twin group/count API access patterns.
--
-- Context:
-- TWINS-857 adds GROUP BY count queries over dynamic twin class fields:
--   - link fields:   LEFT JOIN twin_link ON (src_twin_id|dst_twin_id = twin.id AND link_id = ?)
--                    GROUP BY the far twin column; forward links probe by src_twin_id, backward by dst_twin_id.
--   - user fields:   LEFT JOIN twin_field_user ON (twin_id = twin.id AND twin_class_field_id = ?)
--                    GROUP BY user_id.
--   - datalist/timestamp fields: LEFT JOIN on the field table GROUP BY the option/value column.
--
-- Verified on a live database (EXPLAIN ANALYZE, PG 16): every form currently does a heap fetch for each
-- joined row, because the existing indexes are single-column or miss the group-by column:
--   twin_link:            single indexes on src_twin_id / dst_twin_id / link_id + UNIQUE(src, dst, link_id)
--   twin_field_user:      (twin_class_field_id, user_id) + twin_id
--   twin_field_timestamp: UNIQUE(twin_id, twin_class_field_id) + (twin_class_field_id, value)
--
-- The new composites cover the full join output, so PostgreSQL can serve the right side of the join
-- as an index-only scan:
--   twin_link(link_id, src_twin_id, dst_twin_id)        — scan by link_id, forward join, output dst_twin_id
--   twin_link(dst_twin_id, link_id, src_twin_id)        — backward probe by dst_twin_id + link filter
--   twin_field_user(twin_id, twin_class_field_id, user_id)   — probe from the twin side, output user_id
--   twin_field_timestamp(twin_class_field_id, twin_id, value) — scan by field id, join + group value
--
-- Note on CONCURRENTLY:
-- Flyway wraps migrations in a transaction, so CREATE INDEX CONCURRENTLY cannot be used here.
-- For large tables (>1M rows), consider running these statements manually with CONCURRENTLY out-of-band
-- before deploying the application version that depends on these indexes.
-- ANALYZE at the end refreshes planner statistics right away instead of waiting for autovacuum.

CREATE INDEX IF NOT EXISTS twin_link_link_id_src_twin_id_dst_twin_id_index
    ON twin_link (link_id, src_twin_id, dst_twin_id);

CREATE INDEX IF NOT EXISTS twin_link_dst_twin_id_link_id_src_twin_id_index
    ON twin_link (dst_twin_id, link_id, src_twin_id);

CREATE INDEX IF NOT EXISTS twin_field_user_twin_id_twin_class_field_id_user_id_index
    ON twin_field_user (twin_id, twin_class_field_id, user_id);

CREATE INDEX IF NOT EXISTS twin_field_timestamp_twin_class_field_id_twin_id_value_index
    ON twin_field_timestamp (twin_class_field_id, twin_id, value);

ANALYZE twin_link;
ANALYZE twin_field_user;
ANALYZE twin_field_timestamp;
