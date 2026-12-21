-- TWINS-980: WT001 filter forms, modelled on face_wt001_create_form (TWINS-975).
--
-- face_wt001_filter was a flat panel, and a nested filter could be only one child under a
-- parent (parent_face_wt001_filter_id). A link field's dropdown needs a whole narrowing panel
-- (many fields of the linked class), the same way a create form holds many fields.
--
-- face_wt001_filter_form: one row per filter panel of a widget. A null
-- chain_face_wt001_filter_form_field_id is a top-level panel; otherwise the form is the chain
-- filter form of that field (the advanced-filter affordance on a link field). The binding lives
-- on the form, so every form of a widget loads in one query. A chain, not a tree: one form per
-- field, and the chain continues through a field of the chain form itself.
--
-- face_wt001_filter is renamed to face_wt001_filter_form_field and bound to its form.
-- parent_face_wt001_filter_id and the filter hierarchy tree are removed.
--
-- Existing rows: one root form per widget that has filters; each former nested filter becomes a
-- chain form of its parent with that one field. Field ids, labels, search_id, order, validator
-- rules and active stay on the field rows.
--
-- Chain FK is NO ACTION (a field cannot be deleted while a form is chained to it). The partial
-- unique index keeps one form per field. Same-widget rule and cycle rejection follow the create
-- form trigger.

create table if not exists face_wt001_filter_form
(
    id                             uuid    not null
        primary key,
    face_wt001_id                  uuid    not null
        constraint face_wt001_filter_form_face_wt001_id_fk
            references face_wt001
            on update cascade on delete cascade,
    twin_pointer_validator_rule_id uuid
        constraint face_wt001_filter_form_twin_pointer_validator_rule_id_fk
            references twin_pointer_validator_rule
            on update cascade on delete cascade,
    "order"                        integer not null,
    label_i18n_id                  uuid
        constraint face_wt001_filter_form_label_i18n_id_fk
            references i18n
            on update cascade on delete restrict,
    twin_class_id                  uuid    not null
        constraint face_wt001_filter_form_twin_class_id_fk
            references twin_class
            on update cascade on delete cascade,
    chain_face_wt001_filter_form_field_id uuid,
    active                         boolean default true not null
);

create index if not exists idx_face_wt001_filter_form_face_wt001_id
    on face_wt001_filter_form (face_wt001_id);

create index if not exists idx_face_wt001_filter_form_twin_pointer_validator_rule_id
    on face_wt001_filter_form (twin_pointer_validator_rule_id);

create index if not exists idx_face_wt001_filter_form_label_i18n_id
    on face_wt001_filter_form (label_i18n_id);

create index if not exists idx_face_wt001_filter_form_twin_class_id
    on face_wt001_filter_form (twin_class_id);

create index if not exists idx_face_wt001_filter_form_chain_field_id
    on face_wt001_filter_form (chain_face_wt001_filter_form_field_id);

create unique index if not exists face_wt001_filter_form_chain_field_uindex
    on face_wt001_filter_form (chain_face_wt001_filter_form_field_id)
    where chain_face_wt001_filter_form_field_id is not null;

