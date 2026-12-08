-- TWINS-961: merge the BC001 breadcrumbs component into NB001 navbar.
-- The standalone BC001 face component is removed. Its config tables are empty on every
-- environment (the FE never used BC001), so instead of data-preserving renames the old
-- tables are simply dropped and the NB001 child tables are created from scratch:
--   face_bc001      -> face_nb001_breadcrumbs        (config variants, one per rule set)
--   face_bc001_item -> face_nb001_breadcrumbs_item   (breadcrumb trail items)
-- A breadcrumbs variant can now point at the navbar menu item it belongs to
-- (active_face_nb001_menu_item_id) - an intra-component FK, so face components stay isolated.
-- twin/twin_class bread_crumbs_face_id columns are renamed to navbar_face_id (same fallback
-- chain: twin -> twin_class -> inherited -> domain.navbar_face_id).
-- face_nb001 itself is restructured to the common variant layout (own id PK + face_id FK +
-- twin_pointer_validator_rule_id), so the navbar config is resolved through the same variant
-- machinery as PG001/PG002/TC001. Existing rows keep their data and get generated ids.
-- Menu items follow the breadcrumbs: face_nb001_menu_item.face_id becomes face_nb001_id
-- pointing at the concrete variant row, so each navbar variant owns its own menu tree.
-- Also fixes a long-standing gap: moving a twin_class subtree to another extends-parent left
-- inherited_*_face_id pointing at the old chain - the after-update wrapper now recalculates
-- inherited page/navbar faces for the moved subtree (recalculate_inherited_faces_for_subtree).
-- plpgsql bodies are NOT rewritten by column renames, so all dependent functions are
-- recreated below with the new column names (bodies taken from their latest migrations).

-- 1. old BC001 config tables (empty everywhere, no data to preserve; child table first)
-- safety guard: fail loudly instead of silently dropping config data if any environment still
-- holds BC001 rows (the rollback of a drop is a restore, not a migration)
do $$
begin
    if to_regclass('face_bc001') is not null and exists (select 1 from face_bc001) then
        raise exception 'TWINS-961: face_bc001 is not empty - migrate or clean the BC001 config data before dropping';
    end if;
    if to_regclass('face_bc001_item') is not null and exists (select 1 from face_bc001_item) then
        raise exception 'TWINS-961: face_bc001_item is not empty - migrate or clean the BC001 config data before dropping';
    end if;
end $$;
drop table if exists face_bc001_item;
drop table if exists face_bc001;

-- 2. face_nb001 variant restructure: own id PK + twin_pointer_validator_rule_id, like every
-- other face config table (face_pg001, face_pg002, face_tc001, ...). The legacy PK on face_id
-- is swapped for a plain indexed FK; existing rows get generated ids and keep their data.
-- Must run before the breadcrumbs tables below: their FK points at face_nb001(id).
alter table face_nb001 add column if not exists id uuid;
alter table face_nb001 add column if not exists twin_pointer_validator_rule_id uuid references twin_pointer_validator_rule on update cascade on delete restrict;

update face_nb001 set id = uuid_generate_v4() where id is null;

alter table face_nb001 alter column id set not null;

do $$
declare
    pk record;
    face_id_attnum int;
    id_attnum int;
begin
    select attnum into face_id_attnum from pg_attribute where attrelid = 'face_nb001'::regclass and attname = 'face_id' and not attisdropped;
    select attnum into id_attnum from pg_attribute where attrelid = 'face_nb001'::regclass and attname = 'id' and not attisdropped;
    -- drop the legacy PK on face_id (whatever its name survived previous renames)
    for pk in select conname, conkey from pg_constraint where conrelid = 'face_nb001'::regclass and contype = 'p' loop
        if face_id_attnum = any(pk.conkey) and id_attnum != any(pk.conkey) then
            execute format('alter table face_nb001 drop constraint %I', pk.conname);
        end if;
    end loop;
    -- add the new PK on id if it is not there yet (name it conventionally)
    if not exists (select from pg_constraint where conrelid = 'face_nb001'::regclass and contype = 'p' and id_attnum = any(conkey)) then
        alter table face_nb001 add primary key (id);
    end if;
