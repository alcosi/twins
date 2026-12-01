-- Face WT001: group-by config rows.
--
-- face_wt001_grouping mirrors face_wt001_column: each row configures one twin-class field that the
-- FE table may group its rows by, with the position ("order") and the by_default flag marking the
-- grouping pre-applied on widget load. twin_pointer_validator_rule_id makes a grouping row
-- conditional (the face variant mechanism, same as columns); label_i18n_id optionally overrides
-- the field name in the grouping UI.
--
-- FK/index style matches face_wt001_column: cascade on the owning widget config and the referenced
-- field, restrict on the shared i18n.

create table if not exists face_wt001_grouping
(
    id                             uuid    not null
        primary key,
    face_wt001_id                  uuid    not null
        constraint face_wt001_grouping_face_wt001_id_fk
            references face_wt001
            on update cascade on delete cascade,
    twin_pointer_validator_rule_id uuid
        constraint face_wt001_grouping_twin_pointer_validator_rule_id_fk
            references twin_pointer_validator_rule
            on update cascade on delete cascade,
    twin_class_field_id            uuid    not null
        constraint face_wt001_grouping_twin_class_field_id_fk
            references twin_class_field
            on update cascade on delete cascade,
    "order"                        integer not null,
    label_i18n_id                  uuid
        constraint face_wt001_grouping_label_i18n_id_fk
            references i18n
            on update cascade on delete restrict,
    by_default                     boolean default false not null
);

create index if not exists idx_face_wt001_grouping_face_wt001_id
    on face_wt001_grouping (face_wt001_id);

create index if not exists idx_face_wt001_grouping_twin_pointer_validator_rule_id
    on face_wt001_grouping (twin_pointer_validator_rule_id);

create index if not exists idx_face_wt001_grouping_twin_class_field_id
    on face_wt001_grouping (twin_class_field_id);

create index if not exists idx_face_wt001_grouping_label_i18n_id
    on face_wt001_grouping (label_i18n_id);
