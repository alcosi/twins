-- TWINS-978: default view mode for the WT001 table widget. The frontend uses it to render
-- the requested view (table / card / pie chart) immediately, without extra user clicks.
-- Values mirror FaceWT001Entity.DefaultViewMode (Hibernate EnumType.STRING). Plain varchar,
-- house style of enum columns in face tables (face_wt003.level); no dictionary table and no
-- CHECK constraint - the enum mapping in Java is the single writer validator.
alter table face_wt001
    add column if not exists default_view_mode varchar not null default 'TABLE';
