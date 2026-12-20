-- TWINS-975: chain creation of twins from a WT001 create form, bound to the FIELD.
--
-- face_wt001_create_form.chain_face_wt001_create_form_field_id: the field this form is the chain create form of
-- (the "+ create" affordance on the field); null => a top-level create form of the widget. The FE sends the twin
-- created through the chain form as the value of exactly this field, so no client-side matching of a form to a
-- field is needed. A chain, not a tree: one form per field; the chain continues through a field of the chain form
-- itself. The binding is only correct when the field points to a twin (works by a link) of the chain form's twin
-- class - enforced by the future admin CRUD validation (the plan, section 4).
--
-- The binding lives ON THE FORM (not on the field), so ALL forms of a widget - the top-level forms and the chain
-- forms alike - load in one query: the top-level list is simply the rows with a null chain field, and the chain
-- form of a field is found among the already loaded forms (no per-field query, no field-mapper-to-form-mapper
-- dependency - the field -> form direction of the previous revision created a constructor cycle between the two
-- mappers, see the history note below).
--
-- History note: (1) the first implementation mirrored face_nb001_menu_item (parent_face_wt001_create_form_id on
-- the form + children nesting); the reference was wrong for this feature - the chain belongs to the field.
-- (2) The second revision put chain_face_wt001_create_form_id on the field; it was never applied outside scratch
-- copies. Both shapes are dropped below (guarded for re-runs and scratch copies).
--
-- The FK is NO ACTION (the face_nb001_menu_item parent example): a field cannot be deleted while a form is
-- chained to it; deleting the whole widget still cascades (NO ACTION is checked at the end of the statement).
--
-- The partial unique index restores the "one form per field" guarantee: with the binding on the field (the
-- previous revision) it was structural (a single column on the field row); on the form side two rows could point
-- at the same field and the chain form of a field would be ambiguous.
--
-- Same-widget rule: the chain form and the form owning the chained field must belong to the same widget
-- (face_wt001_id) - the render path finds the chain form among the forms of the widget loaded in one query, a
-- cross-widget binding would be silently dropped there, so it is rejected at write time instead.
--
-- Cycle protection: the chain graph (form -> its fields -> the forms chained to them -> ...) must stay loop-free,
-- otherwise the mapper recursion does not terminate. A BEFORE wrapper rejects an edge that would close a cycle:
-- a recursive CTE walks the chain graph DOWN from the new form and fails when it reaches the form that owns the
-- chained field (a form chained to a field of its own is caught by the same walk - the start row). UNION (not
-- UNION ALL) deduplicates visited forms, so the walk terminates even on pre-existing cyclic data. The advisory
-- lock serializes concurrent chain writes: two racing edges can otherwise pass their walks on stale MVCC
-- snapshots and commit a cycle (the same window exists in the face_nb001_menu_item trigger of V1.4.400.03 - see
-- the review follow-up).
-- Index and trigger naming follow the face_nb001_menu_item example (V1.4.400.03).

-- remove the superseded form-level chain objects (guarded for re-runs and scratch copies)
drop trigger if exists face_wt001_create_form_parent_cycle_guard_trigger on face_wt001_create_form;
drop function if exists face_wt001_create_form_parent_cycle_guard();
alter table face_wt001_create_form drop constraint if exists face_wt001_create_form_parent_face_wt001_create_form_id_fk;
drop index if exists idx_face_wt001_create_form_parent_face_wt001_create_form_id;
alter table face_wt001_create_form drop column if exists parent_face_wt001_create_form_id;

-- remove the superseded field-level chain objects (the second revision, scratch copies only)
drop trigger if exists face_wt001_create_form_field_before_insert_wrapper on face_wt001_create_form_field;
drop trigger if exists face_wt001_create_form_field_before_update_wrapper on face_wt001_create_form_field;
drop function if exists face_wt001_create_form_field_chain_cycle_guard();
alter table face_wt001_create_form_field drop constraint if exists face_wt001_create_form_field_chain_face_wt001_create_form_fk;
drop index if exists idx_face_wt001_create_form_field_chain_form_id;
alter table face_wt001_create_form_field drop column if exists chain_face_wt001_create_form_id;

alter table face_wt001_create_form
    add column if not exists chain_face_wt001_create_form_field_id uuid;