-- Move existing filter rows onto forms while the old table and parent column still exist.
DO $$
    BEGIN
        IF EXISTS (SELECT 1 FROM information_schema.tables
                   WHERE table_schema = 'public' AND table_name = 'face_wt001_filter')
           AND EXISTS (SELECT 1 FROM information_schema.columns
                       WHERE table_schema = 'public'
                         AND table_name = 'face_wt001_filter'
                         AND column_name = 'face_wt001_id') THEN

            IF EXISTS (SELECT 1
                       FROM face_wt001 w
                       WHERE w.twin_class_id IS NULL
                         AND EXISTS (SELECT 1 FROM face_wt001_filter f WHERE f.face_wt001_id = w.id)) THEN
                RAISE EXCEPTION 'face_wt001_filter_form: widget with filters has no twin_class_id';
            END IF;

            INSERT INTO face_wt001_filter_form (id, face_wt001_id, twin_pointer_validator_rule_id, "order", label_i18n_id, twin_class_id, chain_face_wt001_filter_form_field_id, active)
            SELECT md5(w.id::text || ':wt001-filter-form')::uuid, w.id, NULL, 1, NULL, w.twin_class_id, NULL, true
            FROM face_wt001 w
            WHERE EXISTS (SELECT 1 FROM face_wt001_filter f WHERE f.face_wt001_id = w.id)
              AND NOT EXISTS (SELECT 1 FROM face_wt001_filter_form existing
                              WHERE existing.id = md5(w.id::text || ':wt001-filter-form')::uuid);

            ALTER TABLE face_wt001_filter ADD COLUMN IF NOT EXISTS face_wt001_filter_form_id uuid;

            UPDATE face_wt001_filter f
            SET face_wt001_filter_form_id = md5(f.face_wt001_id::text || ':wt001-filter-form')::uuid
            WHERE f.parent_face_wt001_filter_id IS NULL
              AND f.face_wt001_filter_form_id IS NULL;

            IF EXISTS (SELECT 1
                       FROM face_wt001_filter parent
                       WHERE EXISTS (SELECT 1 FROM face_wt001_filter child
                                     WHERE child.parent_face_wt001_filter_id = parent.id)
                         AND NOT EXISTS (
                             SELECT 1
                             FROM twin_class_field tcf
                             JOIN link l ON l.id = NULLIF(tcf.field_typer_params -> 'linkUUID', '')::uuid
                             WHERE tcf.id = parent.twin_class_field_id
                               AND l.dst_twin_class_id IS NOT NULL)) THEN
                RAISE EXCEPTION 'face_wt001_filter_form: nested filter parent is not a link field: %',
                    (SELECT string_agg(parent.id::text, ', ')
                     FROM face_wt001_filter parent
                     WHERE EXISTS (SELECT 1 FROM face_wt001_filter child
                                   WHERE child.parent_face_wt001_filter_id = parent.id)
                       AND NOT EXISTS (
                           SELECT 1
                           FROM twin_class_field tcf
                           JOIN link l ON l.id = NULLIF(tcf.field_typer_params -> 'linkUUID', '')::uuid
                           WHERE tcf.id = parent.twin_class_field_id
                             AND l.dst_twin_class_id IS NOT NULL));
            END IF;

            INSERT INTO face_wt001_filter_form (id, face_wt001_id, twin_pointer_validator_rule_id, "order", label_i18n_id, twin_class_id, chain_face_wt001_filter_form_field_id, active)
            SELECT md5(parent.id::text || ':wt001-chain-filter-form')::uuid,
                   parent.face_wt001_id,
                   NULL,
                   1,
                   NULL,
                   l.dst_twin_class_id,
                   parent.id,
                   true
            FROM face_wt001_filter parent
                     JOIN twin_class_field tcf ON tcf.id = parent.twin_class_field_id
                     JOIN link l ON l.id = NULLIF(tcf.field_typer_params -> 'linkUUID', '')::uuid
            WHERE EXISTS (SELECT 1 FROM face_wt001_filter child
                          WHERE child.parent_face_wt001_filter_id = parent.id)
              AND NOT EXISTS (SELECT 1 FROM face_wt001_filter_form existing
                              WHERE existing.id = md5(parent.id::text || ':wt001-chain-filter-form')::uuid);

            UPDATE face_wt001_filter child
            SET face_wt001_filter_form_id = md5(child.parent_face_wt001_filter_id::text || ':wt001-chain-filter-form')::uuid
            WHERE child.parent_face_wt001_filter_id IS NOT NULL
              AND child.face_wt001_filter_form_id IS NULL;

            IF EXISTS (SELECT 1 FROM face_wt001_filter WHERE face_wt001_filter_form_id IS NULL) THEN
                RAISE EXCEPTION 'face_wt001_filter rows not assigned to a filter form: %',
                    (SELECT string_agg(id::text, ', ') FROM face_wt001_filter WHERE face_wt001_filter_form_id IS NULL);
            END IF;
        END IF;
    END $$;

-- The previous chain machinery is replaced by the form binding. Guarded: a re-run finds the table already renamed.
DO $$
    BEGIN
        IF EXISTS (SELECT 1 FROM information_schema.tables
                   WHERE table_schema = 'public' AND table_name = 'face_wt001_filter') THEN
            DROP TRIGGER IF EXISTS face_wt001_filter_before_insert_wrapper_trigger ON face_wt001_filter;
            DROP TRIGGER IF EXISTS face_wt001_filter_before_update_wrapper_trigger ON face_wt001_filter;
            DROP TRIGGER IF EXISTS face_wt001_filter_after_update_wrapper_trigger ON face_wt001_filter;
        END IF;
    END $$;

