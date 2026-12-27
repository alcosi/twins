-- TWINS-987: display_mode for the twin class field of a widget's field rows.
-- The client decides how to render a field's value inside the widget and signals it with a short string;
-- for a grouping the same way in the group caption — the grouped value. The server only stores and serves
-- it as is. Nullable: null = the default rendering for the field type, so existing rows keep working
-- unchanged. The vocabulary is client-owned and interpreted per field type — documented for the frontend
-- in ai/plans/TWINS-987-display-mode-fe.md, not fixed here or in the code.
-- Scope: the rows the client actually renders by field - a WT001 table column (face_wt001_column), a WT001
-- grouping (face_wt001_grouping, the group caption is the grouped value) and a WT011 form field
-- (face_wt011_field). The other face tables with a twin_class_field pointer are left out on purpose: the
-- wt003/004/005 substitutions have their own fixed semantics, and the wt001 create/filter form fields are
-- server-driven inputs rather than rendered values - add the column there later if a real need shows up.

alter table face_wt001_column
    add if not exists display_mode varchar(50);

alter table face_wt001_grouping
    add if not exists display_mode varchar(50);

alter table face_wt011_field
    add if not exists display_mode varchar(50);
