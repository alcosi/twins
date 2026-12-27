-- TWINS-993: face component WT013 "Twins space members widget" — space members (users in
-- roles) table of the requested twin.
-- Config table face_wt013 mirrors face_wt012 (V1.4.xxx.988.01) layout: a pointed widget
-- (target_twin_pointer_id, see V1.4.394.06). The pointed twin is the space where a user is
-- added in the new role (pointedTwinId of the widget DTO).
-- Three configured searches feed the widget:
-- - space_role_user_search_id: the members table rows — fetched via
--   POST /private/space_role_user/search/{searchId}/v1 with params = spaceRoleUserSearchParams
--   (the backend applies the pointed twin restriction there, the FE re-sends the map without
--   changes; the table is grouped by space role). Defaults to the UNLIMITED system row
--   (SystemIds.SpaceRoleUserSearch.UNLIMITED, V1.4.xxx.993.01 space_role_user_search) =
--   "no configured predicates".
-- - space_role_search_id: the roles the user can be added to via the widget — fetched via
--   POST /private/space_role/search/{searchId}/v1 with params = spaceRoleSearchParams (the
--   backend applies the pointed twin restriction; SpaceRoleFinderByClassOfRequestedTwin scopes
--   the roles by the pointed twin's class). Defaults to the UNLIMITED system row
--   (SystemIds.SpaceRoleSearch.UNLIMITED, V1.4.xxx.987.01).
-- - user_search_id: the users that can be added — fetched via
--   POST /private/user/search/{searchId}/v1 with params = userSearchParams.
--   Defaults to the UNLIMITED system row (SystemIds.UserSearch.UNLIMITED).
-- Adding a user goes via the existing POST /private/space/{spaceId}/role/{roleId}/users/manage/v1
-- with spaceId = pointedTwinId, roleId from the role options, users from the user options.
-- The add permission will be gated by the twin action SPACE_ROLE_MEMBER_MANAGE (a separate
-- ticket); until the action exists the FE shows the add button without a permission check.
-- label_i18n_id is nullable on purpose: empty label falls back to FE default "Members"
-- (I18nCacheHolder.addId(null) returns "").

insert into face_component (id, face_component_type_id, name, description)
values ('WT013', 'WIDGET', 'Twins space members widget', 'Space members (users in roles) table of the requested twin')
    on conflict do nothing;

create table if not exists face_wt013
(
    id                              uuid    not null
        primary key,
    face_id                         uuid    not null
        references face
        on update cascade on delete cascade,
    twin_pointer_validator_rule_id   uuid
        references twin_pointer_validator_rule
        on update cascade on delete cascade,
    target_twin_pointer_id          uuid
        references twin_pointer
        on update cascade on delete cascade,
    key                             varchar,
    label_i18n_id                   uuid
        references i18n
        on update cascade on delete restrict,
    space_role_user_search_id       uuid    not null default '00000000-0000-0000-0014-000000000010'
        references space_role_user_search
        on update cascade on delete restrict,
    space_role_search_id            uuid    not null default '00000000-0000-0000-0014-000000000009'
        references space_role_search
        on update cascade on delete restrict,
    user_search_id                  uuid    not null default '00000000-0000-0000-0014-000000000004'
        references user_search
        on update cascade on delete restrict,
    -- optional configured search contexts feeding the *SearchParams companions (the §6 convention,
    -- collected over the default params by FaceSearchContextService - see V1.4.xxx.990.01)
    space_role_user_search_context_id uuid
        references context
        on update cascade on delete set null,
    space_role_search_context_id    uuid
        references context
        on update cascade on delete set null,
    user_search_context_id          uuid
        references context
        on update cascade on delete set null,
    style_classes                   varchar
);

create index if not exists face_wt013_face_id_idx
    on face_wt013 (face_id);

create index if not exists face_wt013_twin_pointer_validator_rule_id_idx
    on face_wt013 (twin_pointer_validator_rule_id);

create index if not exists face_wt013_target_twin_pointer_id_idx
    on face_wt013 (target_twin_pointer_id);

create index if not exists face_wt013_label_i18n_id_idx
    on face_wt013 (label_i18n_id);

create index if not exists face_wt013_space_role_user_search_id_idx
    on face_wt013 (space_role_user_search_id);

create index if not exists face_wt013_space_role_search_id_idx
    on face_wt013 (space_role_search_id);

create index if not exists face_wt013_user_search_id_idx
    on face_wt013 (user_search_id);

create index if not exists face_wt013_space_role_user_search_context_id_idx
    on face_wt013 (space_role_user_search_context_id);

create index if not exists face_wt013_space_role_search_context_id_idx
    on face_wt013 (space_role_search_context_id);

create index if not exists face_wt013_user_search_context_id_idx
    on face_wt013 (user_search_context_id);
