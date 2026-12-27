-- TWINS-988: face component WT012 "Twins worklog widget" — worklog table of the requested twin.
-- Config table face_wt012 mirrors face_wt008 (V1.4.394.07) layout: a pointed widget
-- (target_twin_pointer_id, see V1.4.394.06) whose rows are fetched via a configured search.
-- Worklog entries are fetched via POST /private/worklog/search/{searchId}/v1 with
-- params = the config's worklogSearchParams (the backend applies the pointed twin restriction there,
-- the FE re-sends the map without changes); user options for the "log for another user" input —
-- params = alienUserSearchParams. Defaults to the UNLIMITED system row
-- (SystemIds.WorklogSearch.UNLIMITED, V1.4.405.06) = "no configured predicates".
-- alien_user_search_id: the configured user search feeding the "log time for another user" input
-- (the input is shown only when the pointed twin's actions contain WORKLOG_ADD_ALIEN). The options are
-- fetched via POST /private/user/search/{searchId}/v1. Defaults to the UNLIMITED system row
-- (SystemIds.UserSearch.UNLIMITED) = "no configured predicates".
-- label_i18n_id is nullable on purpose: empty label falls back to FE default "Worklog"
-- (I18nCacheHolder.addId(null) returns "").

insert into face_component (id, face_component_type_id, name, description)
values ('WT012', 'WIDGET', 'Twins worklog widget', 'Worklog table of the requested twin')
    on conflict do nothing;

create table if not exists face_wt012
(
    id                             uuid    not null
        primary key,
    face_id                        uuid    not null
        references face
        on update cascade on delete cascade,
    twin_pointer_validator_rule_id uuid
        references twin_pointer_validator_rule
        on update cascade on delete cascade,
    target_twin_pointer_id         uuid
        references twin_pointer
        on update cascade on delete cascade,
    key                            varchar,
    label_i18n_id                  uuid
        references i18n
        on update cascade on delete restrict,
    worklog_search_id              uuid    not null default '00000000-0000-0000-0014-000000000008'
        references worklog_search
        on update cascade on delete restrict,
    alien_user_search_id           uuid    not null default '00000000-0000-0000-0014-000000000004'
        references user_search
        on update cascade on delete restrict,
    -- optional configured search contexts feeding the *SearchParams companions (the §6 convention,
    -- collected over the default params by FaceSearchContextService - see V1.4.xxx.990.01)
    worklog_search_context_id      uuid
        references context
        on update cascade on delete set null,
    alien_user_search_context_id   uuid
        references context
        on update cascade on delete set null,
    style_classes                  varchar
);

create index if not exists face_wt012_face_id_idx
    on face_wt012 (face_id);

create index if not exists face_wt012_twin_pointer_validator_rule_id_idx
    on face_wt012 (twin_pointer_validator_rule_id);

create index if not exists face_wt012_target_twin_pointer_id_idx
    on face_wt012 (target_twin_pointer_id);

create index if not exists face_wt012_label_i18n_id_idx
    on face_wt012 (label_i18n_id);

create index if not exists face_wt012_worklog_search_id_idx
    on face_wt012 (worklog_search_id);

create index if not exists face_wt012_alien_user_search_id_idx
    on face_wt012 (alien_user_search_id);

create index if not exists face_wt012_worklog_search_context_id_idx
    on face_wt012 (worklog_search_context_id);

create index if not exists face_wt012_alien_user_search_context_id_idx
    on face_wt012 (alien_user_search_context_id);
