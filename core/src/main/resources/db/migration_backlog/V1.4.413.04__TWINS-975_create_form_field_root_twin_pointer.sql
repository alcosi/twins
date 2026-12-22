-- Face WT001: create form field presets from a root twin pointer (TWINS-975).
--
-- head_twin_pointer_id is dropped from face_wt001_create_form: the head of the created twin is no longer
-- a form attribute. It is a regular field row on the system twin class field base_head
-- (00000000-0000-0000-0011-000000000009) configured like any other row - mode (head editability control),
-- search_id, a chain create form binding ("+ create" for the head itself).
--
-- The head PRESET source is the new generic field row column field_initializer_root_twin_pointer_id: a
-- twin pointer resolved against the twin of the request, whose result is passed to the field initializer
-- as the root twin (FieldInitializer.tryToInitializeValue(twin, rootTwin, ...) - null in flows without a
-- face context). The new featurer 5310 FieldInitializerRootTwin returns that root twin as the value, so
-- the base_head row with 5310 + the pointer produces the head: the server sets it on the create form draft
-- (the permission checks and the other presets see the same head the real create would use) and delivers
-- it to the client as the row's presetValue. The same column serves any single-link field row that needs
-- a context twin as its preset.
--
-- search_id on face_wt001_create_form_field: the same ABSTRACT reference (no FK on purpose) as on
-- face_wt001_filter (V1.4.399.03) - for fields whose editor offers a dropdown of values (twin link fields,
-- the head field among them, user fields, datalist-option select fields) it points to a pre-configured
-- search narrowing the dropdown options; the referenced config type
-- (twin_search / user_search / data_list_option_search) is resolved by the FE from the field type.
-- Null for scalar fields.
--
-- The backfill first converts the existing form head pointers into base_head field rows (RootTwin
-- initializer + the pointer, IMMUTABLE - the head arrives read-only and is sent on create). A form that
-- already has a base_head row keeps that row as configured: only the initializer and the root twin
-- pointer are set from the form head pointer. Then the form column is dropped (its index and FK go with it).

INSERT INTO featurer (id, featurer_type_id, class, name, description, deprecated)
VALUES (5310, 53, '', '', '', false) ON CONFLICT (id) DO NOTHING;

alter table face_wt001_create_form_field
    add column if not exists field_initializer_root_twin_pointer_id uuid
        constraint face_wt001_create_form_field_field_initializer_root_twin_pointer_id_fk
            references twin_pointer
            on update cascade on delete cascade;

create index if not exists idx_face_wt001_create_form_field_field_initializer_root_twin_pointer_id
    on face_wt001_create_form_field (field_initializer_root_twin_pointer_id);

alter table face_wt001_create_form_field
    add column if not exists search_id uuid;

DO $$
    BEGIN
        IF EXISTS (SELECT 1 FROM information_schema.columns
                   WHERE table_schema = 'public'
                     AND table_name = 'face_wt001_create_form'
                     AND column_name = 'head_twin_pointer_id') THEN
            UPDATE face_wt001_create_form_field ff
            SET field_initializer_featurer_id = 5310,
                field_initializer_root_twin_pointer_id = f.head_twin_pointer_id
            FROM face_wt001_create_form f
            WHERE ff.face_wt001_create_form_id = f.id
              AND ff.twin_class_field_id = '00000000-0000-0000-0011-000000000009'::uuid
              AND f.head_twin_pointer_id IS NOT NULL;

            INSERT INTO face_wt001_create_form_field
                (id, face_wt001_create_form_id, "order", twin_class_field_id,
                 field_initializer_featurer_id, field_initializer_root_twin_pointer_id,
                 force_required, mode, active)
            SELECT gen_random_uuid(), f.id, 0, '00000000-0000-0000-0011-000000000009'::uuid,
                   5310, f.head_twin_pointer_id, true, 'IMMUTABLE', true
            FROM face_wt001_create_form f
            WHERE f.head_twin_pointer_id IS NOT NULL
              AND NOT EXISTS (SELECT 1 FROM face_wt001_create_form_field ff
                              WHERE ff.face_wt001_create_form_id = f.id
                                AND ff.twin_class_field_id = '00000000-0000-0000-0011-000000000009'::uuid);
            ALTER TABLE face_wt001_create_form DROP COLUMN head_twin_pointer_id;
        END IF;
    END $$;
