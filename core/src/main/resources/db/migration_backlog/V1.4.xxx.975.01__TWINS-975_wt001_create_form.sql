-- Face WT001: create forms (WT001-native twin creation).
--
-- face_wt001_create_form: one row per twin class that can be created from the table. Both tables are
-- multi-variant configs (twin_pointer_validator_rule_id + "order", the same mechanism as columns /
-- groupings / filters). head_twin_pointer_id selects the head twin for the created twins; null means
-- the head is not needed. label_i18n_id optionally overrides the twin class name.
--
-- face_wt001_create_form_field: settings of one twin class field inside that form. The preset is a
-- FieldInitializer featurer (field_initializer_featurer_id + field_initializer_params, the same
-- columns as on twin_class_field). force_required can only turn a class-optional field into a
-- required one for this form (a class-required field is never released). mode is how the field takes
-- part in the form (one value instead of the former editable / visible flags, so that a conflicting
-- combination cannot be configured): EDITABLE - input, the value is sent on twin create; HIDDEN - not
-- rendered, the preset is sent as is; TRANSIENT - rendered read-only with its preset, not sent;
-- IMMUTABLE - rendered read-only (locked) with its preset, the preset is sent as is.
--
-- show_create_button is removed from face_wt001: the FE shows the create UI when createForms is
-- non-empty. modal_face_id is kept, but no longer drives WT001 creation (navigation to an unrelated
-- face), so configs that hid the button lose their modal face to stay hidden.
--
-- FK/index style matches face_wt001_grouping: cascade on the owning widget config and the referenced
-- config rows, restrict on the shared i18n.

create table if not exists face_wt001_create_form
(
    id                             uuid    not null
        primary key,
    face_wt001_id                  uuid    not null
        constraint face_wt001_create_form_face_wt001_id_fk
            references face_wt001
            on update cascade on delete cascade,
    twin_pointer_validator_rule_id uuid
        constraint face_wt001_create_form_twin_pointer_validator_rule_id_fk
            references twin_pointer_validator_rule
            on update cascade on delete cascade,
    "order"                        integer not null,
    label_i18n_id                  uuid
        constraint face_wt001_create_form_label_i18n_id_fk
            references i18n
            on update cascade on delete restrict,
    twin_class_id                  uuid    not null
        constraint face_wt001_create_form_twin_class_id_fk
            references twin_class
            on update cascade on delete cascade,
    head_twin_pointer_id           uuid
        constraint face_wt001_create_form_head_twin_pointer_id_fk
            references twin_pointer
            on update cascade on delete cascade
);

create index if not exists idx_face_wt001_create_form_face_wt001_id
    on face_wt001_create_form (face_wt001_id);

create index if not exists idx_face_wt001_create_form_twin_pointer_validator_rule_id
    on face_wt001_create_form (twin_pointer_validator_rule_id);

create index if not exists idx_face_wt001_create_form_label_i18n_id
    on face_wt001_create_form (label_i18n_id);

create index if not exists idx_face_wt001_create_form_twin_class_id
    on face_wt001_create_form (twin_class_id);

create index if not exists idx_face_wt001_create_form_head_twin_pointer_id
    on face_wt001_create_form (head_twin_pointer_id);

create table if not exists face_wt001_create_form_field
(
    id                             uuid    not null
        primary key,
    face_wt001_create_form_id      uuid    not null
        constraint face_wt001_create_form_field_face_wt001_create_form_id_fk
            references face_wt001_create_form
            on update cascade on delete cascade,
    twin_pointer_validator_rule_id uuid
        constraint face_wt001_create_form_field_twin_pointer_validator_rule_id_fk
            references twin_pointer_validator_rule
            on update cascade on delete cascade,
    "order"                        integer not null,
    twin_class_field_id            uuid    not null
        constraint face_wt001_create_form_field_twin_class_field_id_fk
            references twin_class_field
            on update cascade on delete cascade,
    label_i18n_id                  uuid
        constraint face_wt001_create_form_field_label_i18n_id_fk
            references i18n
            on update cascade on delete restrict,
    field_initializer_featurer_id  integer,
    field_initializer_params       hstore,
    force_required                 boolean default false not null,
    mode                           varchar(255) default 'EDITABLE' not null
);

create index if not exists idx_face_wt001_create_form_field_face_wt001_create_form_id
    on face_wt001_create_form_field (face_wt001_create_form_id);

create index if not exists idx_face_wt001_create_form_field_twin_pointer_validator_rule_id
    on face_wt001_create_form_field (twin_pointer_validator_rule_id);

create index if not exists idx_face_wt001_create_form_field_twin_class_field_id
    on face_wt001_create_form_field (twin_class_field_id);

create index if not exists idx_face_wt001_create_form_field_label_i18n_id
    on face_wt001_create_form_field (label_i18n_id);

-- the create button was hidden for these configs => keep them without the create button
-- (the FE rule becomes modalFaceId != null). Guarded on the column so the file can be re-run as a whole.
DO $$
    BEGIN
        IF EXISTS (SELECT 1 FROM information_schema.columns
                   WHERE table_schema = 'public'
                     AND table_name = 'face_wt001'
                     AND column_name = 'show_create_button') THEN
            UPDATE face_wt001
                SET modal_face_id = null
                WHERE show_create_button = false
                  AND modal_face_id is not null;
            ALTER TABLE face_wt001 DROP COLUMN show_create_button;
        END IF;
    END $$;
