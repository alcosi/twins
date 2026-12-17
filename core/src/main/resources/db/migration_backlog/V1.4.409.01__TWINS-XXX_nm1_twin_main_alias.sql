-- twin.main_alias + alias generator featurer on twin_class + twin_alias.counter
--
-- twin.main_alias            : the alias produced by the twin class alias generator featurer (also in SHORT mode of the twin DTO)
-- twin_class.alias_generator_featurer_id : AliasGenerator featurer (mandatory), params in alias_generator_params (hstore)
-- twin_alias.counter         : the number allocated by the counter for this alias (D: domain, C: twin_class, B: BA+class, S/K/T: space)
-- twin_alias type 'M'        : row storing a custom main alias value when it differs from every allocated system alias
--                             (stored under twin_alias_d_c_s, i.e. unique per domain; the main alias itself may be any
--                             system alias value, so its uniqueness scope follows the source alias: B/K - domain + BA, T - domain + user)

-- 1. columns
alter table twin add column if not exists main_alias varchar(255);
alter table twin_alias add column if not exists counter integer;
alter table twin_class add column if not exists alias_generator_featurer_id integer;
alter table twin_class add column if not exists alias_generator_params hstore;

-- 2. featurer registry (the application syncs it from annotations at startup as well;
--    seeded here so that twin_class.alias_generator_featurer_id can be filled in the same migration)
INSERT INTO featurer_type (id, name, description)
VALUES (64::integer, 'AliasGenerator', 'Builds the main alias of a twin from the alias numbers reserved for it')
ON CONFLICT ON CONSTRAINT featurer_type_pk DO NOTHING;

INSERT INTO featurer (id, featurer_type_id, class, name, description, deprecated)
VALUES (6401::integer, 64::integer,
        'org.twins.core.featurer.alias.AliasGeneratorDefault', 'Default',
        'Main alias = the first suitable system alias by owner type: DOMAIN -> S, C, D; DOMAIN_BUSINESS_ACCOUNT -> K, B, C; DOMAIN_USER -> T, D',
        DEFAULT)
ON CONFLICT (id) DO NOTHING;

-- 3. alias type dictionary
INSERT INTO twin_alias_type (alias_type_id, description)
VALUES ('M', 'Row storing a main alias value produced by the twin class alias generator when it differs from every allocated system alias (unique per domain, stored together with D/C/S)')
ON CONFLICT ON CONSTRAINT twin_alias_type_pk DO NOTHING;

-- K/T descriptions were swapped
UPDATE twin_alias_type SET description = 'Space alias for owner type domainBusinessAccount (unique per domain + business account)' WHERE alias_type_id = 'K';
UPDATE twin_alias_type SET description = 'Space alias for owner type domainUser (unique per domain + user)' WHERE alias_type_id = 'T';

-- 4. twin_alias.counter backfill: the allocated number is the numeric tail of every alias value
UPDATE twin_alias
SET counter = NULLIF(substring(alias_value from '([0-9]+)$'), '')::integer
WHERE counter IS NULL;

-- 5. B aliases: domain_id was never written for them, so the per-(domain, business account) uniqueness was not enforced
UPDATE twin_alias a
SET domain_id = c.domain_id
FROM twin t
        JOIN twin_class c ON c.id = t.twin_class_id
WHERE t.id = a.twin_id
  AND a.twin_alias_type_id = 'B'
  AND a.domain_id IS NULL;

-- 6. M aliases share the per-domain uniqueness with D/C/S
DROP INDEX IF EXISTS twin_alias_d_c_s;
CREATE UNIQUE INDEX twin_alias_d_c_s ON twin_alias (domain_id, alias_value)
    WHERE twin_alias_type_id IN ('D', 'C', 'S', 'M');

-- 7. twin.main_alias backfill by the rules of the default generator:
--    the first non-archived alias by owner type preference (DOMAIN -> S, C, D;
--    DOMAIN_BUSINESS_ACCOUNT -> K, B, C; DOMAIN_USER -> T, D; other owner types have no aliases).
--    The preference is computed in a CTE: the UPDATE target alias can not be referenced from FROM items.
WITH alias_preference AS (
    SELECT a.twin_id,
           a.alias_value,
           array_position(CASE c.twin_class_owner_type_id
                              WHEN 'domain' THEN ARRAY['S', 'C', 'D']::varchar[]
                              WHEN 'domainBusinessAccount' THEN ARRAY['K', 'B', 'C']::varchar[]
                              WHEN 'domainUser' THEN ARRAY['T', 'D']::varchar[]
                              ELSE ARRAY[]::varchar[] END,
                          a.twin_alias_type_id) AS preference
    FROM twin_alias a
            JOIN twin t ON t.id = a.twin_id
            JOIN twin_class c ON c.id = t.twin_class_id
    WHERE a.archived = false
),
best_alias AS (
    SELECT DISTINCT ON (twin_id) twin_id, alias_value
    FROM alias_preference
    WHERE preference IS NOT NULL
    ORDER BY twin_id, preference
)
UPDATE twin t
SET main_alias = b.alias_value
FROM best_alias b
WHERE b.twin_id = t.id
  AND t.main_alias IS NULL;

-- 8. every class gets the default generator
UPDATE twin_class
SET alias_generator_featurer_id = 6401
WHERE alias_generator_featurer_id IS NULL;

ALTER TABLE twin_class ALTER COLUMN alias_generator_featurer_id SET NOT NULL;

ALTER TABLE twin_class
    ADD CONSTRAINT twin_class_alias_generator_featurer_id_fk
        FOREIGN KEY (alias_generator_featurer_id) REFERENCES featurer (id) ON UPDATE CASCADE;

-- 9. base field seed (GLOBAL_ANCESTOR class, inherited by every class) so clients can reference
--    twin.main_alias as a twin_class_field id (sort/search); typer 1329 (BaseMainAlias), twin sorter 4107 -
--    same as base_name. The application bootstrap upserts the same row (i18n included) at startup
INSERT INTO twin_class_field (id, twin_class_id, key, name_i18n_id, description_i18n_id, field_typer_featurer_id, field_typer_params, twin_sorter_featurer_id, field_initializer_featurer_id, view_permission_id, edit_permission_id, required)
VALUES ('00000000-0000-0000-0011-000000000019'::uuid, '00000000-0000-0000-0001-000000000004'::uuid, 'base_main_alias'::varchar(100), null::uuid, null::uuid, 1329::integer, null::hstore, 4107::integer, 5301::integer, null::uuid, null::uuid, false::boolean)
ON CONFLICT (id) DO NOTHING;

-- 10. the old base_aliases system field (aliases collection as a field value) is replaced by base_main_alias:
--     its typer 1329 is now FieldTyperBaseMainAlias, so the row has lost its meaning and is deleted
--     (the startup bootstrap does not delete stale rows)
DELETE FROM twin_class_field WHERE id = '00000000-0000-0000-0011-000000000014'::uuid;

-- 11. breadcrumbs stringifier: StringifierAlias + type M is replaced by the dedicated StringifierMainAlias
INSERT INTO featurer (id, featurer_type_id, class, name, description, deprecated)
VALUES (6304::integer, 63::integer,
        'org.twins.core.featurer.stringifier.StringifierMainAlias', 'MainAlias',
        'Twin main alias (twin.main_alias)',
        DEFAULT)
ON CONFLICT (id) DO NOTHING;

UPDATE face_nb001_breadcrumbs_item
SET stringifier_featurer_id = 6304, stringifier_params = null
WHERE stringifier_featurer_id = 6303;
