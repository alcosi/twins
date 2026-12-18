-- Configured search for worklog (see docs/configured_search_architecture.md)
--
-- Featurer slots reuse the freed low numbers (marked "//free" in FeaturerTwins):
--   type 12 — long-vacant (no rows in any migration)
--   type 14 — ex WidgetAccessor: the widget package was dropped from the codebase, its
--             featurer rows (1401-1404) are dangling. Row 1401 is taken over below
--             (class reset to ''); 1402-1404 are left for the widget cleanup ticket.

INSERT INTO featurer_type (id, name, description)
VALUES (12, 'WorklogFinder', 'Find worklog entries')
on conflict (id) do update set name=excluded.name,
                               description=excluded.description;

INSERT INTO featurer_type (id, name, description)
VALUES (14, 'WorklogSorter', 'Order worklog search')
on conflict (id) do update set name=excluded.name,
                               description=excluded.description;

insert into featurer(id, featurer_type_id, class, name, description, deprecated)
values (1201, 12, '', 'Stub', '', false)
on conflict (id) do update set name=excluded.name,
                               description=excluded.description;

-- 1401 is the dangling WidgetAccessorAllowAny row in init-created databases: take it over fully
insert into featurer(id, featurer_type_id, class, name, description, deprecated)
values (1401, 14, '', 'Unsorted', '', false)
on conflict (id) do update set featurer_type_id=excluded.featurer_type_id,
                               class=excluded.class,
                               name=excluded.name,
                               description=excluded.description,
                               deprecated=excluded.deprecated;

CREATE TABLE IF NOT EXISTS worklog_search (
    id         UUID PRIMARY KEY,
    domain_id  UUID REFERENCES domain (id) ON DELETE CASCADE,  -- null = system-wide
    name       VARCHAR NOT NULL,
    -- sorter block:
    force_sorting              BOOLEAN NOT NULL DEFAULT FALSE,
    worklog_sorter_featurer_id INTEGER NOT NULL DEFAULT 1401 REFERENCES featurer (id),
    worklog_sorter_params      HSTORE
);

CREATE TABLE IF NOT EXISTS worklog_search_predicate (
    id                         UUID PRIMARY KEY,
    worklog_search_id          UUID NOT NULL REFERENCES worklog_search (id) ON DELETE CASCADE,
    worklog_finder_featurer_id INTEGER NOT NULL REFERENCES featurer (id) ON DELETE RESTRICT,
    worklog_finder_params      HSTORE DEFAULT ''::hstore
);

CREATE INDEX IF NOT EXISTS idx_worklog_search_domain_id
    ON worklog_search (domain_id);

CREATE INDEX IF NOT EXISTS idx_worklog_search_sorter_featurer_id
    ON worklog_search (worklog_sorter_featurer_id);

CREATE INDEX IF NOT EXISTS idx_worklog_search_predicate_search_id
    ON worklog_search_predicate (worklog_search_id);

CREATE INDEX IF NOT EXISTS idx_worklog_search_predicate_finder_featurer_id
    ON worklog_search_predicate (worklog_finder_featurer_id);

-- UNLIMITED system row: "no configured search" marker, see SystemIds.WorklogSearch.UNLIMITED
INSERT INTO worklog_search (id, domain_id, name, force_sorting, worklog_sorter_featurer_id)
values ('00000000-0000-0000-0014-000000000008', null, 'Unlimited worklog search', false, 1401)
on conflict do nothing;
