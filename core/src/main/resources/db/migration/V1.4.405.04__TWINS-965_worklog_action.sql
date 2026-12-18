-- Worklog action machinery, mirroring twin_comment_action* (comment) tables:
-- per-twin-class self restrictions and alien permission/validator protection for worklog actions.
-- Unlike comments (8 actions), worklog has only EDIT and DELETE.

-- 1. Action dictionary
CREATE TABLE IF NOT EXISTS worklog_action
(
    id varchar(20) NOT NULL,
    CONSTRAINT worklog_action_pk PRIMARY KEY (id)
);

INSERT INTO worklog_action (id) VALUES ('EDIT'), ('DELETE') ON CONFLICT DO NOTHING;

-- 2. Self actions restriction (author editing/deleting own entry)
CREATE TABLE IF NOT EXISTS worklog_action_self
(
    id                          uuid        NOT NULL,
    twin_class_id               uuid        NOT NULL,
    restrict_worklog_action_id  varchar(20) NOT NULL,
    CONSTRAINT worklog_action_self_pk PRIMARY KEY (id),
    CONSTRAINT worklog_action_self_twin_class_id_fk FOREIGN KEY (twin_class_id) REFERENCES twin_class (id),
    CONSTRAINT worklog_action_self_worklog_action_id_fk FOREIGN KEY (restrict_worklog_action_id) REFERENCES worklog_action (id)
);
CREATE INDEX IF NOT EXISTS worklog_action_self_twin_class_id_index ON worklog_action_self (twin_class_id);
CREATE INDEX IF NOT EXISTS worklog_action_self_restrict_worklog_action_id_index ON worklog_action_self (restrict_worklog_action_id);

-- 3. Alien actions protected by permission
CREATE TABLE IF NOT EXISTS worklog_action_alien_permission
(
    id                uuid        NOT NULL,
    twin_class_id     uuid        NOT NULL,
    worklog_action_id varchar(20) NOT NULL,
    permission_id     uuid        NOT NULL,
    CONSTRAINT worklog_action_alien_permission_pk PRIMARY KEY (id),
    CONSTRAINT worklog_action_alien_permission_twin_class_id_fk FOREIGN KEY (twin_class_id) REFERENCES twin_class (id) ON UPDATE CASCADE,
    CONSTRAINT worklog_action_alien_permission_worklog_action_id_fk FOREIGN KEY (worklog_action_id) REFERENCES worklog_action (id) ON UPDATE CASCADE,
    CONSTRAINT worklog_action_alien_permission_permission_id_fk FOREIGN KEY (permission_id) REFERENCES permission (id) ON UPDATE CASCADE
);
CREATE INDEX IF NOT EXISTS worklog_action_alien_permission_twin_class_id_index ON worklog_action_alien_permission (twin_class_id);
CREATE INDEX IF NOT EXISTS worklog_action_alien_permission_worklog_action_id_index ON worklog_action_alien_permission (worklog_action_id);
CREATE INDEX IF NOT EXISTS worklog_action_alien_permission_permission_id_index ON worklog_action_alien_permission (permission_id);

-- 4. Alien actions protected by validator rules
CREATE TABLE IF NOT EXISTS worklog_action_alien_validator_rule
(
    id                   uuid        NOT NULL,
    twin_class_id        uuid        NOT NULL,
    worklog_action_id    varchar(20) NOT NULL,
    "order"              integer     DEFAULT 1,
    active               boolean     DEFAULT true NOT NULL,
    twin_validator_set_id uuid,
    CONSTRAINT worklog_action_alien_validator_rule_pk PRIMARY KEY (id),
    CONSTRAINT worklog_action_alien_validator_rule_twin_class_id_fk FOREIGN KEY (twin_class_id) REFERENCES twin_class (id) ON UPDATE CASCADE,
    CONSTRAINT worklog_action_alien_validator_rule_worklog_action_id_fk FOREIGN KEY (worklog_action_id) REFERENCES worklog_action (id) ON UPDATE CASCADE,
    CONSTRAINT worklog_action_alien_validator_rule_twin_validator_set_id_fk FOREIGN KEY (twin_validator_set_id) REFERENCES twin_validator_set (id)
);
CREATE INDEX IF NOT EXISTS worklog_action_alien_validator_rule_twin_class_id_index ON worklog_action_alien_validator_rule (twin_class_id);
CREATE INDEX IF NOT EXISTS worklog_action_alien_validator_rule_worklog_action_id_index ON worklog_action_alien_validator_rule (worklog_action_id);
CREATE INDEX IF NOT EXISTS worklog_action_alien_validator_rule_twin_validator_set_id_index ON worklog_action_alien_validator_rule (twin_validator_set_id);

-- 5. twin_validator_set usage counter wiring (extends V1.4.350.02 machinery to the new referencing
--    table; no backfill needed — the table is empty at creation). Wrapper-functions pattern per
--    docs/db_trigger_functions_convention.md, delegating to the existing twin_validator_set_usage_adjust.
CREATE OR REPLACE FUNCTION worklog_action_alien_validator_rule_after_insert_wrapper() RETURNS trigger AS $$
BEGIN
    PERFORM twin_validator_set_usage_adjust(NEW.twin_validator_set_id, 1);
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE OR REPLACE FUNCTION worklog_action_alien_validator_rule_after_update_wrapper() RETURNS trigger AS $$
BEGIN
    IF NEW.twin_validator_set_id IS DISTINCT FROM OLD.twin_validator_set_id THEN
        PERFORM twin_validator_set_usage_adjust(OLD.twin_validator_set_id, -1);
        PERFORM twin_validator_set_usage_adjust(NEW.twin_validator_set_id, 1);
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE OR REPLACE FUNCTION worklog_action_alien_validator_rule_after_delete_wrapper() RETURNS trigger AS $$
BEGIN
    PERFORM twin_validator_set_usage_adjust(OLD.twin_validator_set_id, -1);
    RETURN OLD;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER worklog_action_alien_validator_rule_after_insert_wrapper_trigger
    AFTER INSERT ON worklog_action_alien_validator_rule
    FOR EACH ROW EXECUTE FUNCTION worklog_action_alien_validator_rule_after_insert_wrapper();
CREATE TRIGGER worklog_action_alien_validator_rule_after_update_wrapper_trigger
    AFTER UPDATE ON worklog_action_alien_validator_rule
    FOR EACH ROW EXECUTE FUNCTION worklog_action_alien_validator_rule_after_update_wrapper();
CREATE TRIGGER worklog_action_alien_validator_rule_after_delete_wrapper_trigger
    AFTER DELETE ON worklog_action_alien_validator_rule
    FOR EACH ROW EXECUTE FUNCTION worklog_action_alien_validator_rule_after_delete_wrapper();
