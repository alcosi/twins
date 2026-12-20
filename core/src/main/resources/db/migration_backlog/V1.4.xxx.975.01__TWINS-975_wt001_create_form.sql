-- Face WT001: create forms (WT001-native twin creation).
--
-- face_wt001_create_form: one row per twin class that can be created from the table. Both tables are
-- multi-variant configs (twin_pointer_validator_rule_id + "order", the same mechanism as columns /
-- groupings / filters). head_twin_pointer_id selects the head twin for the created twins; null means
-- the head is not needed. label_i18n_id optionally overrides the twin class name.
--
-- chain_face_wt001_create_form_field_id: the field this form is the chain create form of (the "+ create"
-- affordance on the field); null => a top-level create form of the widget. The FE sends the twin created
-- through the chain form as the value of exactly this field, so no client-side matching of a form to a
-- field is needed. A chain, not a tree: one form per field; the chain continues through a field of the
-- chain form itself. The binding is only correct when the field points to a twin (works by a link) of the
-- chain form's twin class - enforced by the future admin CRUD validation (the plan, section 4).
-- The binding lives ON THE FORM, so ALL forms of a widget - the top-level forms and the chain forms alike -
-- load in one query: the top-level list is simply the rows with a null chain field, and the chain form of a
-- field is linked among the already loaded forms (no per-field query, no field-mapper-to-form-mapper
-- dependency).
--
-- face_wt001_create_form_field: settings of one twin class field inside that form. The preset is a
-- FieldInitializer featurer (field_initializer_featurer_id + field_initializer_params, the same
-- columns as on twin_class_field). force_required can only turn a class-optional field into a
-- required one for this form (a class-required field is never released). mode is how the field takes
-- part in the form (one value instead of the former editable / visible flags, so that a conflicting
-- combination cannot be configured): EDITABLE - input, the value is sent on twin create; HIDDEN - not
-- rendered, the preset is sent as is; TRANSIENT - rendered read-only with its preset, not sent;
-- IMMUTABLE - rendered read-only (locked) with its preset, the preset is sent as is.
--
-- show_create_button is removed from face_wt001: the FE shows the create UI when createForms is
-- non-empty. modal_face_id is kept, but no longer drives WT001 creation (navigation to an unrelated
-- face), so configs that hid the button lose their modal face to stay hidden.
--
-- FK/index style matches face_wt001_grouping: cascade on the owning widget config and the referenced
-- config rows, restrict on the shared i18n. The chain FK is NO ACTION (the face_nb001_menu_item parent
-- example): a field cannot be deleted while a form is chained to it; deleting the whole widget still
-- cascades (NO ACTION is checked at the end of the statement). The chain FK is added after both tables
-- exist (the field table itself references the form table).
--
-- The partial unique index keeps "one form per field": two rows chained to the same field would make the
-- chain form of the field ambiguous.
--
-- Same-widget rule: the chain form and the form owning the chained field must belong to the same widget
-- (face_wt001_id) - the render path finds the chain form among the forms of the widget loaded in one
-- query, a cross-widget binding would be silently dropped there, so it is rejected at write time instead.
--
-- Cycle protection: the chain graph (form -> its fields -> the forms chained to them -> ...) must stay
-- loop-free, otherwise the mapper recursion does not terminate. A BEFORE wrapper rejects an edge that
-- would close a cycle: a recursive CTE walks the chain graph DOWN from the new form and fails when it
-- reaches the form that owns the chained field (a form chained to a field of its own is caught by the
-- same walk - the start row). UNION (not UNION ALL) deduplicates visited forms, so the walk terminates
-- even on pre-existing cyclic data. The advisory lock serializes concurrent chain writes: two racing
-- edges can otherwise pass their walks on stale MVCC snapshots and commit a cycle (the same window
-- exists in the face_nb001_menu_item trigger of V1.4.400.03 - see the review follow-up).
-- Trigger naming follows the face_nb001_menu_item example (V1.4.400.03).

create table if not exists face_wt001_create_form
(
    id                             uuid    not null
        primary key,
    face_wt001_id                  uuid    not null
        constraint face_wt001_create_form_face_wt001_id_fk
            references face_wt001
            on update cascade on delete cascade,
    twin_pointer_validator_rule_id uuid
        constraint face_wt001_create_form_twin_pointer_validator_rule_id_fk
            references twin_pointer_validator_rule
            on update cascade on delete cascade,
    "order"                        integer not null,
    label_i18n_id                  uuid
        constraint face_wt001_create_form_label_i18n_id_fk
            references i18n
            on update cascade on delete restrict,
    twin_class_id                  uuid    not null
        constraint face_wt001_create_form_twin_class_id_fk
            references twin_class
            on update cascade on delete cascade,
    head_twin_pointer_id           uuid
        constraint face_wt001_create_form_head_twin_pointer_id_fk
            references twin_pointer
            on update cascade on delete cascade,
    chain_face_wt001_create_form_field_id uuid
);