end $$;

create index if not exists face_nb001_face_id_idx
    on face_nb001 (face_id);

create index if not exists face_nb001_twin_pointer_validator_rule_id_idx
    on face_nb001 (twin_pointer_validator_rule_id);


-- 3. NB001 breadcrumbs config tables: children of the concrete face_nb001 variant row
-- (face_nb001_id), not of the generic face. A breadcrumbs variant points at the navbar menu
-- item it belongs to (active_face_nb001_menu_item_id) - an intra-component FK.
create table if not exists face_nb001_breadcrumbs(
    id                              uuid not null primary key,
    face_nb001_id                   uuid not null references face_nb001 on update cascade on delete cascade,
    twin_pointer_validator_rule_id  uuid references twin_pointer_validator_rule on update cascade on delete restrict,
    name                            varchar,
    active_face_nb001_menu_item_id  uuid references face_nb001_menu_item on update cascade on delete restrict
);

create index if not exists face_nb001_breadcrumbs_face_nb001_id_idx
    on face_nb001_breadcrumbs (face_nb001_id);

create index if not exists face_nb001_breadcrumbs_twin_pointer_validator_rule_id_idx
    on face_nb001_breadcrumbs (twin_pointer_validator_rule_id);

create index if not exists face_nb001_breadcrumbs_active_face_nb001_menu_item_id_idx
    on face_nb001_breadcrumbs (active_face_nb001_menu_item_id);


create table if not exists face_nb001_breadcrumbs_item(
    id                              uuid not null primary key,
    face_nb001_breadcrumbs_id       uuid not null references face_nb001_breadcrumbs on update cascade on delete cascade,
    twin_pointer_validator_rule_id  uuid references twin_pointer_validator_rule on update cascade on delete restrict,
    "order"                         integer not null,
    target_twin_pointer_id          uuid not null references twin_pointer on update cascade on delete restrict,
    icon_resource_id                uuid references resource on update cascade on delete restrict,
    label_id                        uuid references i18n on update cascade on delete restrict
);

alter table face_nb001_breadcrumbs_item
    add column if not exists twin_pointer_validator_rule_id uuid references twin_pointer_validator_rule on update cascade on delete restrict;

-- for databases where an earlier revision of this backlog migration already created the
-- navigation pointer column under its old name: it is the twin the user navigates to on
-- click, hence the target_twin_pointer_id naming (in line with the face widget family)
do $$ begin
    if exists (select 1 from information_schema.columns
               where table_name = 'face_nb001_breadcrumbs_item' and column_name = 'twin_pointer_id')
       and not exists (select 1 from information_schema.columns
               where table_name = 'face_nb001_breadcrumbs_item' and column_name = 'target_twin_pointer_id') then
        alter table face_nb001_breadcrumbs_item rename column twin_pointer_id to target_twin_pointer_id;
        alter index if exists face_nb001_breadcrumbs_item_twin_pointer_id_idx
            rename to face_nb001_breadcrumbs_item_target_twin_pointer_id_idx;
        if exists (select 1 from pg_constraint where conrelid = 'face_nb001_breadcrumbs_item'::regclass
                   and conname = 'face_nb001_breadcrumbs_item_twin_pointer_id_fkey') then
            alter table face_nb001_breadcrumbs_item
                rename constraint face_nb001_breadcrumbs_item_twin_pointer_id_fkey
                to face_nb001_breadcrumbs_item_target_twin_pointer_id_fkey;
        end if;
    end if;
end $$;

create index if not exists face_nb001_breadcrumbs_item_twin_pointer_validator_rule_id_idx
    on face_nb001_breadcrumbs_item (twin_pointer_validator_rule_id);

create index if not exists face_nb001_breadcrumbs_item_face_nb001_breadcrumbs_id_idx
    on face_nb001_breadcrumbs_item (face_nb001_breadcrumbs_id);

