-- Face WT001: optional group-by field set.
--
-- Adds face_wt001.group_by_twin_class_field_search_id — a reference to a configured twin-class-field
-- search (same mechanism as face_tc001_option.twin_class_field_search_id) selecting the fields that
-- the FE table may group its rows by. The column is optional: when null, grouping is not available
-- for the widget.
--
-- The REST contract resolves the reference differently per face mode:
--   - DETAILED: the search is executed at config fetch time (with the request twin params) and the
--     DTO carries the resolved groupByTwinClassFieldIds list;
--   - MANAGED: the raw groupByTwinClassFieldSearchId is exposed instead, so the admin UI can
--     reconfigure the search.
--
-- ON DELETE RESTRICT matches the existing face_* -> twin_class_field_search references
-- (face_tc001_option, face_tw004): the search is a named, potentially shared config entity, so
-- deleting it while a widget references it is blocked instead of silently breaking the widget config.

alter table face_wt001
    add column if not exists group_by_twin_class_field_search_id uuid
        constraint face_wt001_group_by_twin_class_field_search_id_fk
            references twin_class_field_search
            on update cascade on delete restrict;

create index if not exists idx_face_wt001_group_by_twin_class_field_search_id
    on face_wt001 (group_by_twin_class_field_search_id);
