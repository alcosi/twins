-- twin.main_alias + alias generator featurer on twin_class + twin_alias.counter
--
-- twin.main_alias            : the alias produced by the twin class alias generator featurer (also in SHORT mode of the twin DTO)
-- twin_class.alias_generator_featurer_id : AliasGenerator featurer (mandatory), params in alias_generator_params (hstore)
-- twin_alias.counter         : the number allocated by the counter for this alias (D: domain, C: twin_class, B: BA+class, S: space)
-- twin_alias type 'M'        : row storing a custom main alias value when it differs from every allocated system alias
--                             (stored under twin_alias_d_c_s, i.e. unique per domain; the main alias itself may be any
--                             system alias value, so its uniqueness scope follows the source alias: B - domain + BA, D/C/S - domain)
-- space alias                : single S register per space (space.alias_counter), every twin inside the space gets the
--                             next number regardless of the class owner type; the space twin itself gets no S alias.
--                             T/K types are retired (single register makes the per-owner-type scopes unnecessary)
-- space rows                 : backfilled for the space twins that already exist (nothing created them before)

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
        'Main alias = the first suitable system alias: S (twin in an alias space), then DOMAIN -> C, D; DOMAIN_BUSINESS_ACCOUNT -> B, C; DOMAIN_USER -> D',
        DEFAULT)
ON CONFLICT (id) DO NOTHING;

-- 3. alias type dictionary
INSERT INTO twin_alias_type (alias_type_id, description)
VALUES ('M', 'Row storing a main alias value produced by the twin class alias generator when it differs from every allocated system alias (unique per domain, stored together with D/C/S)')
ON CONFLICT ON CONSTRAINT twin_alias_type_pk DO NOTHING;

UPDATE twin_alias_type SET description = 'Space alias: one sequential register per space (space.alias_counter), every twin inside the space gets the next number regardless of the class owner type (unique per domain)' WHERE alias_type_id = 'S';

-- T/K are retired with the single S register; the rows stay because of the twin_alias FK on possible legacy rows
UPDATE twin_alias_type SET description = 'Retired: the space alias uses the single S register (row kept for legacy data)' WHERE alias_type_id IN ('T', 'K');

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

-- 6. space alias register: the legacy domain_alias_counter was the S register, so it seeds space.alias_counter;
--    the two legacy per-owner-type counters are dropped (one register, the owner type does not matter)
UPDATE space SET alias_counter = GREATEST(coalesce(alias_counter, 0), coalesce(domain_alias_counter, 0));

alter table space drop column if exists domain_alias_counter;
alter table space drop column if exists business_account_alias_counter;

-- 7. M aliases share the per-domain uniqueness with D/C/S; T/K indexes are gone with the types
DROP INDEX IF EXISTS twin_alias_d_c_s;
CREATE UNIQUE INDEX twin_alias_d_c_s ON twin_alias (domain_id, alias_value)
    WHERE twin_alias_type_id IN ('D', 'C', 'S', 'M');

DROP INDEX IF EXISTS twin_alias_t;

DROP INDEX IF EXISTS twin_alias_b_k;
CREATE UNIQUE INDEX twin_alias_b_k ON twin_alias (domain_id, business_account_id, alias_value)
    WHERE twin_alias_type_id = 'B';

