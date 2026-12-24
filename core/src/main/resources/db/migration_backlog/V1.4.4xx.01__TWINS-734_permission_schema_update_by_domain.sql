-- domain_business_account schema changes must rematerialize twin.permission_schema_id
-- only for twins of that business account in the same domain.
-- twin has no domain_id; the domain comes from twin_class.domain_id.

DROP FUNCTION IF EXISTS twin_permission_schema_id_update_by_dba(uuid, uuid, uuid);

CREATE OR REPLACE FUNCTION twin_permission_schema_id_update_by_dba(
    p_new_permission_schema_id uuid,
    p_old_permission_schema_id uuid,
    p_business_account_id uuid,
    p_domain_id uuid
) RETURNS void
    VOLATILE
    LANGUAGE plpgsql
AS
$$
BEGIN
    UPDATE twin t
    SET permission_schema_id = p_new_permission_schema_id
    FROM twin t2
             JOIN twin_class tc ON t2.twin_class_id = tc.id
             LEFT JOIN space s ON s.twin_id = t2.permission_schema_space_id
    WHERE t.id = t2.id
      AND t.owner_business_account_id = p_business_account_id
      AND tc.domain_id = p_domain_id
      AND t.permission_schema_id = p_old_permission_schema_id
      AND (t2.permission_schema_space_id IS NULL OR s.permission_schema_id IS NULL);
END;
$$;

DROP FUNCTION IF EXISTS domain_business_account_properties_update_on_tier_id_change(uuid);

CREATE OR REPLACE FUNCTION domain_business_account_properties_update_on_tier_id_change(p_tier_id uuid, p_domain_id uuid) RETURNS void
    VOLATILE
    LANGUAGE plpgsql
AS
$$
BEGIN
    UPDATE domain_business_account ba
    SET
        permission_schema_id = t.permission_schema_id,
        twinflow_schema_id = t.twinflow_schema_id,
        twin_class_schema_id = t.twin_class_schema_id,
        notification_schema_id = t.notification_schema_id
    FROM tier t
    WHERE ba.tier_id = p_tier_id
      AND ba.domain_id = p_domain_id
      AND t.id = p_tier_id;
END;
$$;

CREATE OR REPLACE FUNCTION domain_business_account_after_update_wrapper() RETURNS trigger
    LANGUAGE plpgsql
AS
$$
BEGIN
    IF OLD.permission_schema_id IS DISTINCT FROM NEW.permission_schema_id AND NEW.permission_schema_id IS NOT NULL THEN
        PERFORM twin_permission_schema_id_update_by_dba(
            NEW.permission_schema_id,
            OLD.permission_schema_id,
            NEW.business_account_id,
            NEW.domain_id
        );
    END IF;
    IF OLD.tier_id IS DISTINCT FROM NEW.tier_id THEN
        PERFORM domain_business_account_properties_update_on_tier_id_change(NEW.tier_id, NEW.domain_id);
    END IF;

    RETURN NEW;
END;
$$;
