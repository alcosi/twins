-- TWINS-979: ops-level kill switch for nested face config rows. Every child table of a face
-- widget/page config (menu items, breadcrumbs, tabs, widgets, columns, filters, groupings,
-- buttons, options, form structure rows, ...) gets an `active` flag: flipping it to false
-- removes the row from the API output without deleting it, so an element can be disabled
-- quickly and re-enabled later. The read path filters `active = true` at the DB level,
-- following the face_pg002_widget precedent (TWINS-429). Root face tables (face_nb001,
-- face_pg001, face_pg002, face_wt001, ...) and the dictionary tables (face_pg002_layout,
-- face_component, face_component_type) are out of scope.
-- face_pg001_widget, face_pg002_tab, face_pg002_widget and face_wt007_button (ex
-- face_tw005_button) already have the column.

alter table face_nb001_breadcrumbs      add column if not exists active boolean default true not null;
alter table face_nb001_breadcrumbs_item add column if not exists active boolean default true not null;
alter table face_nb001_menu_item        add column if not exists active boolean default true not null;
alter table face_tc001_option           add column if not exists active boolean default true not null;
alter table face_wt001_column           add column if not exists active boolean default true not null;
alter table face_wt001_create_form      add column if not exists active boolean default true not null;
alter table face_wt001_create_form_field add column if not exists active boolean default true not null;
alter table face_wt001_filter           add column if not exists active boolean default true not null;
alter table face_wt001_grouping         add column if not exists active boolean default true not null;
alter table face_wt002_button           add column if not exists active boolean default true not null;
alter table face_wt005_accordion_item   add column if not exists active boolean default true not null;
alter table face_wt009_action           add column if not exists active boolean default true not null;
alter table face_wt011_column           add column if not exists active boolean default true not null;
alter table face_wt011_field            add column if not exists active boolean default true not null;
alter table face_wt011_row              add column if not exists active boolean default true not null;
alter table face_wt011_section          add column if not exists active boolean default true not null;
