-- TWINS-974: move twin_class alias and instance counters off the class row.
-- C reservation updates twin_class_alias_register. Twin insert/delete triggers update
-- twin_class_counter_register. twin_class itself is no longer locked by those counters.

CREATE TABLE IF NOT EXISTS twin_class_alias_register (
    twin_class_id UUID PRIMARY KEY
        REFERENCES twin_class (id) ON DELETE CASCADE,
    alias_counter INTEGER NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS twin_class_counter_register (
    twin_class_id UUID PRIMARY KEY
        REFERENCES twin_class (id) ON DELETE CASCADE,
    twin_counter INTEGER NOT NULL DEFAULT 0
);

INSERT INTO twin_class_alias_register (twin_class_id, alias_counter)
SELECT id, COALESCE(domain_alias_counter, 0)
FROM twin_class
ON CONFLICT (twin_class_id) DO NOTHING;

INSERT INTO twin_class_counter_register (twin_class_id, twin_counter)
SELECT id, COALESCE(twin_counter, 0)
FROM twin_class
ON CONFLICT (twin_class_id) DO NOTHING;

CREATE OR REPLACE FUNCTION update_twin_class_twin_counter(p_twin_class_id UUID, p_delta INT)
    RETURNS VOID AS
$$
BEGIN
    IF p_twin_class_id IS NULL OR p_delta IS NULL OR p_delta = 0 THEN
        RETURN;
    END IF;

    UPDATE twin_class_counter_register
    SET twin_counter = GREATEST(COALESCE(twin_counter, 0) + p_delta, 0)
    WHERE twin_class_id = p_twin_class_id;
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

    UPDATE twin_class_counter_register
    SET twin_counter = COALESCE(v_twin_count, 0)
    WHERE twin_class_id = p_twin_class_id;
END;
$$ LANGUAGE plpgsql;

CREATE OR REPLACE FUNCTION twin_class_after_insert_wrapper() RETURNS trigger
    LANGUAGE plpgsql
AS
$$
BEGIN
    INSERT INTO twin_class_alias_register (twin_class_id, alias_counter)
    VALUES (NEW.id, 0)
    ON CONFLICT (twin_class_id) DO NOTHING;

    INSERT INTO twin_class_counter_register (twin_class_id, twin_counter)
    VALUES (NEW.id, 0)
    ON CONFLICT (twin_class_id) DO NOTHING;

    -- Call tree update on insert when extends_twin_class_id is set
    PERFORM hierarchy_twin_class_extends_process_tree_update(old, new, TG_OP);
    PERFORM twin_class_has_segments_check(new.head_twin_class_id);

    -- Update direct children counters for parents
    IF NEW.extends_twin_class_id IS NOT NULL THEN
        PERFORM update_direct_children_counters(NEW.extends_twin_class_id, 'extends');
    END IF;

    IF NEW.head_twin_class_id IS NOT NULL THEN
        PERFORM update_direct_children_counters(NEW.head_twin_class_id, 'head');
    END IF;

    RETURN NEW;
END;
$$;

ALTER TABLE twin_class DROP COLUMN IF EXISTS domain_alias_counter;
ALTER TABLE twin_class DROP COLUMN IF EXISTS twin_counter;
