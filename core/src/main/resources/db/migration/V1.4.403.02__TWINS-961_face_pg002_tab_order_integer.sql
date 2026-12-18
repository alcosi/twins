-- TWINS-961: face_pg002_tab."order" smallint -> integer, the type every other ordered face config
-- uses (face_nb001_menu_item, face_wt001_*, face_wt011_*, ...). Values fit, no data change.
alter table face_pg002_tab alter column "order" type integer;
