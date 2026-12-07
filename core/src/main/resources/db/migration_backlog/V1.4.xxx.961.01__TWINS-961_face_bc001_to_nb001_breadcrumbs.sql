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
-- plpgsql bodies are NOT rewritten by column renames, so all dependent functions are
-- recreated below with the new column names (bodies taken from their latest migrations).

-- 1. old BC001 config tables (empty everywhere, no data to preserve; child table first)
drop table if exists face_bc001_item;
drop table if exists face_bc001;

-- 2. NB001 breadcrumbs config tables (DDL mirrors the dropped ones, plus the active menu item pointer)
create table if not exists face_nb001_breadcrumbs(
    id                              uuid not null primary key,
    face_id                         uuid not null references face on update cascade on delete cascade,
    twin_pointer_validator_rule_id  uuid references twin_pointer_validator_rule on update cascade on delete restrict,
    name                            varchar,
    active_face_nb001_menu_item_id  uuid references face_nb001_menu_item on update cascade on delete restrict
);

create index if not exists face_nb001_breadcrumbs_face_id_idx
    on face_nb001_breadcrumbs (face_id);

create index if not exists face_nb001_breadcrumbs_twin_pointer_validator_rule_id_idx
    on face_nb001_breadcrumbs (twin_pointer_validator_rule_id);

create index if not exists face_nb001_breadcrumbs_active_face_nb001_menu_item_id_idx
    on face_nb001_breadcrumbs (active_face_nb001_menu_item_id);


create table if not exists face_nb001_breadcrumbs_item(
    id                          uuid not null primary key,
    face_nb001_breadcrumbs_id   uuid not null references face_nb001_breadcrumbs on update cascade on delete cascade,
    "order"                     integer not null,
    twin_pointer_id             uuid not null references twin_pointer on update cascade on delete restrict,
    icon_resource_id            uuid references resource on update cascade on delete restrict,
    label_id                    uuid references i18n on update cascade on delete restrict
);

create index if not exists face_nb001_breadcrumbs_item_face_nb001_breadcrumbs_id_idx
    on face_nb001_breadcrumbs_item (face_nb001_breadcrumbs_id);

create index if not exists face_nb001_breadcrumbs_item_twin_pointer_id_idx
    on face_nb001_breadcrumbs_item (twin_pointer_id);

create index if not exists face_nb001_breadcrumbs_item_icon_resource_id_idx
    on face_nb001_breadcrumbs_item (icon_resource_id);

create index if not exists face_nb001_breadcrumbs_item_label_id_idx
    on face_nb001_breadcrumbs_item (label_id);


-- 3. twin/twin_class columns and their indexes/constraints (guarded renames, idempotent)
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

-- 4. inherited-navbar propagation (was twin_class_update_inherited_bread_crumbs_face_id, V1.3.383.03)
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

-- 5. inherited fields on insert (V1.4.346.01 body with renamed columns)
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

-- 6. after-update wrapper (V1.4.346.01 body with renamed columns/function)
create or replace function twin_class_after_update_wrapper() returns trigger
    language plpgsql
as
$$
BEGIN
    -- fn's if view_permission_id changed
    IF NEW.view_permission_id IS DISTINCT FROM OLD.view_permission_id THEN
        UPDATE twin t SET view_permission_id = NEW.view_permission_id FROM twin_class tc WHERE not t.view_permission_custom and t.twin_class_id = NEW.id;
    END IF;

    -- Update tree if extends_twin_class_id changed
    IF NEW.extends_twin_class_id IS DISTINCT FROM OLD.extends_twin_class_id
        -- we need to update tree only in case if extends_twin_class_id was updated and tree wasn't
        AND NEW.extends_hierarchy_tree IS NOT DISTINCT FROM OLD.extends_hierarchy_tree THEN
        PERFORM hierarchy_twin_class_extends_process_tree_update(old, new, TG_OP);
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

-- 7. extends-hierarchy insert helper (live DB body with renamed columns)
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

-- 8. recalculate helper (live DB body with renamed columns; the temp face switches to NB001,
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

-- 9. dead leftovers of the pre-wrapper trigger era (not referenced by any trigger anymore)
drop function if exists twin_class_update_inherited_bread_crumbs_face_id();
drop function if exists twin_class_update_inherited_bread_crumbs_face_id(twin_class, twin_class);
drop function if exists twin_class_set_inherited_face_on_insert();
drop function if exists twin_class_set_inherited_face_on_insert(twin_class, twin_class);

-- 10. component registry cleanup: BC001 is merged into NB001. Guarded, so a dump that still
-- carries BC001 faces keeps the rows instead of failing the migration.
delete from face_component
where id = 'BC001'
  and not exists (select from face where face_component_id = 'BC001');

delete from face_component_type
where id = 'BREADCRUMBS'
  and not exists (select from face_component where face_component_type_id = 'BREADCRUMBS');
