-- TWINS-993: configured search for space_role_user (see docs/architecture/configured_search_architecture.md).
--
-- Featurer slots: SpaceRoleUserFinder/SpaceRoleUserSorter take the next fresh pair 67/68 with
-- stub ids 6701/6801 (after the space_role pair 65/66, V1.4.xxx.987.01).
-- The WT013 space members widget (V1.4.xxx.993.01 face_wt013) consumes this search for its
-- members table; rows are fetched via POST /private/space_role_user/search/{searchId}/v1
-- with params = the widget's spaceRoleUserSearchParams (the pointed twin restriction twinId).

INSERT INTO featurer_type (id, name, description)
VALUES (67, 'SpaceRoleUserFinder', 'Find space role users')
on conflict (id) do update set name=excluded.name,
                               description=excluded.description;

INSERT INTO featurer_type (id, name, description)
VALUES (68, 'SpaceRoleUserSorter', 'Order space role user search')
on conflict (id) do update set name=excluded.name,
                               description=excluded.description;

insert into featurer(id, featurer_type_id, class, name, description, deprecated)
values (6701, 67, '', 'Stub', '', false)
on conflict (id) do update set name=excluded.name,
                               description=excluded.description;

insert into featurer(id, featurer_type_id, class, name, description, deprecated)
values (6702, 67, '', 'By twin id (requested)', 'Scope space role user search by the space twin id given via runtime param', false)
on conflict (id) do update set name=excluded.name,
                               description=excluded.description;

insert into featurer(id, featurer_type_id, class, name, description, deprecated)
values (6703, 67, '', 'By space role id (requested)', 'Scope space role user search by space role ids given via runtime params', false)
on conflict (id) do update set name=excluded.name,
                               description=excluded.description;

insert into featurer(id, featurer_type_id, class, name, description, deprecated)
values (6704, 67, '', 'By space role id (given)', 'Scope space role user search by given space role ids', false)
on conflict (id) do update set name=excluded.name,
                               description=excluded.description;

insert into featurer(id, featurer_type_id, class, name, description, deprecated)
values (6801, 68, '', 'Unsorted', '', false)
on conflict (id) do update set name=excluded.name,
                               description=excluded.description;

CREATE TABLE IF NOT EXISTS space_role_user_search (
    id         UUID PRIMARY KEY,
    domain_id  UUID REFERENCES domain (id) ON DELETE CASCADE,  -- null = system-wide
    name       VARCHAR NOT NULL,
    -- sorter block:
    force_sorting                     BOOLEAN NOT NULL DEFAULT FALSE,
    space_role_user_sorter_featurer_id INTEGER NOT NULL DEFAULT 6801 REFERENCES featurer (id),
    space_role_user_sorter_params      HSTORE
);

CREATE TABLE IF NOT EXISTS space_role_user_search_predicate (
    id                            UUID PRIMARY KEY,
    space_role_user_search_id     UUID NOT NULL REFERENCES space_role_user_search (id) ON DELETE CASCADE,
    space_role_user_finder_featurer_id INTEGER NOT NULL REFERENCES featurer (id) ON DELETE RESTRICT,
    space_role_user_finder_params HSTORE DEFAULT ''::hstore
);

CREATE INDEX IF NOT EXISTS idx_space_role_user_search_domain_id
    ON space_role_user_search (domain_id);

CREATE INDEX IF NOT EXISTS idx_space_role_user_search_sorter_featurer_id
    ON space_role_user_search (space_role_user_sorter_featurer_id);

CREATE INDEX IF NOT EXISTS idx_space_role_user_search_predicate_search_id
    ON space_role_user_search_predicate (space_role_user_search_id);

CREATE INDEX IF NOT EXISTS idx_space_role_user_search_predicate_finder_featurer_id
    ON space_role_user_search_predicate (space_role_user_finder_featurer_id);

-- UNLIMITED system row: "no configured search" marker, see SystemIds.SpaceRoleUserSearch.UNLIMITED
INSERT INTO space_role_user_search (id, domain_id, name, force_sorting, space_role_user_sorter_featurer_id)
values ('00000000-0000-0000-0014-000000000010', null, 'Unlimited space role user search', false, 6801)
on conflict do nothing;
