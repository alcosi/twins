-- TWINS-992: class-scoped per-field EDIT permission + validation rules.
-- An inherited field is a single twin_class_field row shared by the whole class subtree (base fields are the
-- deepest case: GLOBAL_ANCESTOR -> every class), so per-class editability config needs the class dimension.
-- Replaces twin_class_field.edit_permission_id. See ai/plans/TWINS-992-plan.md.

-- 1. twin_class_field_action_validation_rule: scope rules per class.
--    A row with twin_class_id = GLOBAL_ANCESTOR (00000000-0000-0000-0001-000000000004) is the global default.
ALTER TABLE twin_class_field_action_validation_rule ADD COLUMN IF NOT EXISTS twin_class_id uuid;
UPDATE twin_class_field_action_validation_rule r
   SET twin_class_id = f.twin_class_id
  FROM twin_class_field f
 WHERE r.twin_class_field_id = f.id
   AND r.twin_class_id IS NULL;
ALTER TABLE twin_class_field_action_validation_rule ALTER COLUMN twin_class_id SET NOT NULL;
ALTER TABLE twin_class_field_action_validation_rule
    ADD CONSTRAINT twin_class_field_action_validation_rule_twin_class_fk
    FOREIGN KEY (twin_class_id) REFERENCES twin_class(id) ON UPDATE CASCADE ON DELETE CASCADE;
DROP INDEX IF EXISTS twin_class_field_action_validation_rule_order_uniq;
CREATE UNIQUE INDEX IF NOT EXISTS twin_class_field_action_validation_rule_order_uniq
    ON twin_class_field_action_validation_rule (twin_class_id, twin_class_field_id, twin_class_field_action_id, "order");
CREATE INDEX IF NOT EXISTS twin_class_field_action_validation_rule_twin_class_idx
    ON twin_class_field_action_validation_rule (twin_class_id);

-- 2. twin_class_field_permission: class-scoped edit permission for fields (all fields, base fields included).
--    edit_permission_id NULL = explicitly no permission gate: a child class can relax an ancestor restriction.
--    Resolution walks the extends chain, nearest class with a row wins (mirrors twin_action_permission usage).
CREATE TABLE IF NOT EXISTS twin_class_field_permission (
    id uuid NOT NULL,
    twin_class_id uuid NOT NULL REFERENCES twin_class(id) ON UPDATE CASCADE ON DELETE CASCADE,
    twin_class_field_id uuid NOT NULL REFERENCES twin_class_field(id) ON UPDATE CASCADE ON DELETE CASCADE,
    edit_permission_id uuid REFERENCES permission(id) ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT twin_class_field_permission_pk PRIMARY KEY (id)
);
CREATE UNIQUE INDEX IF NOT EXISTS twin_class_field_permission_uniq
    ON twin_class_field_permission (twin_class_id, twin_class_field_id);
CREATE INDEX IF NOT EXISTS twin_class_field_permission_field_idx
    ON twin_class_field_permission (twin_class_field_id);

-- 3. Data migration: each column value becomes a row on the field's own class
--    (identical resolution for regular fields; base-field rows would act as a global default).
INSERT INTO twin_class_field_permission (id, twin_class_id, twin_class_field_id, edit_permission_id)
SELECT uuid_generate_v4(), f.twin_class_id, f.id, f.edit_permission_id
  FROM twin_class_field f
 WHERE f.edit_permission_id IS NOT NULL;

-- 4. Drop the replaced column. Audited: the 9 historical migrations mentioning edit_permission_id either
--    target the twin_class column (deprecated by V1.4.297.02) or are one-shot INSERTs - no live view or
--    function references twin_class_field.edit_permission_id; PG drops the column index automatically.
ALTER TABLE twin_class_field DROP COLUMN IF EXISTS edit_permission_id;
