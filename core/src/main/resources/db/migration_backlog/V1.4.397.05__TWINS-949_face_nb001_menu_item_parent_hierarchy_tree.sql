-- TWINS-949: parent_hierarchy_tree (ltree) for face_nb001_menu_item, mirroring
-- twin_class.head_twin_class_id + head_hierarchy_tree.
-- Goals:
--  1) parent cycles are rejected at write time (BEFORE wrapper raises), so every consumer
--     walking parent/child links (menu item mapper recursion, counter aggregation, future
--     features) is guaranteed loop-free data;
--  2) the tree enables cheap ancestor/descendant queries (ltree <@ / @>) for future use.
-- Tree semantics mirror twin_class.head_hierarchy_tree: labels are uuids with '-' replaced
-- by '_', ordered root .. parent .. self (self is the rightmost label). No GiST index for
-- now: the table is tiny (twin_class left the same indexes commented out, see V1.3.175.01).
-- No delete logic is needed: the parent FK is NO ACTION, so a parent cannot be removed
-- while children exist, and trees of remaining rows are unaffected by row removal.

alter table face_nb001_menu_item
    add column if not exists parent_hierarchy_tree ltree;

-- Validate that placing the row under its (new) parent does not create a cycle.
create or replace function face_nb001_menu_item_parent_cycle_check(new face_nb001_menu_item) returns void
    language plpgsql
as
$$
declare
    parent_tree ltree;
    self_label  text;
begin
    if new.parent_face_nb001_menu_item_id is null then
        return;
    end if;

    if new.parent_face_nb001_menu_item_id = new.id then
        raise exception 'face_nb001_menu_item[%]: an item cannot be parent of itself', new.id;
    end if;

    select m.parent_hierarchy_tree
    into parent_tree
    from face_nb001_menu_item m
    where m.id = new.parent_face_nb001_menu_item_id;

    if parent_tree is null then
        raise exception 'face_nb001_menu_item[%]: parent % has no hierarchy tree', new.id, new.parent_face_nb001_menu_item_id;
    end if;

    self_label := replace(new.id::text, '-', '_');
    if self_label = any (string_to_array(parent_tree::text, '.')) then
        raise exception 'face_nb001_menu_item[%]: cycle detected - the item is already an ancestor of the new parent %', new.id, new.parent_face_nb001_menu_item_id;
    end if;
end;
$$;

-- Compute the row's own tree from the parent's tree. Cycle safety is enforced separately
-- by face_nb001_menu_item_parent_cycle_check, called before this function.
create or replace function face_nb001_menu_item_tree_compute(new face_nb001_menu_item) returns face_nb001_menu_item
    language plpgsql
as
$$
begin
    if new.parent_face_nb001_menu_item_id is null then
        new.parent_hierarchy_tree := replace(new.id::text, '-', '_')::ltree;
    else
        select (m.parent_hierarchy_tree::text || '.' || replace(new.id::text, '-', '_'))::ltree
        into new.parent_hierarchy_tree
        from face_nb001_menu_item m
        where m.id = new.parent_face_nb001_menu_item_id;
    end if;
    return new;
end;
$$;

create or replace function face_nb001_menu_item_before_insert_wrapper() returns trigger
    language plpgsql
as
$$
begin
    perform face_nb001_menu_item_parent_cycle_check(new);
    new := face_nb001_menu_item_tree_compute(new);
    return new;
end;
$$;

create or replace function face_nb001_menu_item_before_update_wrapper() returns trigger
    language plpgsql
as
$$
begin
    if new.parent_face_nb001_menu_item_id is distinct from old.parent_face_nb001_menu_item_id then
        perform face_nb001_menu_item_parent_cycle_check(new);
        new := face_nb001_menu_item_tree_compute(new);
    end if;
    return new;
end;
$$;

-- Rebuild descendants' trees after a reparent. Recursion is safe: cycles cannot exist
-- (rejected by face_nb001_menu_item_parent_cycle_check), depth is bounded by the menu depth.
create or replace function face_nb001_menu_item_descendants_tree_rebuild(parent_item_id uuid) returns void
    language plpgsql
as
$$
declare
    parent_tree ltree;
    child_id    uuid;
begin
    select m.parent_hierarchy_tree
    into parent_tree
    from face_nb001_menu_item m
    where m.id = parent_item_id;

    for child_id in
        select m.id
        from face_nb001_menu_item m
        where m.parent_face_nb001_menu_item_id = parent_item_id
        loop
            update face_nb001_menu_item m
            set parent_hierarchy_tree = (parent_tree::text || '.' || replace(child_id::text, '-', '_'))::ltree
            where m.id = child_id;
            perform face_nb001_menu_item_descendants_tree_rebuild(child_id);
        end loop;
end;
$$;

create or replace function face_nb001_menu_item_after_update_wrapper() returns trigger
    language plpgsql
as
$$
begin
    if new.parent_face_nb001_menu_item_id is distinct from old.parent_face_nb001_menu_item_id then
        perform face_nb001_menu_item_descendants_tree_rebuild(new.id);
    end if;
    return new;
end;
$$;

drop trigger if exists face_nb001_menu_item_before_insert_wrapper_trigger on face_nb001_menu_item;
create trigger face_nb001_menu_item_before_insert_wrapper_trigger
    before insert
    on face_nb001_menu_item
    for each row
    execute function face_nb001_menu_item_before_insert_wrapper();

drop trigger if exists face_nb001_menu_item_before_update_wrapper_trigger on face_nb001_menu_item;
create trigger face_nb001_menu_item_before_update_wrapper_trigger
    before update of parent_face_nb001_menu_item_id
    on face_nb001_menu_item
    for each row
    execute function face_nb001_menu_item_before_update_wrapper();

drop trigger if exists face_nb001_menu_item_after_update_wrapper_trigger on face_nb001_menu_item;
create trigger face_nb001_menu_item_after_update_wrapper_trigger
    after update of parent_face_nb001_menu_item_id
    on face_nb001_menu_item
    for each row
    execute function face_nb001_menu_item_after_update_wrapper();

-- Backfill existing rows. Cycle-safe walk: rows whose parent chain does not reach a root
-- keep a null tree. The column-list triggers above do not fire here (the parent column is
-- not in the SET list), which is intended - the walk computes the same trees.
with recursive walk as (
    select m.id,
           replace(m.id::text, '-', '_') as tree,
           array [m.id]                as seen
    from face_nb001_menu_item m
    where m.parent_face_nb001_menu_item_id is null
    union all
    select c.id,
           w.tree || '.' || replace(c.id::text, '-', '_'),
           w.seen || c.id
    from face_nb001_menu_item c
             join walk w on c.parent_face_nb001_menu_item_id = w.id
    where not (c.id = any (w.seen))
)
update face_nb001_menu_item m
set parent_hierarchy_tree = w.tree::ltree
from walk w
where m.id = w.id;

-- Fail loudly on pre-existing bad data: rows without a tree are cyclic or have a dangling
-- parent and must be fixed manually before this migration can pass.
do
$$
begin
    if exists(select 1 from face_nb001_menu_item where parent_hierarchy_tree is null) then
        raise exception 'face_nb001_menu_item rows unreachable from a root (cycle or dangling parent): %',
            (select string_agg(id::text, ', ')
             from face_nb001_menu_item
             where parent_hierarchy_tree is null);
    end if;
end;
$$;

alter table face_nb001_menu_item
    alter column parent_hierarchy_tree set not null;
