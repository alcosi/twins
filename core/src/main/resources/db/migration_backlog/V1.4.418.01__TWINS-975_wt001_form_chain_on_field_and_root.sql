-- Face WT001: chain bindings move onto the FIELD, `root` flag on the forms (TWINS-975).
--
-- Before: the binding lived on the form - face_wt001_create_form.chain_face_wt001_create_form_field_id and
-- face_wt001_filter_form.chain_face_wt001_filter_form_field_id named the field the form was the chain form of,
-- and a form was a top-level one when that column was null. One form per field (partial unique index), no
-- reuse of a form inside the widget, and the binding one level away from the field it belongs to.
--
-- After - one column per binding, all on the field:
--   face_wt001_create_form_field.chain_face_wt001_create_form_id  - the chain create form of the field (the
--       "+ create" affordance): the twin created through it is sent as the value of exactly this field
--   face_wt001_create_form_field.chain_face_wt001_filter_form_id  - the filter form narrowing the dropdown
--       options of the create form field
--   face_wt001_filter_form_field.chain_face_wt001_filter_form_id  - the filter form narrowing the dropdown
--       options of the filter form field
--   face_wt001_create_form.root / face_wt001_filter_form.root     - the form is listed among the top-level forms
--       of the widget. Independent of the bindings: one form can be a root and the chain form of any number of
--       fields at the same time.
--
-- Chain FKs are NO ACTION: a form cannot be deleted while a field is chained to it; deleting the whole widget
-- still cascades (NO ACTION is checked at the end of the statement).
--
-- Same-widget rule and cycle protection move to the field tables (the wrapper triggers below). Same-widget: the
-- chain form must belong to the same widget as the form owning the field - the render takes the chain form
-- from the forms of the widget loaded in one query, a cross-widget binding would be silently dropped there.
-- Cycle protection: the chain graph (form -> its fields -> the forms chained to them -> ...) must stay loop-free,
-- otherwise the config resolution does not terminate. The walk starts at the chain form and follows the fields
-- down; reaching the form that owns the field (or the chain form itself, when a field chains into its own form)
-- closes a cycle. UNION (not UNION ALL) deduplicates the visited forms, so the walk terminates even on
-- pre-existing cyclic data. The advisory lock serializes concurrent chain writes: two racing edges can
-- otherwise pass their walks on stale MVCC snapshots and commit a cycle. The update triggers fire on a change
-- of the owner form as well: moving a field that carries a live binding into another form can close a cycle.
-- The create form field -> filter form binding needs no cycle guard: the fields of a filter form chain to
-- filter forms only, nothing leads back to a create form.
--
-- Data: the existing bindings are copied onto their fields; the former chain forms get root = false, which is
-- what they were (never listed at the top level). The old columns, indexes and triggers are dropped. The data
-- part is guarded on the old columns, so the file can be re-run as a whole.
--
-- Trigger naming follows the face_nb001_menu_item example (V1.4.400.03).

alter table face_wt001_create_form
    add column if not exists root boolean default true not null;

alter table face_wt001_filter_form
    add column if not exists root boolean default true not null;

alter table face_wt001_create_form_field
    add column if not exists chain_face_wt001_create_form_id uuid
        constraint face_wt001_create_form_field_chain_face_wt001_create_form_id_fk
            references face_wt001_create_form (id);

alter table face_wt001_create_form_field
    add column if not exists chain_face_wt001_filter_form_id uuid
        constraint face_wt001_create_form_field_chain_face_wt001_filter_form_id_fk
            references face_wt001_filter_form (id);

create index if not exists idx_face_wt001_create_form_field_chain_create_form_id
    on face_wt001_create_form_field (chain_face_wt001_create_form_id);

create index if not exists idx_face_wt001_create_form_field_chain_filter_form_id
    on face_wt001_create_form_field (chain_face_wt001_filter_form_id);

alter table face_wt001_filter_form_field
    add column if not exists chain_face_wt001_filter_form_id uuid
        constraint face_wt001_filter_form_field_chain_face_wt001_filter_form_id_fk
            references face_wt001_filter_form (id);