-- 8. twin.main_alias backfill by the rules of the default generator:
--    the first non-archived alias by preference (S first for every owner type, then DOMAIN -> C, D;
--    DOMAIN_BUSINESS_ACCOUNT -> B, C; DOMAIN_USER -> D; other owner types have no aliases).
--    The preference is computed in a CTE: the UPDATE target alias can not be referenced from FROM items.
WITH alias_preference AS (
    SELECT a.twin_id,
           a.alias_value,
           array_position(CASE c.twin_class_owner_type_id
                              WHEN 'domain' THEN ARRAY['S', 'C', 'D']::varchar[]
                              WHEN 'domainBusinessAccount' THEN ARRAY['S', 'B', 'C']::varchar[]
                              WHEN 'domainUser' THEN ARRAY['S', 'D']::varchar[]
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

-- 9. space register rows of the space twins that already exist. Nothing created them before (that is why the S
--    register never worked), while the application now relies on "every space twin has its row":
--    SpaceService.createSpaces creates it together with the twin and TwinService.loadAliasSpace fails on a gap.
--    A space twin is a twin of a class with alias_space = true (same rule as hierarchydetecttree).
--    The key follows SpaceService.spaceKey: the main alias of the space twin when it is its D or C alias, else its
--    D alias (not archived first), else the full id in hex. S aliases are unique per domain, so a B alias or a
--    custom generator value can not be the key, and no slice of the id is unique either (v7 ids of one millisecond
--    share their prefix, seeded id ranges differ in one segment only). alias_counter takes its default (0): no S
--    alias could be allocated for a space without a register row. Idempotent: an existing row is kept as is
INSERT INTO space (twin_id, key)
SELECT t.id,
       COALESCE(
               CASE WHEN t.main_alias IN (d.alias_value, c.alias_value) THEN t.main_alias END,
               d.alias_value,
               upper(replace(t.id::text, '-', '')))
FROM twin t
         JOIN twin_class tc ON tc.id = t.twin_class_id
         LEFT JOIN LATERAL (
             SELECT a.alias_value
             FROM twin_alias a
             WHERE a.twin_id = t.id
               AND a.twin_alias_type_id = 'D'
             ORDER BY a.archived, a.created_at DESC
             LIMIT 1) d ON true
         LEFT JOIN LATERAL (
             SELECT a.alias_value
             FROM twin_alias a
             WHERE a.twin_id = t.id
               AND a.twin_alias_type_id = 'C'
             ORDER BY a.archived, a.created_at DESC
             LIMIT 1) c ON true
WHERE tc.alias_space = true
ON CONFLICT (twin_id) DO NOTHING;

-- 10. every class gets the default generator
UPDATE twin_class
SET alias_generator_featurer_id = 6401
WHERE alias_generator_featurer_id IS NULL;

ALTER TABLE twin_class ALTER COLUMN alias_generator_featurer_id SET NOT NULL;

ALTER TABLE twin_class
    ADD CONSTRAINT twin_class_alias_generator_featurer_id_fk
        FOREIGN KEY (alias_generator_featurer_id) REFERENCES featurer (id) ON UPDATE CASCADE;

-- 11. the base_aliases system field (00000000-0000-0000-0011-000000000014, GLOBAL_ANCESTOR, inherited by every
--     class) is retargeted in place to the twin main alias: key renamed, sorter 4107 as for base_name;
--     typer 1329 stays - FieldTyperBaseAliasesField was renamed to FieldTyperBaseMainAlias with the same featurer id.
--     Name/description i18n text is refreshed by the startup bootstrap
UPDATE twin_class_field
SET key = 'base_main_alias', twin_sorter_featurer_id = 4107, field_initializer_featurer_id = 5301
WHERE id = '00000000-0000-0000-0011-000000000014'::uuid;

-- 12. breadcrumbs stringifier: StringifierAlias + type M is replaced by the dedicated StringifierMainAlias
INSERT INTO featurer (id, featurer_type_id, class, name, description, deprecated)
VALUES (6304::integer, 63::integer,
        'org.twins.core.featurer.stringifier.StringifierMainAlias', 'MainAlias',
        'Twin main alias (twin.main_alias)',
        DEFAULT)
ON CONFLICT (id) DO NOTHING;

UPDATE face_nb001_breadcrumbs_item
SET stringifier_featurer_id = 6304, stringifier_params = null
WHERE stringifier_featurer_id = 6303;

-- 13. menu item business key is dropped: FE builds the navigation link from twinDTO.mainAlias
--     of the postponed target twin (see FaceNB001MenuItem2TwinMode)
alter table face_nb001_menu_item drop column if exists key;
