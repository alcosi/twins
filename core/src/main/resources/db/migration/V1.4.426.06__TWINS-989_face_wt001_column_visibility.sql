-- TWINS-989: face_wt001_column.visibility replaces the show_by_default boolean flag with one 3-value field,
-- so that a pinned column cannot be configured as hidden:
--   SHOW — the column is visible before the user changes the column set (former show_by_default = true)
--   HIDE — the column is hidden until the user turns it on (former show_by_default = false)
--   PIN  — the column is visible (counts as SHOW) and stays visible to the client during horizontal
--          scrolling of the table
-- The deprecated showByDefault DTO field is derived on mapping: true when SHOW or PIN, false when HIDE.

alter table face_wt001_column
    add if not exists visibility varchar not null default 'HIDE';

update face_wt001_column
set visibility = case when show_by_default then 'SHOW' else 'HIDE' end;

alter table face_wt001_column
    drop column if exists show_by_default;