create index if not exists face_nb001_breadcrumbs_item_target_twin_pointer_id_idx
    on face_nb001_breadcrumbs_item (target_twin_pointer_id);

create index if not exists face_nb001_breadcrumbs_item_icon_resource_id_idx
    on face_nb001_breadcrumbs_item (icon_resource_id);

create index if not exists face_nb001_breadcrumbs_item_label_id_idx
    on face_nb001_breadcrumbs_item (label_id);


-- 4. face_nb001_menu_item: also a child of the concrete variant row. The legacy face_id column
-- (FK -> face) is renamed and re-pointed at face_nb001(id), like the breadcrumbs above. Until
-- this migration face_nb001 was 1:1 with the face (PK on face_id, dropped in section 2 within
-- the same transaction), so at this point every face has exactly one config row and the
-- backfill below is deterministic. Items whose face has no face_nb001 row are dead config
-- (never rendered) - they are deleted before the FK is enforced.
do $$
declare
    fk record;
    face_id_attnum int;
begin
    if exists (select from information_schema.columns cl
               where cl.table_schema = current_schema() and cl.table_name = 'face_nb001_menu_item' and cl.column_name = 'face_id')
       and not exists (select from information_schema.columns cl
               where cl.table_schema = current_schema() and cl.table_name = 'face_nb001_menu_item' and cl.column_name = 'face_nb001_id') then
        select attnum into face_id_attnum from pg_attribute
         where attrelid = 'face_nb001_menu_item'::regclass and attname = 'face_id' and not attisdropped;
        -- drop the legacy FK to face(id) (whatever its name survived previous renames)
        for fk in select conname from pg_constraint
                  where conrelid = 'face_nb001_menu_item'::regclass and contype = 'f' and face_id_attnum = any(conkey) loop
            execute format('alter table face_nb001_menu_item drop constraint %I', fk.conname);
        end loop;
        execute 'alter table face_nb001_menu_item rename column face_id to face_nb001_id';
    end if;
end $$;

-- backfill: the renamed column still holds face ids, map them onto the owning variant row
update face_nb001_menu_item mi
set face_nb001_id = n.id
from face_nb001 n
where n.face_id = mi.face_nb001_id;

delete from face_nb001_menu_item mi
where not exists (select 1 from face_nb001 n where n.id = mi.face_nb001_id);

alter table face_nb001_menu_item alter column face_nb001_id set not null;

do $$
begin
    if not exists (select 1 from pg_constraint c
                   where c.conrelid = 'face_nb001_menu_item'::regclass and c.contype = 'f'
                     and c.confrelid = 'face_nb001'::regclass) then
        alter table face_nb001_menu_item
            add constraint face_nb001_menu_item_face_nb001_id_fk
            foreign key (face_nb001_id) references face_nb001 on update cascade on delete cascade;
    end if;
end $$;

-- FK index: whatever index covered the column under its legacy name followed the column rename;
-- drop it and recreate under the canonical name (name-agnostic: names differ across environments)
do $$
declare
    idx record;
begin
    for idx in select indexname, indexdef from pg_indexes
               where schemaname = current_schema() and tablename = 'face_nb001_menu_item' loop
        if idx.indexdef ilike '%(face_nb001_id)%' and idx.indexname <> 'face_nb001_menu_item_face_nb001_id_idx' then
            execute format('drop index %I', idx.indexname);
        end if;
    end loop;
end $$;

create index if not exists face_nb001_menu_item_face_nb001_id_idx
    on face_nb001_menu_item (face_nb001_id);

-- menu items become first-class variant entities (per-item visibility inside the resolved navbar
-- variant), mirroring face_nb001_breadcrumbs
alter table face_nb001_menu_item
    add column if not exists twin_pointer_validator_rule_id uuid references twin_pointer_validator_rule on update cascade on delete restrict;

create index if not exists face_nb001_menu_item_twin_pointer_validator_rule_id_idx
    on face_nb001_menu_item (twin_pointer_validator_rule_id);


