-- twin_class_id on face_wt001_filter_form is unused: a root form's class is the widget's,
-- a chain form's class is the far side of the bound link field.
-- V1.4.415.01 is already applied and created the column as NOT NULL, so this drop is a follow-up.

alter table face_wt001_filter_form
    drop constraint if exists face_wt001_filter_form_twin_class_id_fk;

drop index if exists idx_face_wt001_filter_form_twin_class_id;

alter table face_wt001_filter_form
    drop column if exists twin_class_id;
