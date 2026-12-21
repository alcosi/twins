-- Face WT001: search_id on the create form field rows (TWINS-975).
--
-- The same ABSTRACT reference (no FK on purpose) as on face_wt001_filter (V1.4.399.03). For fields
-- whose editor offers a dropdown of values (twin link fields, the head field base_head
-- (00000000-0000-0000-0011-000000000009) among them, user fields, datalist-option select fields) it
-- points to a pre-configured search narrowing the dropdown options; the referenced config type
-- (twin_search / user_search / data_list_option_search) is resolved by the FE from the field type.
-- Null for scalar fields.
--
-- The head of the created twin needs no new column: it is delivered to the client as a regular
-- create form FIELD row on base_head — the configured row, or a shadow row synthesized by the
-- server when the form head pointer resolves a head and no row is configured. The row carries the
-- head as its presetValue (from the form head_twin_pointer_id), its mode controls the head
-- editability, and a chain create form can be bound to a configured head row.

alter table face_wt001_create_form_field
    add column if not exists search_id uuid;
