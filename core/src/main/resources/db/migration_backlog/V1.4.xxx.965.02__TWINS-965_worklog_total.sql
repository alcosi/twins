-- Worklog: twin.worklog_total — trigger-maintained SUM of worklog.minutes_spent per twin.
-- Wrapper-functions pattern per docs/db_trigger_functions_convention.md: one wrapper per operation,
-- business logic delegated to a dedicated procedure that recounts the twin from scratch
-- (self-healing, same approach as twin_class_direct_children_counters_update).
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

CREATE OR REPLACE FUNCTION worklog_after_insert_wrapper() RETURNS trigger
    LANGUAGE plpgsql
AS
$$
BEGIN
    PERFORM twin_worklog_total_update(NEW.twin_id);
    RETURN NEW;
END;
$$;

CREATE OR REPLACE FUNCTION worklog_after_update_wrapper() RETURNS trigger
    LANGUAGE plpgsql
AS
$$
BEGIN
    PERFORM twin_worklog_total_update(NEW.twin_id);
    -- log moved to another twin: recalc the source twin as well
    IF NEW.twin_id IS DISTINCT FROM OLD.twin_id THEN
        PERFORM twin_worklog_total_update(OLD.twin_id);
    END IF;
    RETURN NEW;
END;
$$;

-- delete is handled on purpose: without it the total would leak deleted minutes
CREATE OR REPLACE FUNCTION worklog_after_delete_wrapper() RETURNS trigger
    LANGUAGE plpgsql
AS
$$
BEGIN
    PERFORM twin_worklog_total_update(OLD.twin_id);
    RETURN OLD;
END;
$$;

CREATE TRIGGER worklog_after_insert_wrapper_trigger
    AFTER INSERT ON worklog
    FOR EACH ROW
EXECUTE FUNCTION worklog_after_insert_wrapper();

-- fires only when the total-relevant columns change (description/logged_at edits skip the recount)
CREATE TRIGGER worklog_after_update_wrapper_trigger
    AFTER UPDATE OF minutes_spent, twin_id ON worklog
    FOR EACH ROW
EXECUTE FUNCTION worklog_after_update_wrapper();

CREATE TRIGGER worklog_after_delete_wrapper_trigger
    AFTER DELETE ON worklog
    FOR EACH ROW
EXECUTE FUNCTION worklog_after_delete_wrapper();
