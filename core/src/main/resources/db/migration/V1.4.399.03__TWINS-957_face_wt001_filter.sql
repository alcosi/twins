-- Face WT001: filter field config rows.
--
-- face_wt001_filter mirrors face_wt001_column/face_wt001_grouping: each row configures one
-- twin-class field available in the widget's filter panel, with the position ("order") and an
-- optional label override. twin_pointer_validator_rule_id makes a filter row conditional
-- (the face variant mechanism, same as columns).
--
-- search_id is an ABSTRACT reference (no FK on purpose): for fields whose filter editor offers
-- a dropdown of values (twin link fields, user fields, datalist-option select fields) it points
-- to a pre-configured search narrowing the dropdown options. The referenced config type depends
-- on the field type and is resolved by the FE:
--   - link/twin-select field  -> twin_search
--   - user field              -> user_search
--   - datalist select field   -> data_list_option_search
-- For scalar fields (text, number, date, ...) search_id stays null.

create table if not exists face_wt001_filter
(
    id                             uuid    not null
        primary key,
    face_wt001_id                  uuid    not null
        constraint face_wt001_filter_face_wt001_id_fk
            references face_wt001
            on update cascade on delete cascade,
    twin_pointer_validator_rule_id uuid
        constraint face_wt001_filter_twin_pointer_validator_rule_id_fk
            references twin_pointer_validator_rule
            on update cascade on delete cascade,
    twin_class_field_id            uuid    not null
        constraint face_wt001_filter_twin_class_field_id_fk
            references twin_class_field
            on update cascade on delete cascade,
    "order"                        integer not null,
    label_i18n_id                  uuid
        constraint face_wt001_filter_label_i18n_id_fk
            references i18n
            on update cascade on delete restrict,
    search_id                      uuid
);

create index if not exists idx_face_wt001_filter_face_wt001_id
    on face_wt001_filter (face_wt001_id);

create index if not exists idx_face_wt001_filter_twin_pointer_validator_rule_id
    on face_wt001_filter (twin_pointer_validator_rule_id);

create index if not exists idx_face_wt001_filter_twin_class_field_id
    on face_wt001_filter (twin_class_field_id);

create index if not exists idx_face_wt001_filter_label_i18n_id
    on face_wt001_filter (label_i18n_id);
