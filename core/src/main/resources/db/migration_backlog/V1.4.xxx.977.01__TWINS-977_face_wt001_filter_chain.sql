-- TWINS-977: cascading filters for face_wt001_filter. A cascade is a CHAIN, not a tree
-- (unlike face_nb001_menu_item / face_pg002_tab nesting): each filter narrows the dropdown
-- options of exactly one parent filter, so a parent may have at most ONE nested filter.
-- E.g. in a task table the "project" filter offers projects, and a child filter on the
-- project class ("status = active") narrows that list. Nesting is only correct when the
-- parent filter's twin_class_field points to a twin via a link (FieldTyperLink) - enforced
-- in Java on save (FaceWT001FilterService.validateEntity); here we enforce the structural
-- guarantees.

-- Parent link: a filter narrows the dropdown of its parent filter.
-- The FK is NO ACTION (default), so a parent filter cannot be removed while a child exists.
alter table face_wt001_filter
    add column if not exists parent_face_wt001_filter_id uuid;

alter table face_wt001_filter drop constraint if exists face_wt001_filter_parent_face_wt001_filter_id_fk;
alter table face_wt001_filter
    add constraint face_wt001_filter_parent_face_wt001_filter_id_fk
        foreign key (parent_face_wt001_filter_id) references face_wt001_filter;

-- Chain guarantee: at most one child per parent. Unique on the parent column (NULLs are
-- distinct, so root filters are unlimited); the implicit unique index also serves the
-- find-by-parent lookups, so no extra plain index is created.
alter table face_wt001_filter drop constraint if exists face_wt001_filter_parent_face_wt001_filter_id_uk;
alter table face_wt001_filter
    add constraint face_wt001_filter_parent_face_wt001_filter_id_uk
        unique (parent_face_wt001_filter_id);

-- Same-widget guarantee: a parent filter must belong to the same widget variant row
-- (face_wt001_id). The composite FK turns cross-widget nesting into a hard DB error for every
-- writer (API, featurer, raw SQL); friendly Java-side validation (save) follows up on top of it.
alter table face_wt001_filter drop constraint if exists face_wt001_filter_id_face_wt001_id_uk;
alter table face_wt001_filter
    add constraint face_wt001_filter_id_face_wt001_id_uk
        unique (id, face_wt001_id);

alter table face_wt001_filter drop constraint if exists face_wt001_filter_parent_face_wt001_filter_id_face_wt001_id_fk;
alter table face_wt001_filter
    add constraint face_wt001_filter_parent_face_wt001_filter_id_face_wt001_id_fk
        foreign key (parent_face_wt001_filter_id, face_wt001_id)
            references face_wt001_filter (id, face_wt001_id);

-- parent_hierarchy_tree (ltree) for face_wt001_filter, mirroring face_nb001_menu_item
-- (a chain is a path, so the tree machinery applies as is).
-- Goals (same as V1.4.400.03):
--  1) parent cycles are rejected at write time (BEFORE wrapper raises), so every consumer
--     walking parent/child links (filter mapper chain walk, future features) is guaranteed
--     loop-free data;
--  2) the tree enables cheap ancestor/descendant queries (ltree <@ / @>) for future use.
-- Tree semantics mirror twin_class.head_hierarchy_tree: labels are uuids with '-' replaced
-- by '_', ordered root .. parent .. self (self is the rightmost label). No GiST index for
-- now: the table is tiny. No delete logic is needed: the parent FK is NO ACTION, so a parent
-- cannot be removed while a child exists, and trees of remaining rows are unaffected by
-- row removal.

alter table face_wt001_filter
    add column if not exists parent_hierarchy_tree ltree;

-- Compute the row's own tree from the parent's tree, rejecting placements that would create
-- a cycle. The parent's row is read once: it is both validated and used as the tree base.
create or replace function face_wt001_filter_tree_compute(new face_wt001_filter) returns face_wt001_filter
    language plpgsql
as
$$
declare
    parent_tree ltree;
    self_label  text;
begin
    if new.parent_face_wt001_filter_id is null then
        new.parent_hierarchy_tree := replace(new.id::text, '-', '_')::ltree;
        return new;
    end if;

    if new.parent_face_wt001_filter_id = new.id then
        raise exception 'face_wt001_filter[%]: a filter cannot be parent of itself', new.id;
    end if;

    select m.parent_hierarchy_tree
    into parent_tree
    from face_wt001_filter m
    where m.id = new.parent_face_wt001_filter_id;

    if parent_tree is null then
        raise exception 'face_wt001_filter[%]: parent % has no hierarchy tree', new.id, new.parent_face_wt001_filter_id;
    end if;

    self_label := replace(new.id::text, '-', '_');
    if self_label = any (string_to_array(parent_tree::text, '.')) then
        raise exception 'face_wt001_filter[%]: cycle detected - the filter is already an ancestor of the new parent %', new.id, new.parent_face_wt001_filter_id;
    end if;

    new.parent_hierarchy_tree := (parent_tree::text || '.' || self_label)::ltree;
    return new;