create index if not exists idx_face_wt001_filter_form_field_chain_filter_form_id
    on face_wt001_filter_form_field (chain_face_wt001_filter_form_id);

-- create forms: move the bindings onto the fields, then drop the form-level binding
DO $$
    BEGIN
        IF EXISTS (SELECT 1 FROM information_schema.columns
                   WHERE table_schema = 'public'
                     AND table_name = 'face_wt001_create_form'
                     AND column_name = 'chain_face_wt001_create_form_field_id') THEN

            UPDATE face_wt001_create_form_field ff
                SET chain_face_wt001_create_form_id = f.chain_face_wt001_create_form_field_id
                FROM face_wt001_create_form f
                WHERE f.chain_face_wt001_create_form_field_id = ff.id
                  AND ff.chain_face_wt001_create_form_id IS NULL;

            UPDATE face_wt001_create_form
                SET root = false
                WHERE chain_face_wt001_create_form_field_id IS NOT NULL;

            DROP TRIGGER IF EXISTS face_wt001_create_form_before_insert_wrapper_trigger ON face_wt001_create_form;
            DROP TRIGGER IF EXISTS face_wt001_create_form_before_update_wrapper_trigger ON face_wt001_create_form;
            DROP FUNCTION IF EXISTS face_wt001_create_form_before_insert_wrapper();
            DROP FUNCTION IF EXISTS face_wt001_create_form_before_update_wrapper();
            DROP FUNCTION IF EXISTS face_wt001_create_form_chain_cycle_guard(face_wt001_create_form);
            DROP INDEX IF EXISTS face_wt001_create_form_chain_field_uindex;
            DROP INDEX IF EXISTS idx_face_wt001_create_form_chain_field_id;
            ALTER TABLE face_wt001_create_form DROP CONSTRAINT IF EXISTS face_wt001_create_form_chain_face_wt001_create_form_field_fk;
            ALTER TABLE face_wt001_create_form DROP COLUMN chain_face_wt001_create_form_field_id;
        END IF;
    END $$;

-- filter forms: the same move
DO $$
    BEGIN
        IF EXISTS (SELECT 1 FROM information_schema.columns
                   WHERE table_schema = 'public'
                     AND table_name = 'face_wt001_filter_form'
                     AND column_name = 'chain_face_wt001_filter_form_field_id') THEN

            UPDATE face_wt001_filter_form_field ff
                SET chain_face_wt001_filter_form_id = f.chain_face_wt001_filter_form_field_id
                FROM face_wt001_filter_form f
                WHERE f.chain_face_wt001_filter_form_field_id = ff.id
                  AND ff.chain_face_wt001_filter_form_id IS NULL;

            UPDATE face_wt001_filter_form
                SET root = false
                WHERE chain_face_wt001_filter_form_field_id IS NOT NULL;

            DROP TRIGGER IF EXISTS face_wt001_filter_form_before_insert_wrapper_trigger ON face_wt001_filter_form;
            DROP TRIGGER IF EXISTS face_wt001_filter_form_before_update_wrapper_trigger ON face_wt001_filter_form;
            DROP FUNCTION IF EXISTS face_wt001_filter_form_before_insert_wrapper();
            DROP FUNCTION IF EXISTS face_wt001_filter_form_before_update_wrapper();
            DROP FUNCTION IF EXISTS face_wt001_filter_form_chain_cycle_guard(face_wt001_filter_form);
            DROP INDEX IF EXISTS face_wt001_filter_form_chain_field_uindex;
            DROP INDEX IF EXISTS idx_face_wt001_filter_form_chain_field_id;
            ALTER TABLE face_wt001_filter_form DROP CONSTRAINT IF EXISTS face_wt001_filter_form_chain_face_wt001_filter_form_field_fk;
            ALTER TABLE face_wt001_filter_form DROP COLUMN chain_face_wt001_filter_form_field_id;
        END IF;
    END $$;

create or replace function face_wt001_create_form_field_chain_guard(new_field face_wt001_create_form_field)
    returns face_wt001_create_form_field
    language plpgsql