-- 5. twin/twin_class columns and their indexes/constraints (guarded renames, idempotent)
do $$
declare
    m record;
    r record;
begin
    for m in select * from (values
        ('twin', 'bread_crumbs_face_id', 'navbar_face_id'),
        ('twin_class', 'bread_crumbs_face_id', 'navbar_face_id'),
        ('twin_class', 'inherited_bread_crumbs_face_id', 'inherited_navbar_face_id'),
        ('twin_class', 'inherited_bread_crumbs_twin_class_id', 'inherited_navbar_twin_class_id')
    ) as t(tbl, old_col, new_col) loop
        if exists (select from information_schema.columns cl
                   where cl.table_schema = current_schema() and cl.table_name = m.tbl and cl.column_name = m.old_col) then
            execute format('alter table %I rename column %I to %I', m.tbl, m.old_col, m.new_col);
        end if;
    end loop;

    -- postgres does not rename indexes/constraints together with the column
    for r in select indexname from pg_indexes
             where schemaname = current_schema() and indexname like '%bread_crumbs%' loop
        execute format('alter index %I rename to %I', r.indexname, replace(r.indexname, 'bread_crumbs', 'navbar'));
    end loop;
    for r in select t.relname as tablename, c.conname from pg_constraint c
             join pg_class t on t.oid = c.conrelid
             join pg_namespace n on n.oid = t.relnamespace
             where n.nspname = current_schema() and c.conname like '%bread_crumbs%' loop
        execute format('alter table %I rename constraint %I to %I', r.tablename, r.conname, replace(r.conname, 'bread_crumbs', 'navbar'));
    end loop;
end $$;

-- 6. inherited-navbar propagation (was twin_class_update_inherited_bread_crumbs_face_id, V1.3.383.03)
create or replace function twin_class_update_inherited_navbar_face_id(
    old twin_class,
    new twin_class
) returns void
    language plpgsql
as
$$
begin
    if new.navbar_face_id is null then
        update twin_class
        set inherited_navbar_face_id       = old.inherited_navbar_face_id,
            inherited_navbar_twin_class_id = old.inherited_navbar_twin_class_id
        where inherited_navbar_twin_class_id = old.id
          and id != new.id
          and extends_hierarchy_tree <@ old.extends_hierarchy_tree;

    elsif old.navbar_face_id is null then
        update twin_class
        set inherited_navbar_face_id       = new.navbar_face_id,
            inherited_navbar_twin_class_id = new.id
        where ((inherited_navbar_twin_class_id = old.inherited_navbar_twin_class_id) or
               (old.inherited_navbar_twin_class_id is null and inherited_navbar_twin_class_id is null))
          and id != new.id
          and extends_hierarchy_tree <@ old.extends_hierarchy_tree;

    else
        update twin_class
        set inherited_navbar_face_id = new.navbar_face_id
        where inherited_navbar_twin_class_id = old.id
          and id != new.id;
    end if;
end;
$$;

-- 7. inherited fields on insert (V1.4.346.01 body with renamed columns)
create or replace function twin_class_set_inherited_fields_on_insert(new twin_class) returns twin_class
    language plpgsql
as
$$
declare
    parent_id                                       uuid;
    parent_navbar_face_id                           uuid;
    parent_page_face_id                             uuid;
    parent_marker_data_list_id                      uuid;
    parent_tag_data_list_id                         uuid;
    parent_flavor_data_list_id                      uuid;
    parent_inherited_marker_data_list_id            uuid;
    parent_inherited_marker_data_list_twin_class_id uuid;
    parent_inherited_tag_data_list_id               uuid;
    parent_inherited_tag_data_list_twin_class_id    uuid;
    parent_inherited_flavor_data_list_id            uuid;
    parent_inherited_flavor_data_list_twin_class_id uuid;
    parent_inherited_navbar_face_id                 uuid;
    parent_inherited_navbar_twin_class_id           uuid;
    parent_inherited_page_face_id                   uuid;
    parent_inherited_page_twin_class_id             uuid;