drop function if exists face_wt001_filter_before_insert_wrapper();
drop function if exists face_wt001_filter_before_update_wrapper();
drop function if exists face_wt001_filter_after_update_wrapper();
drop function if exists face_wt001_filter_descendants_tree_rebuild(uuid);

DO $$
    BEGIN
        IF EXISTS (SELECT 1 FROM pg_proc p
                   JOIN pg_namespace n ON n.oid = p.pronamespace
                   WHERE n.nspname = 'public' AND p.proname = 'face_wt001_filter_tree_compute') THEN
            DROP FUNCTION face_wt001_filter_tree_compute(face_wt001_filter);
        END IF;
    END $$;

DO $$
    BEGIN
        IF EXISTS (SELECT 1 FROM information_schema.tables
                   WHERE table_schema = 'public' AND table_name = 'face_wt001_filter') THEN
            ALTER TABLE face_wt001_filter DROP CONSTRAINT IF EXISTS face_wt001_filter_parent_face_wt001_filter_id_face_wt001_id_fk;
            ALTER TABLE face_wt001_filter DROP CONSTRAINT IF EXISTS face_wt001_filter_parent_face_wt001_filter_id_fk;
            ALTER TABLE face_wt001_filter DROP CONSTRAINT IF EXISTS face_wt001_filter_parent_face_wt001_filter_id_uk;
            ALTER TABLE face_wt001_filter DROP CONSTRAINT IF EXISTS face_wt001_filter_id_face_wt001_id_uk;
            ALTER TABLE face_wt001_filter DROP COLUMN IF EXISTS parent_face_wt001_filter_id;
            ALTER TABLE face_wt001_filter DROP COLUMN IF EXISTS parent_hierarchy_tree;
            ALTER TABLE face_wt001_filter ALTER COLUMN face_wt001_filter_form_id SET NOT NULL;
            ALTER TABLE face_wt001_filter DROP CONSTRAINT IF EXISTS face_wt001_filter_face_wt001_id_fk;
            DROP INDEX IF EXISTS idx_face_wt001_filter_face_wt001_id;
            ALTER TABLE face_wt001_filter DROP COLUMN IF EXISTS face_wt001_id;
            ALTER TABLE face_wt001_filter RENAME TO face_wt001_filter_form_field;
        END IF;
    END $$;

DO $$
    BEGIN
        IF EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'face_wt001_filter_pkey'
                     AND conrelid = 'face_wt001_filter_form_field'::regclass) THEN
            ALTER TABLE face_wt001_filter_form_field RENAME CONSTRAINT face_wt001_filter_pkey TO face_wt001_filter_form_field_pkey;
        END IF;
        IF EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'face_wt001_filter_twin_pointer_validator_rule_id_fk'
                     AND conrelid = 'face_wt001_filter_form_field'::regclass) THEN
            ALTER TABLE face_wt001_filter_form_field RENAME CONSTRAINT face_wt001_filter_twin_pointer_validator_rule_id_fk TO face_wt001_filter_form_field_twin_pointer_validator_rule_id_fk;
        END IF;
        IF EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'face_wt001_filter_twin_class_field_id_fk'
                     AND conrelid = 'face_wt001_filter_form_field'::regclass) THEN
            ALTER TABLE face_wt001_filter_form_field RENAME CONSTRAINT face_wt001_filter_twin_class_field_id_fk TO face_wt001_filter_form_field_twin_class_field_id_fk;
        END IF;
        IF EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'face_wt001_filter_label_i18n_id_fk'
                     AND conrelid = 'face_wt001_filter_form_field'::regclass) THEN
            ALTER TABLE face_wt001_filter_form_field RENAME CONSTRAINT face_wt001_filter_label_i18n_id_fk TO face_wt001_filter_form_field_label_i18n_id_fk;
        END IF;
        IF NOT EXISTS (SELECT 1 FROM pg_constraint
                       WHERE conname = 'face_wt001_filter_form_field_face_wt001_filter_form_id_fk'
                         AND conrelid = 'face_wt001_filter_form_field'::regclass) THEN
            ALTER TABLE face_wt001_filter_form_field
                ADD CONSTRAINT face_wt001_filter_form_field_face_wt001_filter_form_id_fk
                    FOREIGN KEY (face_wt001_filter_form_id)
                        REFERENCES face_wt001_filter_form
                        ON UPDATE CASCADE ON DELETE CASCADE;
        END IF;
        IF NOT EXISTS (SELECT 1 FROM pg_constraint
                       WHERE conname = 'face_wt001_filter_form_chain_face_wt001_filter_form_field_fk'
                         AND conrelid = 'face_wt001_filter_form'::regclass) THEN
            ALTER TABLE face_wt001_filter_form
                ADD CONSTRAINT face_wt001_filter_form_chain_face_wt001_filter_form_field_fk
                    FOREIGN KEY (chain_face_wt001_filter_form_field_id)
                        REFERENCES face_wt001_filter_form_field (id);
        END IF;
    END $$;