end;
$$;

create or replace function face_wt001_filter_before_insert_wrapper() returns trigger
    language plpgsql
as
$$
begin
    new := face_wt001_filter_tree_compute(new);
    return new;
end;
$$;

create or replace function face_wt001_filter_before_update_wrapper() returns trigger
    language plpgsql
as
$$
begin
    if new.parent_face_wt001_filter_id is distinct from old.parent_face_wt001_filter_id then
        new := face_wt001_filter_tree_compute(new);
    end if;
    return new;
end;
$$;

-- Rebuild descendants' trees after a reparent. Recursion is safe: cycles cannot exist
-- (rejected by face_wt001_filter_tree_compute), depth is bounded by the filter nesting depth.
create or replace function face_wt001_filter_descendants_tree_rebuild(parent_filter_id uuid) returns void
    language plpgsql
as
$$
declare
    parent_tree ltree;
    child_id    uuid;
begin
    select m.parent_hierarchy_tree
    into parent_tree
    from face_wt001_filter m
    where m.id = parent_filter_id;

    for child_id in
        select m.id
        from face_wt001_filter m
        where m.parent_face_wt001_filter_id = parent_filter_id
        loop
            update face_wt001_filter m
            set parent_hierarchy_tree = (parent_tree::text || '.' || replace(child_id::text, '-', '_'))::ltree
            where m.id = child_id;
            perform face_wt001_filter_descendants_tree_rebuild(child_id);
        end loop;
end;
$$;

create or replace function face_wt001_filter_after_update_wrapper() returns trigger
    language plpgsql
as
$$
begin
    if new.parent_face_wt001_filter_id is distinct from old.parent_face_wt001_filter_id then
        perform face_wt001_filter_descendants_tree_rebuild(new.id);
    end if;
    return new;
end;
$$;

drop trigger if exists face_wt001_filter_before_insert_wrapper_trigger on face_wt001_filter;
create trigger face_wt001_filter_before_insert_wrapper_trigger
    before insert
    on face_wt001_filter
    for each row
    execute function face_wt001_filter_before_insert_wrapper();

drop trigger if exists face_wt001_filter_before_update_wrapper_trigger on face_wt001_filter;
create trigger face_wt001_filter_before_update_wrapper_trigger
    before update of parent_face_wt001_filter_id
    on face_wt001_filter
    for each row
    execute function face_wt001_filter_before_update_wrapper();

drop trigger if exists face_wt001_filter_after_update_wrapper_trigger on face_wt001_filter;
create trigger face_wt001_filter_after_update_wrapper_trigger
    after update of parent_face_wt001_filter_id
    on face_wt001_filter
    for each row
    execute function face_wt001_filter_after_update_wrapper();

-- Backfill existing rows. All existing filters have a null parent, so every row becomes its own
-- root label; the cycle-safe walk is kept anyway to mirror face_nb001_menu_item. The
-- column-list triggers above do not fire here (the parent column is not in the SET list),
-- which is intended - the walk computes the same trees.
with recursive walk as (
    select m.id,
           replace(m.id::text, '-', '_') as tree,
           array [m.id]                as seen
    from face_wt001_filter m
    where m.parent_face_wt001_filter_id is null
    union all
    select c.id,
           w.tree || '.' || replace(c.id::text, '-', '_'),
           w.seen || c.id
    from face_wt001_filter c
             join walk w on c.parent_face_wt001_filter_id = w.id
    where not (c.id = any (w.seen))
)
update face_wt001_filter m
set parent_hierarchy_tree = w.tree::ltree
from walk w
where m.id = w.id;

-- Fail loudly on pre-existing bad data: rows without a tree are cyclic or have a dangling
-- parent and must be fixed manually before this migration can pass.
do
$$
begin
    if exists(select 1 from face_wt001_filter where parent_hierarchy_tree is null) then
        raise exception 'face_wt001_filter rows unreachable from a root (cycle or dangling parent): %',
            (select string_agg(id::text, ', ')
             from face_wt001_filter
             where parent_hierarchy_tree is null);
    end if;
end;
$$;

alter table face_wt001_filter
    alter column parent_hierarchy_tree set not null;