begin
    select id,
           navbar_face_id,
           page_face_id,
           marker_data_list_id,
           tag_data_list_id,
           flavor_data_list_id,
           inherited_navbar_face_id,
           inherited_navbar_twin_class_id,
           inherited_page_face_id,
           inherited_page_twin_class_id,
           inherited_marker_data_list_id,
           inherited_marker_data_list_twin_class_id,
           inherited_tag_data_list_id,
           inherited_tag_data_list_twin_class_id,
           inherited_flavor_data_list_id,
           inherited_flavor_data_list_twin_class_id
    into
        parent_id,
        parent_navbar_face_id,
        parent_page_face_id,
        parent_marker_data_list_id,
        parent_tag_data_list_id,
        parent_flavor_data_list_id,
        parent_inherited_navbar_face_id,
        parent_inherited_navbar_twin_class_id,
        parent_inherited_page_face_id,
        parent_inherited_page_twin_class_id,
        parent_inherited_marker_data_list_id,
        parent_inherited_marker_data_list_twin_class_id,
        parent_inherited_tag_data_list_id,
        parent_inherited_tag_data_list_twin_class_id,
        parent_inherited_flavor_data_list_id,
        parent_inherited_flavor_data_list_twin_class_id
    from twin_class
    where id = new.extends_twin_class_id;

    if parent_navbar_face_id is not null then
        new.inherited_navbar_face_id := parent_navbar_face_id;
        new.inherited_navbar_twin_class_id := parent_id;
    else
        new.inherited_navbar_face_id := parent_inherited_navbar_face_id;
        new.inherited_navbar_twin_class_id := parent_inherited_navbar_twin_class_id;
    end if;

    if parent_page_face_id is not null then
        new.inherited_page_face_id := parent_page_face_id;
        new.inherited_page_twin_class_id := parent_id;
    else
        new.inherited_page_face_id := parent_inherited_page_face_id;
        new.inherited_page_twin_class_id := parent_inherited_page_twin_class_id;
    end if;

    if parent_marker_data_list_id is not null then
        new.inherited_marker_data_list_id := parent_marker_data_list_id;
        new.inherited_marker_data_list_twin_class_id := parent_id;
    else
        new.inherited_marker_data_list_id := parent_inherited_marker_data_list_id;
        new.inherited_marker_data_list_twin_class_id := parent_inherited_marker_data_list_twin_class_id;
    end if;

    if parent_tag_data_list_id is not null then
        new.inherited_tag_data_list_id := parent_tag_data_list_id;
        new.inherited_tag_data_list_twin_class_id := parent_id;
    else
        new.inherited_tag_data_list_id := parent_inherited_tag_data_list_id;
        new.inherited_tag_data_list_twin_class_id := parent_inherited_tag_data_list_twin_class_id;
    end if;

    if parent_flavor_data_list_id is not null then
        new.inherited_flavor_data_list_id := parent_flavor_data_list_id;
        new.inherited_flavor_data_list_twin_class_id := parent_id;
    else
        new.inherited_flavor_data_list_id := parent_inherited_flavor_data_list_id;
        new.inherited_flavor_data_list_twin_class_id := parent_inherited_flavor_data_list_twin_class_id;
    end if;

    return new;
end;
$$;

-- 8. after-update wrapper (V1.4.346.01 body with renamed columns/function)
create or replace function twin_class_after_update_wrapper() returns trigger
    language plpgsql
