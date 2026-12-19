-- TWINS-975: cascade creation of twins from a WT001 create form
-- (face_wt001_create_form.parent_face_wt001_create_form_id, the face_nb001_menu_item.parent_face_nb001_menu_item_id
-- example, the same direction: a nested form points up to the form it is opened from).
--
-- A cascade create form references the parent form it is opened from: the form mapper nests it into the
-- parent form's DTO as a child (the menu item children pattern), so the FE can offer creating the twin
-- inline (e.g. the user creates a task, the needed project is missing -> create the project right from
-- the child form of the task form, then send it as the value of the task field pointing to it). The
-- nesting is only correct for a twin class field of the PARENT form's class that points to a twin of the
-- child form's twin class (works by a link): the FE matches the child form by its twin class and sends
-- the created twin as the value of that field.
--
-- The FK is NO ACTION (the face_nb001_menu_item example): a parent form cannot be deleted while children
-- reference it; deleting the whole widget still cascades (NO ACTION is checked at the end of the
-- statement).
--
-- Cycle protection: unlike TWINS-959 (ltree parent_hierarchy_tree), no ancestor/descendant queries are
-- needed here, so a walk-based BEFORE trigger suffices - it gives the same guarantee the recursive
-- mapper needs (loop-free parent chains). The trigger walks up from the new parent and rejects the write
-- when it meets the row itself; the FK keeps the chain free of dangling hops, so existing data is
-- acyclic by induction.

alter table face_wt001_create_form
    add column if not exists parent_face_wt001_create_form_id uuid;

DO $$
    BEGIN
        IF NOT EXISTS (SELECT FROM information_schema.table_constraints
                       WHERE constraint_name = 'face_wt001_create_form_parent_face_wt001_create_form_id_fk'
                         AND table_name = 'face_wt001_create_form') THEN
            EXECUTE 'ALTER TABLE face_wt001_create_form
                ADD CONSTRAINT face_wt001_create_form_parent_face_wt001_create_form_id_fk
                FOREIGN KEY (parent_face_wt001_create_form_id)
                REFERENCES face_wt001_create_form(id)';
        END IF;
    END $$;

create index if not exists idx_face_wt001_create_form_parent_face_wt001_create_form_id
    on face_wt001_create_form (parent_face_wt001_create_form_id);

create or replace function face_wt001_create_form_parent_cycle_guard() returns trigger
    language plpgsql
as
$$
declare
    cur     uuid;
    next_id uuid;
begin
    if new.parent_face_wt001_create_form_id is null then
        return new;
    end if;
    if new.parent_face_wt001_create_form_id = new.id then
        raise exception 'face_wt001_create_form[%]: a form cannot be parent of itself', new.id;
    end if;
    cur := new.parent_face_wt001_create_form_id;
    loop
        if cur = new.id then
            raise exception 'face_wt001_create_form[%]: cycle detected - the form is already an ancestor of the new parent %', new.id, new.parent_face_wt001_create_form_id;
        end if;
        select f.parent_face_wt001_create_form_id
        into next_id
        from face_wt001_create_form f
        where f.id = cur;
        exit when next_id is null;
        cur := next_id;
    end loop;
    return new;
end;
$$;

drop trigger if exists face_wt001_create_form_parent_cycle_guard_trigger on face_wt001_create_form;
create trigger face_wt001_create_form_parent_cycle_guard_trigger
    before insert or update of parent_face_wt001_create_form_id
    on face_wt001_create_form
    for each row
    execute function face_wt001_create_form_parent_cycle_guard();
