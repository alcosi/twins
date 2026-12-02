-- TWINS-949: aggregated counter badge for navbar menu items.
-- When an item has no own counter_twin_search_id but counter_aggregate is true, the badge
-- is computed in code as the sum of direct children counters (no extra search execution).

alter table face_nb001_menu_item
    add column if not exists counter_aggregate boolean not null default false;