create index if not exists idx_face_wt001_create_form_face_wt001_id
    on face_wt001_create_form (face_wt001_id);

create index if not exists idx_face_wt001_create_form_twin_pointer_validator_rule_id
    on face_wt001_create_form (twin_pointer_validator_rule_id);

create index if not exists idx_face_wt001_create_form_label_i18n_id
    on face_wt001_create_form (label_i18n_id);

create index if not exists idx_face_wt001_create_form_twin_class_id
    on face_wt001_create_form (twin_class_id);

create index if not exists idx_face_wt001_create_form_head_twin_pointer_id
    on face_wt001_create_form (head_twin_pointer_id);

create index if not exists idx_face_wt001_create_form_chain_field_id
    on face_wt001_create_form (chain_face_wt001_create_form_field_id);

create unique index if not exists face_wt001_create_form_chain_field_uindex
    on face_wt001_create_form (chain_face_wt001_create_form_field_id)
    where chain_face_wt001_create_form_field_id is not null;

create table if not exists face_wt001_create_form_field
(
    id                             uuid    not null
        primary key,
    face_wt001_create_form_id      uuid    not null
        constraint face_wt001_create_form_field_face_wt001_create_form_id_fk
            references face_wt001_create_form
            on update cascade on delete cascade,
    twin_pointer_validator_rule_id uuid
        constraint face_wt001_create_form_field_twin_pointer_validator_rule_id_fk
            references twin_pointer_validator_rule
            on update cascade on delete cascade,
    "order"                        integer not null,
    twin_class_field_id            uuid    not null
        constraint face_wt001_create_form_field_twin_class_field_id_fk
            references twin_class_field
            on update cascade on delete cascade,
    label_i18n_id                  uuid
        constraint face_wt001_create_form_field_label_i18n_id_fk
            references i18n
            on update cascade on delete restrict,
    field_initializer_featurer_id  integer,
    field_initializer_params       hstore,
    force_required                 boolean default false not null,
    mode                           varchar(255) default 'EDITABLE' not null
);

create index if not exists idx_face_wt001_create_form_field_face_wt001_create_form_id
    on face_wt001_create_form_field (face_wt001_create_form_id);

create index if not exists idx_face_wt001_create_form_field_twin_pointer_validator_rule_id
    on face_wt001_create_form_field (twin_pointer_validator_rule_id);

create index if not exists idx_face_wt001_create_form_field_twin_class_field_id
    on face_wt001_create_form_field (twin_class_field_id);

create index if not exists idx_face_wt001_create_form_field_label_i18n_id
    on face_wt001_create_form_field (label_i18n_id);

-- guarded so the file can be re-run as a whole (PostgreSQL has no ADD CONSTRAINT IF NOT EXISTS)
DO $$
    BEGIN
        IF NOT EXISTS (SELECT 1 FROM pg_constraint
                       WHERE conname = 'face_wt001_create_form_chain_face_wt001_create_form_field_fk'
                         AND conrelid = 'face_wt001_create_form'::regclass) THEN
            ALTER TABLE face_wt001_create_form
                ADD CONSTRAINT face_wt001_create_form_chain_face_wt001_create_form_field_fk
                    FOREIGN KEY (chain_face_wt001_create_form_field_id)
                        REFERENCES face_wt001_create_form_field (id);
        END IF;
    END $$;

create or replace function face_wt001_create_form_chain_cycle_guard(new_form face_wt001_create_form)
    returns face_wt001_create_form
    language plpgsql
as
$$
declare
    owner_form_id       uuid;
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

-- the create button was hidden for these configs => keep them without the create button
-- (the FE rule becomes modalFaceId != null). Guarded on the column so the file can be re-run as a whole.
DO $$
    BEGIN
        IF EXISTS (SELECT 1 FROM information_schema.columns
                   WHERE table_schema = 'public'
                     AND table_name = 'face_wt001'
                     AND column_name = 'show_create_button') THEN
            UPDATE face_wt001
                SET modal_face_id = null
                WHERE show_create_button = false
                  AND modal_face_id is not null;
            ALTER TABLE face_wt001 DROP COLUMN show_create_button;
        END IF;
    END $$;