as
$$
declare
    owner_form_id       uuid;
    owner_face_wt001_id uuid;
    chain_face_wt001_id uuid;
begin
    if new_field.chain_face_wt001_create_form_id is null and new_field.chain_face_wt001_filter_form_id is null then
        return new_field;
    end if;

    -- the create form owning the field (null when it does not exist: the FK rejects the row)
    select cf.id, cf.face_wt001_id
    into owner_form_id, owner_face_wt001_id
    from face_wt001_create_form cf
    where cf.id = new_field.face_wt001_create_form_id;
    if owner_form_id is null then
        return new_field;
    end if;

    if new_field.chain_face_wt001_create_form_id is not null then
        -- the widget of the chain form (null when the form does not exist: the FK rejects the row)
        select f.face_wt001_id
        into chain_face_wt001_id
        from face_wt001_create_form f
        where f.id = new_field.chain_face_wt001_create_form_id;

        if chain_face_wt001_id is not null and chain_face_wt001_id is distinct from owner_face_wt001_id then
            raise exception 'face_wt001_create_form_field[%]: the chain create form % belongs to widget %, not to widget %',
                new_field.id, new_field.chain_face_wt001_create_form_id, chain_face_wt001_id, owner_face_wt001_id;
        end if;

        -- serialize chain writes: concurrent edges would otherwise both walk stale snapshots and close a cycle
        perform pg_advisory_xact_lock(hashtext('face_wt001_create_form_field:chain'));
        -- walk the chain graph down from the chain form: reaching the form that owns the field (or the chain
        -- form itself, when a field chains into its own form) means the binding closes a cycle
        if exists (
            with recursive walk(form_id) as (
                select new_field.chain_face_wt001_create_form_id
                union
                select ff.chain_face_wt001_create_form_id
                from face_wt001_create_form_field ff
                         join walk w on ff.face_wt001_create_form_id = w.form_id
                where ff.chain_face_wt001_create_form_id is not null
            )
            select 1 from walk where form_id = owner_form_id
        ) then
            raise exception 'face_wt001_create_form_field[%]: cycle detected - form % is already reachable through the chain create form %',
                new_field.id, owner_form_id, new_field.chain_face_wt001_create_form_id;
        end if;
    end if;

    if new_field.chain_face_wt001_filter_form_id is not null then
        -- the widget of the filter form (null when the form does not exist: the FK rejects the row)
        select f.face_wt001_id
        into chain_face_wt001_id
        from face_wt001_filter_form f
        where f.id = new_field.chain_face_wt001_filter_form_id;

        if chain_face_wt001_id is not null and chain_face_wt001_id is distinct from owner_face_wt001_id then
            raise exception 'face_wt001_create_form_field[%]: the chain filter form % belongs to widget %, not to widget %',
                new_field.id, new_field.chain_face_wt001_filter_form_id, chain_face_wt001_id, owner_face_wt001_id;
        end if;
    end if;
    return new_field;
end;
$$;

create or replace function face_wt001_create_form_field_before_insert_wrapper() returns trigger
    language plpgsql
as
$$
begin
    new := face_wt001_create_form_field_chain_guard(new);
    return new;
end;
$$;

create or replace function face_wt001_create_form_field_before_update_wrapper() returns trigger
    language plpgsql
as
$$
begin
    if new.chain_face_wt001_create_form_id is distinct from old.chain_face_wt001_create_form_id
       or new.chain_face_wt001_filter_form_id is distinct from old.chain_face_wt001_filter_form_id
       or new.face_wt001_create_form_id is distinct from old.face_wt001_create_form_id then
        new := face_wt001_create_form_field_chain_guard(new);
    end if;
    return new;
end;
$$;

drop trigger if exists face_wt001_create_form_field_before_insert_wrapper_trigger on face_wt001_create_form_field;
create trigger face_wt001_create_form_field_before_insert_wrapper_trigger
    before insert
    on face_wt001_create_form_field
    for each row
    execute function face_wt001_create_form_field_before_insert_wrapper();