as
$$
BEGIN
    -- fn's if view_permission_id changed
    IF NEW.view_permission_id IS DISTINCT FROM OLD.view_permission_id THEN
        UPDATE twin t SET view_permission_id = NEW.view_permission_id FROM twin_class tc WHERE not t.view_permission_custom and t.twin_class_id = NEW.id;
    END IF;

    -- Update tree if extends_twin_class_id changed, then recompute the inherited faces of the
    -- whole moved subtree (the old chain is no longer the ancestry: inherited page/navbar would
    -- keep pointing at the previous hierarchy without this)
    IF NEW.extends_twin_class_id IS DISTINCT FROM OLD.extends_twin_class_id THEN
        -- we need to update tree only in case if extends_twin_class_id was updated and tree wasn't
        IF NEW.extends_hierarchy_tree IS NOT DISTINCT FROM OLD.extends_hierarchy_tree THEN
            PERFORM hierarchy_twin_class_extends_process_tree_update(old, new, TG_OP);
        END IF;
        PERFORM recalculate_inherited_faces_for_subtree(new.id);
    END IF;

    -- Update tree and has_segments if head_twin_class_id changed
    IF NEW.head_twin_class_id IS DISTINCT FROM OLD.head_twin_class_id THEN
        PERFORM hierarchy_twin_class_head_process_tree_update(old, new, TG_OP);
        PERFORM twin_class_has_segments_check(old.head_twin_class_id);
        PERFORM twin_class_has_segments_check(new.head_twin_class_id);
    END IF;

    -- Update has_segments if segment changed
    IF NEW.segment IS DISTINCT FROM OLD.segment THEN
        PERFORM twin_class_has_segments_check(new.head_twin_class_id);
    END IF;

    -- Recalculate hierarchy if schema space fields changed
    IF (NEW.permission_schema_space IS DISTINCT FROM OLD.permission_schema_space)
        OR (NEW.twinflow_schema_space IS DISTINCT FROM OLD.twinflow_schema_space)
        OR (NEW.twin_class_schema_space IS DISTINCT FROM OLD.twin_class_schema_space)
        OR (NEW.alias_space IS DISTINCT FROM OLD.alias_space) THEN
        PERFORM twin_class_hierarchy_recalculate(old, new);
    END IF;

    -- Auto update permissions if key changed
    IF NEW.key IS DISTINCT FROM OLD.key THEN
        PERFORM permissions_autoupdate_on_twin_class_update(old, new);
    END IF;

    -- Update inherited navbar_face_id if changed
    IF NEW.navbar_face_id IS DISTINCT FROM OLD.navbar_face_id THEN
        PERFORM twin_class_update_inherited_navbar_face_id(old, new);
    END IF;

    -- Update inherited page_face_id if changed
    IF NEW.page_face_id IS DISTINCT FROM OLD.page_face_id THEN
        PERFORM twin_class_update_inherited_page_face_id(old, new);
    END IF;

    -- Update inherited marker_data_list_id id if changed
    IF NEW.marker_data_list_id IS DISTINCT FROM OLD.marker_data_list_id THEN
        PERFORM twin_class_update_inherited_marker_data_list(old, new);
    END IF;

    -- Update inherited tag_data_list_id id if changed
    IF NEW.tag_data_list_id IS DISTINCT FROM OLD.tag_data_list_id THEN
        PERFORM twin_class_update_inherited_tag_data_list(old, new);
    END IF;

    -- Update inherited flavor_data_list_id id if changed
    IF NEW.flavor_data_list_id IS DISTINCT FROM OLD.flavor_data_list_id THEN
        PERFORM twin_class_update_inherited_flavor_data_list(old, new);
    END IF;

    -- Update direct children counters if parent references changed
    IF NEW.extends_twin_class_id IS DISTINCT FROM OLD.extends_twin_class_id THEN
        -- Update old parent's counter
        IF OLD.extends_twin_class_id IS NOT NULL THEN
            PERFORM update_direct_children_counters(OLD.extends_twin_class_id, 'extends');
        END IF;

        -- Update new parent's counter
        IF NEW.extends_twin_class_id IS NOT NULL THEN
            PERFORM update_direct_children_counters(NEW.extends_twin_class_id, 'extends');
        END IF;
    END IF;

    IF NEW.head_twin_class_id IS DISTINCT FROM OLD.head_twin_class_id THEN
        -- Update old parent's counter
        IF OLD.head_twin_class_id IS NOT NULL THEN
            PERFORM update_direct_children_counters(OLD.head_twin_class_id, 'head');
        END IF;

        -- Update new parent's counter
        IF NEW.head_twin_class_id IS NOT NULL THEN
            PERFORM update_direct_children_counters(NEW.head_twin_class_id, 'head');
        END IF;
    END IF;

    RETURN NEW;
