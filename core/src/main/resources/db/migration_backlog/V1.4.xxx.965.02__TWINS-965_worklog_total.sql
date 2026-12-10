-- Worklog: twin.worklog_total — trigger-maintained SUM of worklog.minutes_spent per twin.
-- Wrapper-functions pattern per docs/conventions/db_trigger_functions_convention.md: one wrapper per
-- operation, business logic delegated to a dedicated procedure that recounts the twin from scratch
-- (self-healing, same approach as twin_class_direct_children_counters_update).
-- The wrappers/triggers are STATEMENT-level with transition tables: a statement touching K worklog
-- rows of one twin produces exactly one recount per distinct twin instead of K row-level recounts —
-- no hot-row churn on bulk imports. The recount itself stays, keeping the self-healing property.
-- No backfill needed: worklog is created empty in V1.4.xxx.965.01.

ALTER TABLE twin
    ADD COLUMN IF NOT EXISTS worklog_total BIGINT NOT NULL DEFAULT 0;

-- Recalculate the worklog total for one twin
CREATE OR REPLACE FUNCTION twin_worklog_total_update(p_twin_id UUID)
    RETURNS VOID AS
$$
BEGIN
    IF p_twin_id IS NULL THEN
        RETURN;
    END IF;

    UPDATE twin t
    SET worklog_total = COALESCE((SELECT SUM(w.minutes_spent) FROM worklog w WHERE w.twin_id = p_twin_id), 0)
    WHERE t.id = p_twin_id;
END;
$$ LANGUAGE plpgsql;

-- statement-level: one pass over the distinct twins the statement touched
CREATE OR REPLACE FUNCTION worklog_after_insert_wrapper() RETURNS trigger
    LANGUAGE plpgsql
AS
$$
BEGIN
    PERFORM twin_worklog_total_update(inserted.twin_id)
    FROM (SELECT DISTINCT twin_id FROM new_rows) inserted;
    RETURN NULL; -- AFTER STATEMENT trigger: return value is ignored
END;
$$;

CREATE OR REPLACE FUNCTION worklog_after_update_wrapper() RETURNS trigger
    LANGUAGE plpgsql
AS
$$
BEGIN
    -- Statement-level replacement of "AFTER UPDATE OF minutes_spent, twin_id" (transition tables
    -- cannot be combined with a column list): recount only the twins whose rows actually changed
    -- minutes_spent or moved between twins — description/logged_at-only edits and same-value writes
    -- change no totals. Manual drift repair: SELECT twin_worklog_total_update(twin_id).
    -- UNION dedups a twin both left and entered within one statement.
    PERFORM twin_worklog_total_update(touched.twin_id)
    FROM (
        SELECT n.twin_id
        FROM new_rows n JOIN old_rows o ON o.id = n.id
        WHERE n.minutes_spent IS DISTINCT FROM o.minutes_spent
           OR n.twin_id IS DISTINCT FROM o.twin_id
        UNION
        SELECT o.twin_id
        FROM new_rows n JOIN old_rows o ON o.id = n.id
        WHERE n.twin_id IS DISTINCT FROM o.twin_id
    ) touched;
    RETURN NULL; -- AFTER STATEMENT trigger: return value is ignored
END;
$$;

-- delete is handled on purpose: without it the total would leak deleted minutes
CREATE OR REPLACE FUNCTION worklog_after_delete_wrapper() RETURNS trigger
    LANGUAGE plpgsql
AS
$$
BEGIN
    PERFORM twin_worklog_total_update(deleted.twin_id)
    FROM (SELECT DISTINCT twin_id FROM old_rows) deleted;
    RETURN NULL; -- AFTER STATEMENT trigger: return value is ignored
END;
$$;

DROP TRIGGER IF EXISTS worklog_after_insert_wrapper_trigger ON worklog;
CREATE TRIGGER worklog_after_insert_wrapper_trigger
    AFTER INSERT ON worklog
    REFERENCING NEW TABLE AS new_rows
    FOR EACH STATEMENT
    EXECUTE FUNCTION worklog_after_insert_wrapper();

DROP TRIGGER IF EXISTS worklog_after_update_wrapper_trigger ON worklog;
CREATE TRIGGER worklog_after_update_wrapper_trigger
    AFTER UPDATE ON worklog
    REFERENCING NEW TABLE AS new_rows OLD TABLE AS old_rows
    FOR EACH STATEMENT
    EXECUTE FUNCTION worklog_after_update_wrapper();

DROP TRIGGER IF EXISTS worklog_after_delete_wrapper_trigger ON worklog;
CREATE TRIGGER worklog_after_delete_wrapper_trigger
    AFTER DELETE ON worklog
    REFERENCING OLD TABLE AS old_rows
    FOR EACH STATEMENT
    EXECUTE FUNCTION worklog_after_delete_wrapper();