drop trigger if exists face_wt001_create_form_field_before_update_wrapper_trigger on face_wt001_create_form_field;
create trigger face_wt001_create_form_field_before_update_wrapper_trigger
    before update of chain_face_wt001_create_form_id, chain_face_wt001_filter_form_id, face_wt001_create_form_id
    on face_wt001_create_form_field
    for each row
    execute function face_wt001_create_form_field_before_update_wrapper();

create or replace function face_wt001_filter_form_field_chain_guard(new_field face_wt001_filter_form_field)
    returns face_wt001_filter_form_field
    language plpgsql
as
$$
declare
    owner_form_id       uuid;
    owner_face_wt001_id uuid;
    chain_face_wt001_id uuid;
begin
    if new_field.chain_face_wt001_filter_form_id is null then
        return new_field;
    end if;

    -- the filter form owning the field (null when it does not exist: the FK rejects the row)
    select ff.id, ff.face_wt001_id
    into owner_form_id, owner_face_wt001_id
    from face_wt001_filter_form ff
    where ff.id = new_field.face_wt001_filter_form_id;
    if owner_form_id is null then
        return new_field;
    end if;

    -- the widget of the chain form (null when the form does not exist: the FK rejects the row)
    select f.face_wt001_id
    into chain_face_wt001_id
    from face_wt001_filter_form f
    where f.id = new_field.chain_face_wt001_filter_form_id;

    if chain_face_wt001_id is not null and chain_face_wt001_id is distinct from owner_face_wt001_id then
        raise exception 'face_wt001_filter_form_field[%]: the chain filter form % belongs to widget %, not to widget %',
            new_field.id, new_field.chain_face_wt001_filter_form_id, chain_face_wt001_id, owner_face_wt001_id;
    end if;

    -- serialize chain writes: concurrent edges would otherwise both walk stale snapshots and close a cycle
    perform pg_advisory_xact_lock(hashtext('face_wt001_filter_form_field:chain'));
    -- walk the chain graph down from the chain form: reaching the form that owns the field (or the chain form
    -- itself, when a field chains into its own form) means the binding closes a cycle
    if exists (
        with recursive walk(form_id) as (
            select new_field.chain_face_wt001_filter_form_id
            union
            select fff.chain_face_wt001_filter_form_id
            from face_wt001_filter_form_field fff
                     join walk w on fff.face_wt001_filter_form_id = w.form_id
            where fff.chain_face_wt001_filter_form_id is not null
        )
        select 1 from walk where form_id = owner_form_id
    ) then
        raise exception 'face_wt001_filter_form_field[%]: cycle detected - form % is already reachable through the chain filter form %',
            new_field.id, owner_form_id, new_field.chain_face_wt001_filter_form_id;
    end if;
    return new_field;
end;
$$;

create or replace function face_wt001_filter_form_field_before_insert_wrapper() returns trigger
    language plpgsql
as
$$
begin
    new := face_wt001_filter_form_field_chain_guard(new);
    return new;
end;
$$;

create or replace function face_wt001_filter_form_field_before_update_wrapper() returns trigger
    language plpgsql
as
$$
begin
    if new.chain_face_wt001_filter_form_id is distinct from old.chain_face_wt001_filter_form_id
       or new.face_wt001_filter_form_id is distinct from old.face_wt001_filter_form_id then
        new := face_wt001_filter_form_field_chain_guard(new);
    end if;
    return new;
end;
$$;

drop trigger if exists face_wt001_filter_form_field_before_insert_wrapper_trigger on face_wt001_filter_form_field;
create trigger face_wt001_filter_form_field_before_insert_wrapper_trigger
    before insert
    on face_wt001_filter_form_field
    for each row
    execute function face_wt001_filter_form_field_before_insert_wrapper();

drop trigger if exists face_wt001_filter_form_field_before_update_wrapper_trigger on face_wt001_filter_form_field;
create trigger face_wt001_filter_form_field_before_update_wrapper_trigger
    before update of chain_face_wt001_filter_form_id, face_wt001_filter_form_id
    on face_wt001_filter_form_field
    for each row
    execute function face_wt001_filter_form_field_before_update_wrapper();