DO $$
    BEGIN
        IF NOT EXISTS (SELECT FROM information_schema.table_constraints
                       WHERE constraint_name = 'face_wt001_create_form_chain_face_wt001_create_form_field_fk'
                         AND table_name = 'face_wt001_create_form') THEN
            EXECUTE 'ALTER TABLE face_wt001_create_form
                ADD CONSTRAINT face_wt001_create_form_chain_face_wt001_create_form_field_fk
                FOREIGN KEY (chain_face_wt001_create_form_field_id)
                REFERENCES face_wt001_create_form_field(id)';
        END IF;
    END $$;

create index if not exists idx_face_wt001_create_form_chain_field_id
    on face_wt001_create_form (chain_face_wt001_create_form_field_id);

create unique index if not exists face_wt001_create_form_chain_field_uindex
    on face_wt001_create_form (chain_face_wt001_create_form_field_id)
    where chain_face_wt001_create_form_field_id is not null;

create or replace function face_wt001_create_form_chain_cycle_guard(new_form face_wt001_create_form)
    returns face_wt001_create_form
    language plpgsql
as
$$
declare
    owner_form_id      uuid;
    owner_face_wt001_id uuid;
begin
    if new_form.chain_face_wt001_create_form_field_id is null then
        return new_form;
    end if;

    -- the form that owns the chained field (always present: the FK guarantees the field exists)
    select ff.face_wt001_create_form_id, f.face_wt001_id
    into owner_form_id, owner_face_wt001_id
    from face_wt001_create_form_field ff
             join face_wt001_create_form f on f.id = ff.face_wt001_create_form_id
    where ff.id = new_form.chain_face_wt001_create_form_field_id;

    if owner_face_wt001_id is distinct from new_form.face_wt001_id then
        raise exception 'face_wt001_create_form[%]: the chain field % belongs to a form of widget %, not of widget %',
            new_form.id, new_form.chain_face_wt001_create_form_field_id, owner_face_wt001_id, new_form.face_wt001_id;
    end if;

    -- serialize chain writes: concurrent edges would otherwise both walk stale snapshots and close a cycle
    perform pg_advisory_xact_lock(hashtext('face_wt001_create_form:chain'));
    -- walk the chain graph down from the new form; reaching the form that owns the chained field (or the new
    -- form itself, when it chains into its own field) means the edge closes a cycle. UNION deduplicates the
    -- visited forms, so the walk terminates even on pre-existing cyclic data.
    if exists (
        with recursive walk(form_id) as (
            select new_form.id
            union
            select f.id
            from face_wt001_create_form f
                     join face_wt001_create_form_field ff on ff.id = f.chain_face_wt001_create_form_field_id
                     join walk w on ff.face_wt001_create_form_id = w.form_id
        )
        select 1 from walk where form_id = owner_form_id
    ) then
        raise exception 'face_wt001_create_form[%]: cycle detected - form % is already reachable through the chain field %',
            new_form.id, owner_form_id, new_form.chain_face_wt001_create_form_field_id;
    end if;
    return new_form;
end;
$$;

create or replace function face_wt001_create_form_before_insert_wrapper() returns trigger
    language plpgsql
as
$$
begin
    new := face_wt001_create_form_chain_cycle_guard(new);
    return new;
end;
$$;

create or replace function face_wt001_create_form_before_update_wrapper() returns trigger
    language plpgsql
as
$$
begin
    if new.chain_face_wt001_create_form_field_id is distinct from old.chain_face_wt001_create_form_field_id then
        new := face_wt001_create_form_chain_cycle_guard(new);
    end if;
    return new;
end;
$$;

drop trigger if exists face_wt001_create_form_before_insert_wrapper_trigger on face_wt001_create_form;
create trigger face_wt001_create_form_before_insert_wrapper_trigger
    before insert
    on face_wt001_create_form
    for each row
    execute function face_wt001_create_form_before_insert_wrapper();

drop trigger if exists face_wt001_create_form_before_update_wrapper_trigger on face_wt001_create_form;
create trigger face_wt001_create_form_before_update_wrapper_trigger
    before update of chain_face_wt001_create_form_field_id
    on face_wt001_create_form
    for each row
    execute function face_wt001_create_form_before_update_wrapper();
