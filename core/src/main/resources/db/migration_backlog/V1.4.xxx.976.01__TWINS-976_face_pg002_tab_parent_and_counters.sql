-- TWINS-976: nested tabs + counter badges for face_pg002_tab, mirroring face_nb001_menu_item
-- (counter search V1.4.395.01 + counter_aggregate V1.4.400.02 + parent hierarchy tree V1.4.400.03).

-- Counter badge: the badge count is produced by executing the saved twin search referenced here.
alter table face_pg002_tab
    add column if not exists counter_twin_search_id uuid;

alter table face_pg002_tab drop constraint if exists face_pg002_tab_counter_twin_search_id_fk;
alter table face_pg002_tab
    add constraint face_pg002_tab_counter_twin_search_id_fk
        foreign key (counter_twin_search_id) references twin_search on update cascade on delete restrict;

create index if not exists face_pg002_tab_counter_twin_search_id_idx
    on face_pg002_tab (counter_twin_search_id);

-- When a tab has no own counter_twin_search_id but counter_aggregate is true, the badge
-- is computed in code as the sum of direct children counters (no extra search execution).
alter table face_pg002_tab
    add column if not exists counter_aggregate boolean not null default true;

-- Parent link: lets tabs be nested in tabs (children render inside the parent tab).
-- The FK is NO ACTION (default), so a parent tab cannot be removed while children exist.
alter table face_pg002_tab
    add column if not exists parent_face_pg002_tab_id uuid;

alter table face_pg002_tab drop constraint if exists face_pg002_tab_parent_face_pg002_tab_id_fk;
alter table face_pg002_tab
    add constraint face_pg002_tab_parent_face_pg002_tab_id_fk
        foreign key (parent_face_pg002_tab_id) references face_pg002_tab;

create index if not exists face_pg002_tab_parent_face_pg002_tab_id_idx
    on face_pg002_tab (parent_face_pg002_tab_id);

-- Same-page guarantee: a parent tab must belong to the same page variant row (face_pg002_id).
-- The composite FK turns cross-page nesting into a hard DB error for every writer (API, featurer,
-- raw SQL); friendly Java-side validation (save + read) follows up on top of it (TWINS-976 todo).
alter table face_pg002_tab drop constraint if exists face_pg002_tab_id_face_pg002_id_uk;
alter table face_pg002_tab
    add constraint face_pg002_tab_id_face_pg002_id_uk
        unique (id, face_pg002_id);

alter table face_pg002_tab drop constraint if exists face_pg002_tab_parent_face_pg002_tab_id_face_pg002_id_fk;
alter table face_pg002_tab
    add constraint face_pg002_tab_parent_face_pg002_tab_id_face_pg002_id_fk
        foreign key (parent_face_pg002_tab_id, face_pg002_id)
            references face_pg002_tab (id, face_pg002_id);

-- parent_hierarchy_tree (ltree) for face_pg002_tab, mirroring face_nb001_menu_item.
-- Goals (same as V1.4.400.03):
--  1) parent cycles are rejected at write time (BEFORE wrapper raises), so every consumer
--     walking parent/child links (tab mapper recursion, counter aggregation, future
--     features) is guaranteed loop-free data;
--  2) the tree enables cheap ancestor/descendant queries (ltree <@ / @>) for future use.
-- Tree semantics mirror twin_class.head_hierarchy_tree: labels are uuids with '-' replaced
-- by '_', ordered root .. parent .. self (self is the rightmost label). No GiST index for
-- now: the table is tiny. No delete logic is needed: the parent FK is NO ACTION, so a parent
-- cannot be removed while children exist, and trees of remaining rows are unaffected by
-- row removal.

alter table face_pg002_tab
    add column if not exists parent_hierarchy_tree ltree;

-- Compute the row's own tree from the parent's tree, rejecting placements that would create
-- a cycle. The parent's row is read once: it is both validated and used as the tree base.
create or replace function face_pg002_tab_tree_compute(new face_pg002_tab) returns face_pg002_tab
    language plpgsql
as
$$
declare
    parent_tree ltree;
    self_label  text;
begin
    if new.parent_face_pg002_tab_id is null then
        new.parent_hierarchy_tree := replace(new.id::text, '-', '_')::ltree;
        return new;
    end if;

    if new.parent_face_pg002_tab_id = new.id then
        raise exception 'face_pg002_tab[%]: a tab cannot be parent of itself', new.id;
    end if;

    select m.parent_hierarchy_tree
    into parent_tree
    from face_pg002_tab m
    where m.id = new.parent_face_pg002_tab_id;

    if parent_tree is null then
        raise exception 'face_pg002_tab[%]: parent % has no hierarchy tree', new.id, new.parent_face_pg002_tab_id;
    end if;

    self_label := replace(new.id::text, '-', '_');
    if self_label = any (string_to_array(parent_tree::text, '.')) then
        raise exception 'face_pg002_tab[%]: cycle detected - the tab is already an ancestor of the new parent %', new.id, new.parent_face_pg002_tab_id;
    end if;

    new.parent_hierarchy_tree := (parent_tree::text || '.' || self_label)::ltree;
    return new;