END;
$$;

-- 9. extends-hierarchy insert helper (live DB body with renamed columns)
create or replace function twin_class_update_extends_hierarchy_tree(old twin_class, new twin_class)
    returns twin_class
    language plpgsql
as
$$
declare
    parent twin_class%rowtype;
begin
    new.extends_twin_class_id := replace(subpath(new.extends_hierarchy_tree, -2, 1)::text, '_', '-')::uuid;

    select *
    into parent
    from twin_class
    where id = new.extends_twin_class_id;

    if parent.page_face_id is not null then
        new.inherited_page_face_id := parent.page_face_id;
        new.inherited_page_twin_class_id := parent.id;
    else
        new.inherited_page_face_id := parent.inherited_page_face_id;
        new.inherited_page_twin_class_id := parent.inherited_page_twin_class_id;
    end if;

    if parent.navbar_face_id is not null then
        new.inherited_navbar_face_id := parent.navbar_face_id;
        new.inherited_navbar_twin_class_id := parent.id;
    else
        new.inherited_navbar_face_id := parent.inherited_navbar_face_id;
        new.inherited_navbar_twin_class_id := parent.inherited_navbar_twin_class_id;
    end if;

    return new;
end;
$$;

-- 10. recalculate helper (live DB body with renamed columns; the temp face switches to NB001,
-- BC001 is gone from face_component)
create or replace function recalculate_inherited_fields(selected_domain_id uuid)
    returns void
    language plpgsql
as
$$
begin
    insert into face (id, domain_id, face_component_id, name, description, created_at, created_by_user_id)
    values ('657db1d7-f996-448a-afc6-77586aa556ce', null, 'NB001', 'RECALCULATE FUNC FACE', 'face only to use in recalculate function', now(), '00000000-0000-0000-0000-000000000000')
    on conflict do nothing;

    create temp table face_data as
    select id, page_face_id
    from twin_class
    where page_face_id is not null and domain_id=selected_domain_id;

    create temp table nb_data as
    select id, navbar_face_id
    from twin_class
    where navbar_face_id is not null and domain_id=selected_domain_id;

    update twin_class
    set page_face_id = '657db1d7-f996-448a-afc6-77586aa556ce'
    where page_face_id is not null and domain_id=selected_domain_id;

    update twin_class
    set navbar_face_id = '657db1d7-f996-448a-afc6-77586aa556ce'
    where navbar_face_id is not null and domain_id=selected_domain_id;

    update twin_class t
    set inherited_page_twin_class_id = parent.id
    from (select distinct on (child.id) child.id as child_id, parent.id
          from twin_class child
                   left join twin_class parent on (
              child.extends_hierarchy_tree <@ parent.extends_hierarchy_tree
                  and parent.id != child.id
                  and parent.page_face_id is not null
              )
          order by child.id, nlevel(parent.extends_hierarchy_tree) desc) parent
    where t.id = parent.child_id
      and (t.inherited_page_twin_class_id is distinct from parent.id) and domain_id=selected_domain_id;

    update twin_class t
    set inherited_navbar_twin_class_id = parent.id
    from (select distinct on (child.id) child.id as child_id, parent.id
          from twin_class child
                   left join twin_class parent on (
              child.extends_hierarchy_tree <@ parent.extends_hierarchy_tree
                  and parent.id != child.id
                  and parent.navbar_face_id is not null
              )
          order by child.id, nlevel(parent.extends_hierarchy_tree) desc) parent
    where t.id = parent.child_id
      and (t.inherited_navbar_twin_class_id is distinct from parent.id) and domain_id=selected_domain_id;

    update twin_class tc
    set page_face_id = fd.page_face_id
    from face_data fd
    where tc.id = fd.id and domain_id=selected_domain_id;

    update twin_class
    set inherited_page_face_id = null
    where inherited_page_twin_class_id is null and domain_id=selected_domain_id;

    update twin_class tc
    set navbar_face_id = fd.navbar_face_id
    from nb_data fd
    where tc.id = fd.id and domain_id=selected_domain_id;

    update twin_class
    set inherited_navbar_face_id = null
    where inherited_navbar_twin_class_id is null and domain_id=selected_domain_id;

    drop table if exists face_data;
    drop table if exists nb_data;
    delete from face where id='657db1d7-f996-448a-afc6-77586aa556ce';