alter index if exists idx_face_wt001_filter_twin_pointer_validator_rule_id
    rename to idx_face_wt001_filter_form_field_twin_pointer_validator_rule_id;
alter index if exists idx_face_wt001_filter_twin_class_field_id
    rename to idx_face_wt001_filter_form_field_twin_class_field_id;
alter index if exists idx_face_wt001_filter_label_i18n_id
    rename to idx_face_wt001_filter_form_field_label_i18n_id;

create index if not exists idx_face_wt001_filter_form_field_face_wt001_filter_form_id
    on face_wt001_filter_form_field (face_wt001_filter_form_id);

create or replace function face_wt001_filter_form_chain_cycle_guard(new_form face_wt001_filter_form)
    returns face_wt001_filter_form
    language plpgsql
as
$$
declare
    owner_form_id       uuid;
    owner_face_wt001_id uuid;
begin
    if new_form.chain_face_wt001_filter_form_field_id is null then
        return new_form;
    end if;

    select ff.face_wt001_filter_form_id, f.face_wt001_id
    into owner_form_id, owner_face_wt001_id
    from face_wt001_filter_form_field ff
             join face_wt001_filter_form f on f.id = ff.face_wt001_filter_form_id
    where ff.id = new_form.chain_face_wt001_filter_form_field_id;

    if owner_face_wt001_id is distinct from new_form.face_wt001_id then
        raise exception 'face_wt001_filter_form[%]: the chain field % belongs to a form of widget %, not of widget %',
            new_form.id, new_form.chain_face_wt001_filter_form_field_id, owner_face_wt001_id, new_form.face_wt001_id;
    end if;

    perform pg_advisory_xact_lock(hashtext('face_wt001_filter_form:chain'));
    if exists (
        with recursive walk(form_id) as (
            select new_form.id
            union
            select f.id
            from face_wt001_filter_form f
                     join face_wt001_filter_form_field ff on ff.id = f.chain_face_wt001_filter_form_field_id
                     join walk w on ff.face_wt001_filter_form_id = w.form_id
        )
        select 1 from walk where form_id = owner_form_id
    ) then
        raise exception 'face_wt001_filter_form[%]: cycle detected - form % is already reachable through the chain field %',
            new_form.id, owner_form_id, new_form.chain_face_wt001_filter_form_field_id;
    end if;
    return new_form;
end;
$$;

create or replace function face_wt001_filter_form_before_insert_wrapper() returns trigger
    language plpgsql
as
$$
begin
    new := face_wt001_filter_form_chain_cycle_guard(new);
    return new;
end;
$$;

create or replace function face_wt001_filter_form_before_update_wrapper() returns trigger
    language plpgsql
as
$$
begin
    if new.chain_face_wt001_filter_form_field_id is distinct from old.chain_face_wt001_filter_form_field_id then
        new := face_wt001_filter_form_chain_cycle_guard(new);
    end if;
    return new;
end;
$$;

drop trigger if exists face_wt001_filter_form_before_insert_wrapper_trigger on face_wt001_filter_form;
create trigger face_wt001_filter_form_before_insert_wrapper_trigger
    before insert
    on face_wt001_filter_form
    for each row
    execute function face_wt001_filter_form_before_insert_wrapper();

drop trigger if exists face_wt001_filter_form_before_update_wrapper_trigger on face_wt001_filter_form;
create trigger face_wt001_filter_form_before_update_wrapper_trigger
    before update of chain_face_wt001_filter_form_field_id
    on face_wt001_filter_form
    for each row
    execute function face_wt001_filter_form_before_update_wrapper();
