-- TWINS-981: PG002 page-level widgets rendered above the tabs.
-- face_pg002_widget used to hold the widgets of a tab (face_pg002_tab_id NOT NULL). It is split in two:
--   face_pg002_tab_widget - widgets rendered inside a tab. A copy of the old face_pg002_widget
--                           (columns, constraints); all existing rows are moved here as is;
--   face_pg002_widget     - cleared, loses the tab link and now holds only the page-level widgets
--                           rendered above the tabs. They belong to the page variant row
--                           (face_pg002_id), the same way as tabs do.
-- Re-runnable: the data move is guarded by the presence of the old face_pg002_tab_id column.

-- 1. tab widgets: same columns and constraints as the old face_pg002_widget
create table if not exists face_pg002_tab_widget
(
    id                             uuid not null
        primary key,
    face_pg002_tab_id              uuid not null
        constraint face_pg002_tab_widget_face_pg002_tab_id_fk
            references face_pg002_tab
            on update cascade on delete cascade,
    twin_pointer_validator_rule_id uuid
        constraint face_pg002_tab_widget_twin_pointer_validator_rule_id_fk
            references twin_pointer_validator_rule
            on update cascade on delete restrict,
    widget_face_id                 uuid not null
        constraint face_pg002_tab_widget_widget_face_id_fk
            references face
            on update cascade on delete cascade,
    active                         boolean default true not null,
    style_classes                  varchar(255)
);

create index if not exists face_pg002_tab_widget_face_pg002_tab_id_idx
    on face_pg002_tab_widget (face_pg002_tab_id);

create index if not exists face_pg002_tab_widget_twin_pointer_validator_rule_id_idx
    on face_pg002_tab_widget (twin_pointer_validator_rule_id);

create index if not exists face_pg002_tab_widget_widget_face_id_idx
    on face_pg002_tab_widget (widget_face_id);

-- 2. move the tab widgets, then clear the old table. The body is planned only when the check is
-- true, so on a re-run (the tab column is already dropped) nothing is copied or cleared again.
do
$$
    begin
        if exists (select 1
                   from information_schema.columns
                   where table_schema = current_schema()
                     and table_name = 'face_pg002_widget'
                     and column_name = 'face_pg002_tab_id') then
            insert into face_pg002_tab_widget (id, face_pg002_tab_id, twin_pointer_validator_rule_id, widget_face_id, active, style_classes)
            select w.id,
                   w.face_pg002_tab_id,
                   w.twin_pointer_validator_rule_id,
                   w.widget_face_id,
                   w.active,
                   w.style_classes
            from face_pg002_widget w
            on conflict do nothing;

            truncate table face_pg002_widget;
        end if;
    end
$$;

-- 3. the tab link is gone (its FK and index are dropped together with the column)
alter table face_pg002_widget
    drop column if exists face_pg002_tab_id;

-- 4. page-level widgets belong to the page variant row, like tabs do.
-- The table is empty here (cleared above), so NOT NULL needs no backfill.
alter table face_pg002_widget
    add column if not exists face_pg002_id uuid;

alter table face_pg002_widget
    alter column face_pg002_id set not null;

alter table face_pg002_widget drop constraint if exists face_pg002_widget_face_pg002_id_fk;
alter table face_pg002_widget
    add constraint face_pg002_widget_face_pg002_id_fk
        foreign key (face_pg002_id) references face_pg002 on update cascade on delete cascade;

create index if not exists face_pg002_widget_face_pg002_id_idx
    on face_pg002_widget (face_pg002_id);
