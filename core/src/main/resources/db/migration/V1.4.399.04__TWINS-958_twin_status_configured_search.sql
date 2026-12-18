-- Configured search for twin_status (see docs/configured_search_architecture.md)

INSERT INTO featurer_type (id, name, description)
VALUES (61, 'TwinStatusFinder', 'Find twin statuses')
on conflict (id) do update set name=excluded.name,
                               description=excluded.description;

INSERT INTO featurer_type (id, name, description)
VALUES (62, 'TwinStatusSorter', 'Order twin statuses search')
on conflict (id) do update set name=excluded.name,
                               description=excluded.description;

insert into featurer(id, featurer_type_id, class, name, description, deprecated)
values (6101, 61, '', 'Stub', '', false)
on conflict (id) do update set name=excluded.name,
                               description=excluded.description;

insert into featurer(id, featurer_type_id, class, name, description, deprecated)
values (6201, 62, '', 'Unsorted', '', false)
on conflict (id) do update set name=excluded.name,
                               description=excluded.description;

CREATE TABLE IF NOT EXISTS twin_status_search (
    id         UUID PRIMARY KEY,
    domain_id  UUID REFERENCES domain (id) ON DELETE CASCADE,  -- null = system-wide
    name       VARCHAR NOT NULL,
    -- sorter block:
    force_sorting                BOOLEAN NOT NULL DEFAULT FALSE,
    twin_status_sorter_featurer_id INTEGER NOT NULL DEFAULT 6201 REFERENCES featurer (id),
    twin_status_sorter_params    HSTORE
);

CREATE TABLE IF NOT EXISTS twin_status_search_predicate (
    id                         UUID PRIMARY KEY,
    twin_status_search_id      UUID NOT NULL REFERENCES twin_status_search (id) ON DELETE CASCADE,
    twin_status_finder_featurer_id INTEGER NOT NULL REFERENCES featurer (id) ON DELETE RESTRICT,
    twin_status_finder_params  HSTORE DEFAULT ''::hstore
);

CREATE INDEX IF NOT EXISTS idx_twin_status_search_domain_id
    ON twin_status_search (domain_id);

CREATE INDEX IF NOT EXISTS idx_twin_status_search_sorter_featurer_id
    ON twin_status_search (twin_status_sorter_featurer_id);

CREATE INDEX IF NOT EXISTS idx_twin_status_search_predicate_search_id
    ON twin_status_search_predicate (twin_status_search_id);

CREATE INDEX IF NOT EXISTS idx_twin_status_search_predicate_finder_featurer_id
    ON twin_status_search_predicate (twin_status_finder_featurer_id);

-- UNLIMITED system row: "no configured search" marker, see SystemIds.TwinStatusSearch.UNLIMITED
INSERT INTO twin_status_search (id, domain_id, name, force_sorting, twin_status_sorter_featurer_id)
values ('00000000-0000-0000-0014-000000000007', null, 'Unlimited twin status search', false, 6201)
on conflict do nothing;
