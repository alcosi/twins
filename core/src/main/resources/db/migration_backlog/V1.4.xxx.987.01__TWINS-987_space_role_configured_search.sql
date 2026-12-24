-- Configured search for space_role (see docs/architecture/configured_search_architecture.md)
--
-- Featurer slots: the low type numbers are all taken (worklog reused the last freed pair 12/14),
-- so SpaceRoleFinder/SpaceRoleSorter take the next fresh pair 65/66 with stub ids 6501/6601.

INSERT INTO featurer_type (id, name, description)
VALUES (65, 'SpaceRoleFinder', 'Find space roles')
on conflict (id) do update set name=excluded.name,
                               description=excluded.description;

INSERT INTO featurer_type (id, name, description)
VALUES (66, 'SpaceRoleSorter', 'Order space role search')
on conflict (id) do update set name=excluded.name,
                               description=excluded.description;

insert into featurer(id, featurer_type_id, class, name, description, deprecated)
values (6501, 65, '', 'Stub', '', false)
on conflict (id) do update set name=excluded.name,
                               description=excluded.description;

insert into featurer(id, featurer_type_id, class, name, description, deprecated)
values (6502, 65, '', 'By class of requested twin', 'Scope space role search by the twin class of the twin given via runtime param', false)
on conflict (id) do update set name=excluded.name,
                               description=excluded.description;

insert into featurer(id, featurer_type_id, class, name, description, deprecated)
values (6503, 65, '', 'By class id (requested)', 'Scope space role search by twin class ids given via runtime params', false)
on conflict (id) do update set name=excluded.name,
                               description=excluded.description;

insert into featurer(id, featurer_type_id, class, name, description, deprecated)
values (6504, 65, '', 'By class id (given)', 'Scope space role search by given twin class ids', false)
on conflict (id) do update set name=excluded.name,
                               description=excluded.description;

insert into featurer(id, featurer_type_id, class, name, description, deprecated)
values (6601, 66, '', 'Unsorted', '', false)
on conflict (id) do update set name=excluded.name,
                               description=excluded.description;

CREATE TABLE IF NOT EXISTS space_role_search (
    id         UUID PRIMARY KEY,
    domain_id  UUID REFERENCES domain (id) ON DELETE CASCADE,  -- null = system-wide
    name       VARCHAR NOT NULL,
    -- sorter block:
    force_sorting                BOOLEAN NOT NULL DEFAULT FALSE,
    space_role_sorter_featurer_id INTEGER NOT NULL DEFAULT 6601 REFERENCES featurer (id),
    space_role_sorter_params     HSTORE
);

CREATE TABLE IF NOT EXISTS space_role_search_predicate (
    id                         UUID PRIMARY KEY,
    space_role_search_id       UUID NOT NULL REFERENCES space_role_search (id) ON DELETE CASCADE,
    space_role_finder_featurer_id INTEGER NOT NULL REFERENCES featurer (id) ON DELETE RESTRICT,
    space_role_finder_params   HSTORE DEFAULT ''::hstore
);

CREATE INDEX IF NOT EXISTS idx_space_role_search_domain_id
    ON space_role_search (domain_id);

CREATE INDEX IF NOT EXISTS idx_space_role_search_sorter_featurer_id
    ON space_role_search (space_role_sorter_featurer_id);

CREATE INDEX IF NOT EXISTS idx_space_role_search_predicate_search_id
    ON space_role_search_predicate (space_role_search_id);

CREATE INDEX IF NOT EXISTS idx_space_role_search_predicate_finder_featurer_id
    ON space_role_search_predicate (space_role_finder_featurer_id);

-- UNLIMITED system row: "no configured search" marker, see SystemIds.SpaceRoleSearch.UNLIMITED
INSERT INTO space_role_search (id, domain_id, name, force_sorting, space_role_sorter_featurer_id)
values ('00000000-0000-0000-0014-000000000009', null, 'Unlimited space role search', false, 6601)
on conflict do nothing;
