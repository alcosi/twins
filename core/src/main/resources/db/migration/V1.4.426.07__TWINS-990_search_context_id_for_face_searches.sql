-- TWINS-990: a configured search context for every face config search.
--
-- Part 1: rename face_wt001.context_id to search_context_id (was to be TWINS-991, folded in here).
-- The column is the reference way the *SearchParams companions are filled (the §6 convention of
-- docs/architecture/twinfaces_core_architecture.md): the widget points at a configured search context,
-- ContextService.collectContextsForTwin collects the named values and the backend puts them into the
-- widget's searchParams. Introduced by TWINS-940 (V1.4.389.02) as context_id; the new name says what the
-- column selects. Re-runnable: guarded by the presence of the old column (and the absence of the new one).
--
-- Part 2: a *_search_context_id companion for every other face config column that points at a configured
-- search. FaceSearchContextService collects the named values for the current request twin and merges them
-- OVER the row's own default params (the context wins on key conflicts; a null context keeps the default
-- behavior). face_wt001.search_context_id is the reference.
--
-- Covered rows and the searches their contexts feed:
--   face_wt006.twin_class_field_search_id        -> the field search of the widget (rendered fields + re-send)
--   face_wt008.twin_comment_search_id            -> the comment search (over the pointed twin restriction)
--   face_wt010.twin_class_search_id              -> the twin class search
--   face_tc001_option.twin_class_search_id       -> the class search of the create option
--   face_tc001_option.twin_class_field_search_id -> the class field search of the create option
--   face_wt001_create_form_field.search_id       -> the dropdown search of the field (searchParams companion)
--   face_wt001_filter_form_field.search_id       -> the dropdown search of the filter field (same)
--   face_nb001_menu_item.counter_twin_search_id  -> the counter badge search (counted with the collected params)
--   face_pg002_tab.counter_twin_search_id        -> the counter badge search (same)
-- face_wt012 gets its two context columns in its own not-yet-released migration (V1.4.xxx.988.01).
--
-- All columns are optional; context deletion only detaches the referencing row (set null), like face_wt001.

-- 1. face_wt001: context_id -> search_context_id
do
$$
    begin
        if exists (select 1
                   from information_schema.columns
                   where table_schema = current_schema()
                     and table_name = 'face_wt001'
                     and column_name = 'context_id')
           and not exists (select 1
                           from information_schema.columns
                           where table_schema = current_schema()
                             and table_name = 'face_wt001'
                             and column_name = 'search_context_id') then
            alter table face_wt001
                rename column context_id to search_context_id;

            alter table face_wt001
                rename constraint face_wt001_context_id_fk to face_wt001_search_context_id_fk;

            alter index if exists idx_face_wt001_context_id
                rename to idx_face_wt001_search_context_id;
        end if;
    end
$$;

-- 2. the companion columns
alter table face_wt006
    add column if not exists twin_class_field_search_context_id uuid
        constraint face_wt006_twin_class_field_search_context_id_fk
            references context
            on update cascade on delete set null;

create index if not exists idx_face_wt006_twin_class_field_search_context_id
    on face_wt006 (twin_class_field_search_context_id);

alter table face_wt008
    add column if not exists twin_comment_search_context_id uuid
        constraint face_wt008_twin_comment_search_context_id_fk
            references context
            on update cascade on delete set null;

create index if not exists idx_face_wt008_twin_comment_search_context_id
    on face_wt008 (twin_comment_search_context_id);

alter table face_wt010
    add column if not exists twin_class_search_context_id uuid
        constraint face_wt010_twin_class_search_context_id_fk
            references context
            on update cascade on delete set null;

create index if not exists idx_face_wt010_twin_class_search_context_id
    on face_wt010 (twin_class_search_context_id);

alter table face_tc001_option
    add column if not exists twin_class_search_context_id uuid
        constraint face_tc001_option_twin_class_search_context_id_fk
            references context
            on update cascade on delete set null;

alter table face_tc001_option
    add column if not exists twin_class_field_search_context_id uuid
        constraint face_tc001_option_twin_class_field_search_context_id_fk
            references context
            on update cascade on delete set null;

create index if not exists idx_face_tc001_option_twin_class_search_context_id
    on face_tc001_option (twin_class_search_context_id);

create index if not exists idx_face_tc001_option_twin_class_field_search_context_id
    on face_tc001_option (twin_class_field_search_context_id);

alter table face_wt001_create_form_field
    add column if not exists search_context_id uuid
        constraint face_wt001_create_form_field_search_context_id_fk
            references context
            on update cascade on delete set null;

create index if not exists idx_face_wt001_create_form_field_search_context_id
    on face_wt001_create_form_field (search_context_id);

alter table face_wt001_filter_form_field
    add column if not exists search_context_id uuid
        constraint face_wt001_filter_form_field_search_context_id_fk
            references context
            on update cascade on delete set null;

create index if not exists idx_face_wt001_filter_form_field_search_context_id
    on face_wt001_filter_form_field (search_context_id);

alter table face_nb001_menu_item
    add column if not exists counter_twin_search_context_id uuid
        constraint face_nb001_menu_item_counter_twin_search_context_id_fk
            references context
            on update cascade on delete set null;

create index if not exists idx_face_nb001_menu_item_counter_twin_search_context_id
    on face_nb001_menu_item (counter_twin_search_context_id);

alter table face_pg002_tab
    add column if not exists counter_twin_search_context_id uuid
        constraint face_pg002_tab_counter_twin_search_context_id_fk
            references context
            on update cascade on delete set null;

create index if not exists idx_face_pg002_tab_counter_twin_search_context_id
    on face_pg002_tab (counter_twin_search_context_id);