end;
$$;

-- 10b. move-aware recompute of the inherited page/navbar faces for a twin_class subtree.
-- Called by twin_class_after_update_wrapper when extends_twin_class_id changes: the whole
-- subtree changes its ancestry, so every inherited_* pair is re-derived directly from the
-- invariant (nearest extends-ancestor with its own face set; null when there is none).
-- Plain UPDATEs, no trigger dance: the wrapper does not react to inherited_* changes, so
-- this cannot recurse.
create or replace function recalculate_inherited_faces_for_subtree(selected_twin_class_id uuid)
    returns void
    language plpgsql
as
$$
declare
    selected_tree ltree;
begin
    select extends_hierarchy_tree into selected_tree from twin_class where id = selected_twin_class_id;
    if selected_tree is null then
        return;
    end if;

    update twin_class t
    set inherited_page_twin_class_id = src.parent_id,
        inherited_page_face_id       = src.parent_face_id
    from (
        select c.id as child_id, p.id as parent_id, p.page_face_id as parent_face_id
        from twin_class c
                 left join lateral (
                     select pp.id, pp.page_face_id
                     from twin_class pp
                     where c.extends_hierarchy_tree <@ pp.extends_hierarchy_tree
                       and pp.id != c.id
                       and pp.page_face_id is not null
                     order by nlevel(pp.extends_hierarchy_tree) desc
                     limit 1
                 ) p on true
        where c.extends_hierarchy_tree <@ selected_tree
    ) src
    where t.id = src.child_id
      and (t.inherited_page_twin_class_id is distinct from src.parent_id
           or t.inherited_page_face_id is distinct from src.parent_face_id);

    update twin_class t
    set inherited_navbar_twin_class_id = src.parent_id,
        inherited_navbar_face_id       = src.parent_face_id
    from (
        select c.id as child_id, p.id as parent_id, p.navbar_face_id as parent_face_id
        from twin_class c
                 left join lateral (
                     select pp.id, pp.navbar_face_id
                     from twin_class pp
                     where c.extends_hierarchy_tree <@ pp.extends_hierarchy_tree
                       and pp.id != c.id
                       and pp.navbar_face_id is not null
                     order by nlevel(pp.extends_hierarchy_tree) desc
                     limit 1
                 ) p on true
        where c.extends_hierarchy_tree <@ selected_tree
    ) src
    where t.id = src.child_id
      and (t.inherited_navbar_twin_class_id is distinct from src.parent_id
           or t.inherited_navbar_face_id is distinct from src.parent_face_id);
end;
$$;

-- 11. dead leftovers of the pre-wrapper trigger era (not referenced by any trigger anymore)
drop function if exists twin_class_update_inherited_bread_crumbs_face_id();
drop function if exists twin_class_update_inherited_bread_crumbs_face_id(twin_class, twin_class);
drop function if exists twin_class_set_inherited_face_on_insert();
drop function if exists twin_class_set_inherited_face_on_insert(twin_class, twin_class);

-- 12. component registry cleanup: BC001 is merged into NB001. Guarded, so a dump that still
-- carries BC001 faces keeps the rows instead of failing the migration.
delete from face_component
where id = 'BC001'
  and not exists (select from face where face_component_id = 'BC001');

delete from face_component_type
where id = 'BREADCRUMBS'
  and not exists (select from face_component where face_component_type_id = 'BREADCRUMBS');
