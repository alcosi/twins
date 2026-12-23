-- Follow-up to TWINS-974: keep hot counter rows locked only for a short reservation.
-- 1. twin_class.twin_counter is incremented/decremented instead of recounted with COUNT(*).
-- 2. D alias numbers move to domain_alias_register so attachment deletes that update the
--    domain row do not block alias reservation. domain.alias_counter is dropped after the copy.
--    Storage counters stay on domain for reads.

-- ---------------------------------------------------------------------------
-- twin_class.twin_counter: delta maintenance
-- ---------------------------------------------------------------------------

DROP FUNCTION IF EXISTS update_twin_class_twin_counter(UUID);

CREATE OR REPLACE FUNCTION update_twin_class_twin_counter(p_twin_class_id UUID, p_delta INT)
    RETURNS VOID AS
$$
BEGIN
    IF p_twin_class_id IS NULL OR p_delta IS NULL OR p_delta = 0 THEN
        RETURN;
    END IF;

    UPDATE twin_class
    SET twin_counter = GREATEST(COALESCE(twin_counter, 0) + p_delta, 0)
    WHERE id = p_twin_class_id;
END;
$$ LANGUAGE plpgsql;

-- Full recount for repair / reconciliation. Not used by the row triggers.
CREATE OR REPLACE FUNCTION recount_twin_class_twin_counter(p_twin_class_id UUID)
    RETURNS VOID AS
$$
DECLARE
    v_twin_count INT;
BEGIN
    IF p_twin_class_id IS NULL THEN
        RETURN;
    END IF;

    SELECT COUNT(*)
    INTO v_twin_count
    FROM twin
    WHERE twin_class_id = p_twin_class_id;

    UPDATE twin_class
    SET twin_counter = COALESCE(v_twin_count, 0)
    WHERE id = p_twin_class_id;
END;
$$ LANGUAGE plpgsql;

CREATE OR REPLACE FUNCTION twin_after_insert_wrapper() RETURNS trigger
    LANGUAGE plpgsql
AS
$$
BEGIN
    RAISE NOTICE 'Process insert for: %', new.id;
    PERFORM hierarchyUpdateTreeHard(new.id, hierarchyDetectTree(new.id));

    IF NEW.assigner_user_id IS NOT NULL THEN
        PERFORM set_config('app.user_group_involve_by_assignee_propagation_trigger', 'on', true);
        PERFORM user_group_involve_by_assignee_propagation(NEW.assigner_user_id, null, NEW.twin_class_id, null, NEW.twin_status_id, null, NEW.owner_business_account_id);
        PERFORM set_config('app.user_group_involve_by_assignee_propagation_trigger', 'off', true);
    END IF;

    IF NEW.head_twin_id IS NOT NULL THEN
        PERFORM update_twin_head_direct_children_counter(NEW.head_twin_id);
    END IF;

    IF NEW.twin_class_id IS NOT NULL THEN
        PERFORM update_twin_class_twin_counter(NEW.twin_class_id, 1);
    END IF;

    PERFORM twin_last_change_after_insert(NEW.id);

    RETURN NEW;
END;
$$;

CREATE OR REPLACE FUNCTION twin_after_update_wrapper() RETURNS trigger
    LANGUAGE plpgsql