end;
$$;

create or replace function face_pg002_tab_before_insert_wrapper() returns trigger
    language plpgsql
as
$$
begin
    new := face_pg002_tab_tree_compute(new);
    return new;
end;
$$;

create or replace function face_pg002_tab_before_update_wrapper() returns trigger
    language plpgsql
as
$$
begin
    if new.parent_face_pg002_tab_id is distinct from old.parent_face_pg002_tab_id then
        new := face_pg002_tab_tree_compute(new);
    end if;
    return new;
end;
$$;

-- Rebuild descendants' trees after a reparent. Recursion is safe: cycles cannot exist
-- (rejected by face_pg002_tab_tree_compute), depth is bounded by the tab nesting depth.
create or replace function face_pg002_tab_descendants_tree_rebuild(parent_tab_id uuid) returns void
    language plpgsql
as
$$
declare
    parent_tree ltree;
    child_id    uuid;
begin
    select m.parent_hierarchy_tree
    into parent_tree
    from face_pg002_tab m
    where m.id = parent_tab_id;

    for child_id in
        select m.id
        from face_pg002_tab m
        where m.parent_face_pg002_tab_id = parent_tab_id
        loop
            update face_pg002_tab m
            set parent_hierarchy_tree = (parent_tree::text || '.' || replace(child_id::text, '-', '_'))::ltree
            where m.id = child_id;
            perform face_pg002_tab_descendants_tree_rebuild(child_id);
        end loop;
end;
$$;

create or replace function face_pg002_tab_after_update_wrapper() returns trigger
    language plpgsql
as
$$
begin
    if new.parent_face_pg002_tab_id is distinct from old.parent_face_pg002_tab_id then
        perform face_pg002_tab_descendants_tree_rebuild(new.id);
    end if;
    return new;
end;
$$;

drop trigger if exists face_pg002_tab_before_insert_wrapper_trigger on face_pg002_tab;
create trigger face_pg002_tab_before_insert_wrapper_trigger
    before insert
    on face_pg002_tab
    for each row
    execute function face_pg002_tab_before_insert_wrapper();

drop trigger if exists face_pg002_tab_before_update_wrapper_trigger on face_pg002_tab;
create trigger face_pg002_tab_before_update_wrapper_trigger
    before update of parent_face_pg002_tab_id
    on face_pg002_tab
    for each row
    execute function face_pg002_tab_before_update_wrapper();

drop trigger if exists face_pg002_tab_after_update_wrapper_trigger on face_pg002_tab;
create trigger face_pg002_tab_after_update_wrapper_trigger
    after update of parent_face_pg002_tab_id
    on face_pg002_tab
    for each row
    execute function face_pg002_tab_after_update_wrapper();

-- Backfill existing rows. All existing tabs have a null parent, so every row becomes its own
-- root label; the cycle-safe walk is kept anyway to mirror face_nb001_menu_item. The
-- column-list triggers above do not fire here (the parent column is not in the SET list),
-- which is intended - the walk computes the same trees.
with recursive walk as (
    select m.id,
           replace(m.id::text, '-', '_') as tree,
           array [m.id]                as seen
    from face_pg002_tab m
    where m.parent_face_pg002_tab_id is null
    union all
    select c.id,
           w.tree || '.' || replace(c.id::text, '-', '_'),
           w.seen || c.id
    from face_pg002_tab c
             join walk w on c.parent_face_pg002_tab_id = w.id
    where not (c.id = any (w.seen))
)
update face_pg002_tab m
set parent_hierarchy_tree = w.tree::ltree
from walk w
where m.id = w.id;

-- Fail loudly on pre-existing bad data: rows without a tree are cyclic or have a dangling
-- parent and must be fixed manually before this migration can pass.
do
$$
begin
    if exists(select 1 from face_pg002_tab where parent_hierarchy_tree is null) then
        raise exception 'face_pg002_tab rows unreachable from a root (cycle or dangling parent): %',
            (select string_agg(id::text, ', ')
             from face_pg002_tab
             where parent_hierarchy_tree is null);
    end if;
end;
$$;

alter table face_pg002_tab
    alter column parent_hierarchy_tree set not null;