AS
$$
BEGIN
    IF NEW.assigner_user_id IS DISTINCT FROM OLD.assigner_user_id
           OR NEW.twin_class_id IS DISTINCT FROM OLD.twin_class_id
           OR NEW.twin_status_id IS DISTINCT FROM OLD.twin_status_id THEN
        PERFORM set_config('app.user_group_involve_by_assignee_propagation_trigger', 'on', true);
        PERFORM user_group_involve_by_assignee_propagation(NEW.assigner_user_id, OLD.assigner_user_id, NEW.twin_class_id, OLD.twin_class_id, NEW.twin_status_id, OLD.twin_status_id, NEW.owner_business_account_id);
        PERFORM set_config('app.user_group_involve_by_assignee_propagation_trigger', 'off', true);
    END IF;

    IF OLD.head_twin_id IS DISTINCT FROM NEW.head_twin_id THEN
        RAISE NOTICE 'Process update for: %', new.id;
        PERFORM hierarchyUpdateTreeSoft(new.id, public.hierarchyDetectTree(new.id));

        IF OLD.head_twin_id IS NOT NULL THEN
            PERFORM update_twin_head_direct_children_counter(OLD.head_twin_id);
        END IF;
        IF NEW.head_twin_id IS NOT NULL THEN
            PERFORM update_twin_head_direct_children_counter(NEW.head_twin_id);
        END IF;
    END IF;

    IF OLD.twin_class_id IS DISTINCT FROM NEW.twin_class_id THEN
        IF OLD.twin_class_id IS NOT NULL THEN
            PERFORM update_twin_class_twin_counter(OLD.twin_class_id, -1);
        END IF;
        IF NEW.twin_class_id IS NOT NULL THEN
            PERFORM update_twin_class_twin_counter(NEW.twin_class_id, 1);
        END IF;
    END IF;

    PERFORM twin_last_change_after_update(
        NEW.id,
        OLD.name, NEW.name,
        OLD.description, NEW.description,
        OLD.external_id, NEW.external_id,
        OLD.owner_user_id, NEW.owner_user_id,
        OLD.assigner_user_id, NEW.assigner_user_id,
        OLD.created_by_user_id, NEW.created_by_user_id,
        OLD.head_twin_id, NEW.head_twin_id,
        OLD.twin_status_id, NEW.twin_status_id
    );

    RETURN NEW;
END;
$$;

CREATE OR REPLACE FUNCTION twin_after_delete_wrapper() RETURNS trigger
    LANGUAGE plpgsql
AS
$$
BEGIN
    IF OLD.assigner_user_id IS NOT NULL THEN
        PERFORM set_config('app.user_group_involve_by_assignee_propagation_trigger', 'on', true);
        PERFORM user_group_involve_by_assignee_propagation(null, OLD.assigner_user_id, null, OLD.twin_class_id, null, OLD.twin_status_id, OLD.owner_business_account_id);
        PERFORM set_config('app.user_group_involve_by_assignee_propagation_trigger', 'off', true);
    END IF;

    IF OLD.head_twin_id IS NOT NULL THEN
        PERFORM update_twin_head_direct_children_counter(OLD.head_twin_id);
    END IF;

    IF OLD.twin_class_id IS NOT NULL THEN
        PERFORM update_twin_class_twin_counter(OLD.twin_class_id, -1);
    END IF;

    RETURN OLD;
END;
$$;

-- ---------------------------------------------------------------------------
-- D alias register: reservation no longer updates the domain row
-- ---------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS domain_alias_register (
    domain_id UUID PRIMARY KEY
        REFERENCES domain (id),
    alias_counter INTEGER NOT NULL DEFAULT 0
);

INSERT INTO domain_alias_register (domain_id, alias_counter)
SELECT id, COALESCE(alias_counter, 0)
FROM domain
ON CONFLICT (domain_id) DO NOTHING;

ALTER TABLE domain DROP COLUMN IF EXISTS alias_counter;

CREATE OR REPLACE FUNCTION domain_after_insert_wrapper() RETURNS trigger
    LANGUAGE plpgsql
AS
$$
BEGIN
    INSERT INTO domain_alias_register (domain_id, alias_counter)
    VALUES (NEW.id, 0)
    ON CONFLICT (domain_id) DO NOTHING;
    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS domain_after_insert_wrapper_trigger ON domain;
CREATE TRIGGER domain_after_insert_wrapper_trigger
    AFTER INSERT
    ON domain
    FOR EACH ROW
EXECUTE PROCEDURE domain_after_insert_wrapper();
