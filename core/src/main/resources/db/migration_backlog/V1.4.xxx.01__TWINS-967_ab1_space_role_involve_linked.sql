-- Space-role involvement over twin_link.
-- A rule copies membership of a source space role onto a target space role of a linked twin.
-- Membership stays row-based on space_role_user; involves_count / added_manually keep auto
-- and manual grants independent. Domain configuration of concrete rules is out of scope.

INSERT INTO i18n_type (id, name) VALUES ('spaceRoleInvolveLinkedName', 'Space role involve linked name')
    ON CONFLICT ON CONSTRAINT i18n_type_pk DO NOTHING;
INSERT INTO i18n_type (id, name) VALUES ('spaceRoleInvolveLinkedDescription', 'Space role involve linked description')
    ON CONFLICT ON CONSTRAINT i18n_type_pk DO NOTHING;

ALTER TABLE space_role_user
    ADD COLUMN IF NOT EXISTS involves_count integer NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS added_manually boolean NOT NULL DEFAULT true;

UPDATE space_role_user
SET involves_count = 0,
    added_manually = true
WHERE involves_count IS DISTINCT FROM 0
   OR added_manually IS DISTINCT FROM true;

CREATE INDEX IF NOT EXISTS idx_space_role_user_involves_count
    ON space_role_user (involves_count);

CREATE TABLE IF NOT EXISTS space_role_involve_linked
(
    id                              uuid         NOT NULL
        CONSTRAINT space_role_involve_linked_pk PRIMARY KEY,
    propagation_by_space_role_id    uuid         NOT NULL
        CONSTRAINT space_role_involve_linked_propagation_by_space_role_id_fk
            REFERENCES space_role
            ON UPDATE CASCADE ON DELETE CASCADE,
    link_id                         uuid         NOT NULL
        CONSTRAINT space_role_involve_linked_link_id_fk
            REFERENCES link
            ON UPDATE CASCADE ON DELETE CASCADE,
    forward_else_backward           boolean      NOT NULL,
    space_role_id                   uuid         NOT NULL
        CONSTRAINT space_role_involve_linked_space_role_id_fk
            REFERENCES space_role
            ON UPDATE CASCADE ON DELETE CASCADE,
    name_i18n_id                    uuid         NOT NULL
        CONSTRAINT space_role_involve_linked_name_i18n_id_fk
            REFERENCES i18n
            ON UPDATE CASCADE ON DELETE RESTRICT,
    description_i18n_id             uuid
        CONSTRAINT space_role_involve_linked_description_i18n_id_fk
            REFERENCES i18n
            ON UPDATE CASCADE ON DELETE RESTRICT,
    created_by_user_id              uuid         NOT NULL
        CONSTRAINT space_role_involve_linked_created_by_user_id_fk
            REFERENCES "user"
            ON UPDATE CASCADE ON DELETE CASCADE,
    created_at                      timestamp    DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX IF NOT EXISTS uidx_space_role_involve_linked
    ON space_role_involve_linked (propagation_by_space_role_id, link_id, forward_else_backward, space_role_id);

CREATE INDEX IF NOT EXISTS idx_space_role_involve_linked_propagation_by_space_role_id
    ON space_role_involve_linked (propagation_by_space_role_id);
CREATE INDEX IF NOT EXISTS idx_space_role_involve_linked_link_id
    ON space_role_involve_linked (link_id);
CREATE INDEX IF NOT EXISTS idx_space_role_involve_linked_space_role_id
    ON space_role_involve_linked (space_role_id);
CREATE INDEX IF NOT EXISTS idx_space_role_involve_linked_name_i18n_id
    ON space_role_involve_linked (name_i18n_id);
CREATE INDEX IF NOT EXISTS idx_space_role_involve_linked_description_i18n_id
    ON space_role_involve_linked (description_i18n_id);
CREATE INDEX IF NOT EXISTS idx_space_role_involve_linked_created_by_user_id
    ON space_role_involve_linked (created_by_user_id);

-- ---------------------------------------------------------------------------
-- helpers
-- ---------------------------------------------------------------------------

CREATE OR REPLACE FUNCTION twin_class_is_or_extends(p_class_id uuid, p_base_id uuid)
    RETURNS boolean
    LANGUAGE plpgsql
    STABLE
AS
$$
DECLARE
    v_current uuid := p_class_id;
    v_guard   int  := 0;
BEGIN
    IF p_class_id IS NULL OR p_base_id IS NULL THEN
        RETURN false;
    END IF;
    WHILE v_current IS NOT NULL LOOP
        IF v_current = p_base_id THEN
            RETURN true;
        END IF;
        SELECT extends_twin_class_id INTO v_current FROM twin_class WHERE id = v_current;
        v_guard := v_guard + 1;
        IF v_guard > 64 THEN
            RETURN false;
        END IF;
    END LOOP;
    RETURN false;
END;
$$;

CREATE OR REPLACE FUNCTION twin_class_matches_link_end(p_class_id uuid, p_end_class_id uuid, p_inheritable boolean)
    RETURNS boolean
    LANGUAGE plpgsql
    STABLE
AS
$$
BEGIN
    IF p_inheritable THEN
        RETURN twin_class_is_or_extends(p_class_id, p_end_class_id);
    END IF;
    RETURN p_class_id = p_end_class_id;
END;
$$;

CREATE OR REPLACE FUNCTION twin_class_is_space(p_class_id uuid)
    RETURNS boolean
    LANGUAGE sql
    STABLE
AS
$$
SELECT COALESCE(permission_schema_space, false)
           OR COALESCE(twinflow_schema_space, false)
           OR COALESCE(twin_class_schema_space, false)
           OR COALESCE(alias_space, false)
FROM twin_class
WHERE id = p_class_id;
$$;

-- Permission spaces are spaces even when the class is not an alias space
-- and therefore has no row in the space register.
CREATE OR REPLACE FUNCTION twin_is_space(p_twin_id uuid)
    RETURNS boolean
    LANGUAGE sql
    STABLE
AS
$$
SELECT COALESCE(twin_class_is_space(t.twin_class_id), false)
FROM twin t
WHERE t.id = p_twin_id;
$$;

CREATE OR REPLACE FUNCTION space_role_involve_linked_source_class_id(
    p_link_id uuid,
    p_forward_else_backward boolean
) RETURNS uuid
    LANGUAGE sql
    STABLE
AS
$$
SELECT CASE WHEN p_forward_else_backward THEN src_twin_class_id ELSE dst_twin_class_id END
FROM link
WHERE id = p_link_id;
$$;

CREATE OR REPLACE FUNCTION space_role_involve_linked_target_class_id(
    p_link_id uuid,
    p_forward_else_backward boolean
) RETURNS uuid
    LANGUAGE sql
    STABLE
AS
$$
SELECT CASE WHEN p_forward_else_backward THEN dst_twin_class_id ELSE src_twin_class_id END
FROM link
WHERE id = p_link_id;
$$;

CREATE OR REPLACE FUNCTION space_role_involve_linked_source_inheritable(
    p_link_id uuid,
    p_forward_else_backward boolean
) RETURNS boolean
    LANGUAGE sql
    STABLE
AS
$$
SELECT CASE WHEN p_forward_else_backward THEN src_twin_class_inheritable ELSE dst_twin_class_inheritable END
FROM link
WHERE id = p_link_id;
$$;

CREATE OR REPLACE FUNCTION space_role_involve_linked_target_inheritable(
    p_link_id uuid,
    p_forward_else_backward boolean
) RETURNS boolean
    LANGUAGE sql
    STABLE
AS
$$
SELECT CASE WHEN p_forward_else_backward THEN dst_twin_class_inheritable ELSE src_twin_class_inheritable END
FROM link
WHERE id = p_link_id;
$$;

CREATE OR REPLACE FUNCTION space_role_involve_linked_has_cycle(
    p_rule_id uuid,
    p_source_role_id uuid,
    p_target_role_id uuid
) RETURNS boolean
    LANGUAGE plpgsql
    STABLE
AS
$$
DECLARE
    v_found boolean;
BEGIN
    IF p_source_role_id = p_target_role_id THEN
        RETURN true;
    END IF;

    WITH RECURSIVE walk AS (
        SELECT r.space_role_id AS role_id, 1 AS depth
        FROM space_role_involve_linked r
        WHERE r.propagation_by_space_role_id = p_target_role_id
          AND (p_rule_id IS NULL OR r.id <> p_rule_id)
        UNION
        SELECT r.space_role_id, w.depth + 1
        FROM space_role_involve_linked r
                 JOIN walk w ON r.propagation_by_space_role_id = w.role_id
        WHERE w.depth < 32
          AND (p_rule_id IS NULL OR r.id <> p_rule_id)
    )
    SELECT EXISTS(SELECT 1 FROM walk WHERE role_id = p_source_role_id) INTO v_found;

    RETURN COALESCE(v_found, false);
END;
$$;

CREATE OR REPLACE FUNCTION space_role_involve_linked_validate(
    p_rule_id uuid,
    p_source_role_id uuid,
    p_link_id uuid,
    p_forward_else_backward boolean,
    p_target_role_id uuid
) RETURNS void
    LANGUAGE plpgsql
AS
$$
DECLARE
    v_source_class_id          uuid;
    v_target_class_id          uuid;
    v_source_domain_id         uuid;
    v_target_domain_id         uuid;
    v_link_domain_id           uuid;
    v_source_ba_id             uuid;
    v_target_ba_id             uuid;
    v_link_source_class_id     uuid;
    v_link_target_class_id     uuid;
    v_link_source_inheritable  boolean;
    v_link_target_inheritable  boolean;
BEGIN
    IF p_source_role_id IS NULL OR p_link_id IS NULL OR p_forward_else_backward IS NULL OR p_target_role_id IS NULL THEN
        RAISE EXCEPTION 'space_role_involve_linked requires source role, link, direction and target role';
    END IF;

    SELECT sr.twin_class_id, tc.domain_id, sr.business_account_id
    INTO v_source_class_id, v_source_domain_id, v_source_ba_id
    FROM space_role sr
             JOIN twin_class tc ON tc.id = sr.twin_class_id
    WHERE sr.id = p_source_role_id;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'source space role not found: %', p_source_role_id;
    END IF;

    SELECT sr.twin_class_id, tc.domain_id, sr.business_account_id
    INTO v_target_class_id, v_target_domain_id, v_target_ba_id
    FROM space_role sr
             JOIN twin_class tc ON tc.id = sr.twin_class_id
    WHERE sr.id = p_target_role_id;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'target space role not found: %', p_target_role_id;
    END IF;

    SELECT l.domain_id INTO v_link_domain_id FROM link l WHERE l.id = p_link_id;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'link not found: %', p_link_id;
    END IF;

    IF v_source_domain_id IS DISTINCT FROM v_target_domain_id
        OR v_source_domain_id IS DISTINCT FROM v_link_domain_id THEN
        RAISE EXCEPTION 'space_role_involve_linked roles and link must belong to the same domain';
    END IF;

    IF v_source_ba_id IS NOT NULL AND v_target_ba_id IS NOT NULL AND v_source_ba_id IS DISTINCT FROM v_target_ba_id THEN
        RAISE EXCEPTION 'space_role_involve_linked roles belong to different business accounts';
    END IF;

    IF NOT COALESCE(twin_class_is_space(v_source_class_id), false)
        OR NOT COALESCE(twin_class_is_space(v_target_class_id), false) THEN
        RAISE EXCEPTION 'space_role_involve_linked requires space classes on both roles';
    END IF;

    v_link_source_class_id := space_role_involve_linked_source_class_id(p_link_id, p_forward_else_backward);
    v_link_target_class_id := space_role_involve_linked_target_class_id(p_link_id, p_forward_else_backward);
    v_link_source_inheritable := COALESCE(space_role_involve_linked_source_inheritable(p_link_id, p_forward_else_backward), false);
    v_link_target_inheritable := COALESCE(space_role_involve_linked_target_inheritable(p_link_id, p_forward_else_backward), false);

    IF NOT twin_class_matches_link_end(v_source_class_id, v_link_source_class_id, v_link_source_inheritable) THEN
        RAISE EXCEPTION 'source space role class does not match the link source end';
    END IF;
    IF NOT twin_class_matches_link_end(v_target_class_id, v_link_target_class_id, v_link_target_inheritable) THEN
        RAISE EXCEPTION 'target space role class does not match the link target end';
    END IF;

    IF space_role_involve_linked_has_cycle(p_rule_id, p_source_role_id, p_target_role_id) THEN
        RAISE EXCEPTION 'space_role_involve_linked cycle detected';
    END IF;
END;
$$;

CREATE OR REPLACE FUNCTION space_role_user_add_involved(
    p_twin_id uuid,
    p_space_role_id uuid,
    p_user_id uuid
) RETURNS void
    LANGUAGE plpgsql
AS
$$
BEGIN
    IF current_setting('app.space_role_involve_linked_trigger', true) IS DISTINCT FROM 'on' THEN
        RAISE EXCEPTION 'Function can be called only from trigger';
    END IF;

    INSERT INTO space_role_user (id, twin_id, space_role_id, user_id, created_by_user_id, involves_count, added_manually)
    VALUES (uuid_generate_v7_custom(), p_twin_id, p_space_role_id, p_user_id,
            '00000000-0000-0000-0000-000000000000', 1, false)
    ON CONFLICT (twin_id, space_role_id, user_id)
        DO UPDATE SET involves_count = space_role_user.involves_count + 1;
END;
$$;

CREATE OR REPLACE FUNCTION space_role_user_remove_involved(
    p_twin_id uuid,
    p_space_role_id uuid,
    p_user_id uuid
) RETURNS void
    LANGUAGE plpgsql
AS
$$
DECLARE
    v_count      integer;
    v_manual     boolean;
    v_id         uuid;
    v_prev_force text;
BEGIN
    IF current_setting('app.space_role_involve_linked_trigger', true) IS DISTINCT FROM 'on' THEN
        RAISE EXCEPTION 'Function can be called only from trigger';
    END IF;

    SELECT id, involves_count, added_manually
    INTO v_id, v_count, v_manual
    FROM space_role_user
    WHERE twin_id = p_twin_id
      AND space_role_id = p_space_role_id
      AND user_id = p_user_id
    FOR UPDATE;

    IF NOT FOUND THEN
        RETURN;
    END IF;

    v_count := GREATEST(COALESCE(v_count, 0) - 1, 0);
    UPDATE space_role_user SET involves_count = v_count WHERE id = v_id;

    IF v_count = 0 AND NOT COALESCE(v_manual, false) THEN
        v_prev_force := current_setting('app.space_role_involve_linked_force_delete', true);
        PERFORM set_config('app.space_role_involve_linked_force_delete', 'on', true);
        DELETE FROM space_role_user WHERE id = v_id;
        PERFORM set_config('app.space_role_involve_linked_force_delete', COALESCE(v_prev_force, 'off'), true);
    END IF;
END;
$$;

-- Count how many active rule/link paths currently involve this user into the target role.
CREATE OR REPLACE FUNCTION space_role_involve_linked_expected_count(
    p_twin_id uuid,
    p_space_role_id uuid,
    p_user_id uuid
) RETURNS integer
    LANGUAGE plpgsql
    STABLE
AS
$$
DECLARE
    v_count             integer := 0;
    v_rule              space_role_involve_linked%ROWTYPE;
    v_link              twin_link%ROWTYPE;
    v_source_twin_id    uuid;
    v_target_twin_id    uuid;
    v_source_class_id   uuid;
    v_target_class_id   uuid;
    v_source_role_class uuid;
    v_target_role_class uuid;
    v_source_inh        boolean;
    v_target_inh        boolean;
BEGIN
    FOR v_rule IN
        SELECT * FROM space_role_involve_linked WHERE space_role_id = p_space_role_id
        LOOP
            SELECT twin_class_id INTO v_source_role_class FROM space_role WHERE id = v_rule.propagation_by_space_role_id;
            SELECT twin_class_id INTO v_target_role_class FROM space_role WHERE id = v_rule.space_role_id;
            v_source_inh := COALESCE(space_role_involve_linked_source_inheritable(v_rule.link_id, v_rule.forward_else_backward), false);
            v_target_inh := COALESCE(space_role_involve_linked_target_inheritable(v_rule.link_id, v_rule.forward_else_backward), false);

            FOR v_link IN
                SELECT * FROM twin_link WHERE link_id = v_rule.link_id
                LOOP
                    IF v_rule.forward_else_backward THEN
                        v_source_twin_id := v_link.src_twin_id;
                        v_target_twin_id := v_link.dst_twin_id;
                    ELSE
                        v_source_twin_id := v_link.dst_twin_id;
                        v_target_twin_id := v_link.src_twin_id;
                    END IF;

                    IF v_target_twin_id IS DISTINCT FROM p_twin_id THEN
                        CONTINUE;
                    END IF;
                    IF NOT COALESCE(twin_is_space(v_source_twin_id), false)
                        OR NOT COALESCE(twin_is_space(v_target_twin_id), false) THEN
                        CONTINUE;
                    END IF;

                    SELECT twin_class_id INTO v_source_class_id FROM twin WHERE id = v_source_twin_id;
                    SELECT twin_class_id INTO v_target_class_id FROM twin WHERE id = v_target_twin_id;

                    IF v_source_class_id IS DISTINCT FROM v_source_role_class
                        AND NOT (v_source_inh AND twin_class_is_or_extends(v_source_class_id, v_source_role_class)) THEN
                        CONTINUE;
                    END IF;
                    IF v_target_class_id IS DISTINCT FROM v_target_role_class
                        AND NOT (v_target_inh AND twin_class_is_or_extends(v_target_class_id, v_target_role_class)) THEN
                        CONTINUE;
                    END IF;

                    IF EXISTS(
                        SELECT 1 FROM space_role_user
                        WHERE twin_id = v_source_twin_id
                          AND space_role_id = v_rule.propagation_by_space_role_id
                          AND user_id = p_user_id
                    ) THEN
                        v_count := v_count + 1;
                    END IF;
                END LOOP;
        END LOOP;

    RETURN v_count;
END;
$$;

-- Set membership to the recomputed involvement count. Safe to call repeatedly.
CREATE OR REPLACE FUNCTION space_role_involve_linked_sync_membership(
    p_twin_id uuid,
    p_space_role_id uuid,
    p_user_id uuid
) RETURNS void
    LANGUAGE plpgsql
AS
$$
DECLARE
    v_expected   integer;
    v_id         uuid;
    v_count      integer;
    v_manual     boolean;
    v_prev_auto  text;
    v_prev_force text;
BEGIN
    IF current_setting('app.space_role_involve_linked_trigger', true) IS DISTINCT FROM 'on' THEN
        RAISE EXCEPTION 'Function can be called only from trigger';
    END IF;

    v_expected := space_role_involve_linked_expected_count(p_twin_id, p_space_role_id, p_user_id);

    SELECT id, involves_count, added_manually
    INTO v_id, v_count, v_manual
    FROM space_role_user
    WHERE twin_id = p_twin_id
      AND space_role_id = p_space_role_id
      AND user_id = p_user_id
    FOR UPDATE;

    IF NOT FOUND THEN
        IF v_expected <= 0 THEN
            RETURN;
        END IF;
        v_prev_auto := current_setting('app.space_role_involve_linked_auto', true);
        PERFORM set_config('app.space_role_involve_linked_auto', 'on', true);
        INSERT INTO space_role_user (id, twin_id, space_role_id, user_id, created_by_user_id, involves_count, added_manually)
        VALUES (uuid_generate_v7_custom(), p_twin_id, p_space_role_id, p_user_id,
                '00000000-0000-0000-0000-000000000000', v_expected, false);
        PERFORM set_config('app.space_role_involve_linked_auto', COALESCE(v_prev_auto, 'off'), true);
        RETURN;
    END IF;

    IF COALESCE(v_count, 0) IS DISTINCT FROM v_expected THEN
        UPDATE space_role_user SET involves_count = v_expected WHERE id = v_id;
    END IF;

    IF v_expected = 0 AND NOT COALESCE(v_manual, false) THEN
        v_prev_force := current_setting('app.space_role_involve_linked_force_delete', true);
        PERFORM set_config('app.space_role_involve_linked_force_delete', 'on', true);
        DELETE FROM space_role_user WHERE id = v_id;
        PERFORM set_config('app.space_role_involve_linked_force_delete', COALESCE(v_prev_force, 'off'), true);
    END IF;
END;
$$;

CREATE OR REPLACE FUNCTION space_role_involve_linked_apply_rule(
    p_rule_id uuid,
    p_src_twin_id uuid,
    p_dst_twin_id uuid,
    p_user_id uuid,
    p_add boolean
) RETURNS void
    LANGUAGE plpgsql
AS
$$
DECLARE
    v_rule              space_role_involve_linked%ROWTYPE;
    v_source_twin_id    uuid;
    v_target_twin_id    uuid;
    v_source_class_id   uuid;
    v_target_class_id   uuid;
    v_source_role_class uuid;
    v_target_role_class uuid;
    v_source_inh        boolean;
    v_target_inh        boolean;
    v_user_id           uuid;
BEGIN
    SELECT * INTO v_rule FROM space_role_involve_linked WHERE id = p_rule_id;
    IF NOT FOUND THEN
        RETURN;
    END IF;

    IF v_rule.forward_else_backward THEN
        v_source_twin_id := p_src_twin_id;
        v_target_twin_id := p_dst_twin_id;
    ELSE
        v_source_twin_id := p_dst_twin_id;
        v_target_twin_id := p_src_twin_id;
    END IF;

    IF NOT COALESCE(twin_is_space(v_source_twin_id), false)
        OR NOT COALESCE(twin_is_space(v_target_twin_id), false) THEN
        RETURN;
    END IF;

    SELECT twin_class_id INTO v_source_class_id FROM twin WHERE id = v_source_twin_id;
    SELECT twin_class_id INTO v_target_class_id FROM twin WHERE id = v_target_twin_id;
    SELECT twin_class_id INTO v_source_role_class FROM space_role WHERE id = v_rule.propagation_by_space_role_id;
    SELECT twin_class_id INTO v_target_role_class FROM space_role WHERE id = v_rule.space_role_id;

    v_source_inh := COALESCE(space_role_involve_linked_source_inheritable(v_rule.link_id, v_rule.forward_else_backward), false);
    v_target_inh := COALESCE(space_role_involve_linked_target_inheritable(v_rule.link_id, v_rule.forward_else_backward), false);

    IF v_source_class_id IS DISTINCT FROM v_source_role_class
        AND NOT (v_source_inh AND twin_class_is_or_extends(v_source_class_id, v_source_role_class)) THEN
        RETURN;
    END IF;
    IF v_target_class_id IS DISTINCT FROM v_target_role_class
        AND NOT (v_target_inh AND twin_class_is_or_extends(v_target_class_id, v_target_role_class)) THEN
        RETURN;
    END IF;

    IF p_user_id IS NOT NULL THEN
        PERFORM space_role_involve_linked_sync_membership(v_target_twin_id, v_rule.space_role_id, p_user_id);
        RETURN;
    END IF;

    FOR v_user_id IN
        SELECT user_id
        FROM space_role_user
        WHERE twin_id = v_source_twin_id
          AND space_role_id = v_rule.propagation_by_space_role_id
        UNION
        SELECT user_id
        FROM space_role_user
        WHERE twin_id = v_target_twin_id
          AND space_role_id = v_rule.space_role_id
        LOOP
            PERFORM space_role_involve_linked_sync_membership(v_target_twin_id, v_rule.space_role_id, v_user_id);
        END LOOP;
END;
$$;

CREATE OR REPLACE FUNCTION space_role_involve_linked_apply_link(
    p_link_id uuid,
    p_src_twin_id uuid,
    p_dst_twin_id uuid,
    p_add boolean
) RETURNS void
    LANGUAGE plpgsql
AS
$$
DECLARE
    v_rule_id uuid;
BEGIN
    FOR v_rule_id IN
        SELECT id FROM space_role_involve_linked WHERE link_id = p_link_id
        LOOP
            PERFORM space_role_involve_linked_apply_rule(v_rule_id, p_src_twin_id, p_dst_twin_id, NULL, p_add);
        END LOOP;
END;
$$;

CREATE OR REPLACE FUNCTION space_role_involve_linked_backfill_rule(p_rule_id uuid)
    RETURNS void
    LANGUAGE plpgsql
AS
$$
DECLARE
    v_rule space_role_involve_linked%ROWTYPE;
    v_link twin_link%ROWTYPE;
BEGIN
    SELECT * INTO v_rule FROM space_role_involve_linked WHERE id = p_rule_id;
    IF NOT FOUND THEN
        RETURN;
    END IF;

    FOR v_link IN
        SELECT * FROM twin_link WHERE link_id = v_rule.link_id
        LOOP
            PERFORM space_role_involve_linked_apply_rule(p_rule_id, v_link.src_twin_id, v_link.dst_twin_id, NULL, true);
        END LOOP;
END;
$$;

CREATE OR REPLACE FUNCTION space_role_involve_linked_unbackfill_rule(
    p_rule_id uuid,
    p_source_role_id uuid,
    p_link_id uuid,
    p_forward_else_backward boolean,
    p_target_role_id uuid
) RETURNS void
    LANGUAGE plpgsql
AS
$$
DECLARE
    v_link          twin_link%ROWTYPE;
    v_source_twin   uuid;
    v_target_twin   uuid;
    v_user_id       uuid;
BEGIN
    FOR v_link IN
        SELECT * FROM twin_link WHERE link_id = p_link_id
        LOOP
            IF p_forward_else_backward THEN
                v_source_twin := v_link.src_twin_id;
                v_target_twin := v_link.dst_twin_id;
            ELSE
                v_source_twin := v_link.dst_twin_id;
                v_target_twin := v_link.src_twin_id;
            END IF;

            FOR v_user_id IN
                SELECT user_id
                FROM space_role_user
                WHERE twin_id = v_source_twin
                  AND space_role_id = p_source_role_id
                UNION
                SELECT user_id
                FROM space_role_user
                WHERE twin_id = v_target_twin
                  AND space_role_id = p_target_role_id
                LOOP
                    PERFORM space_role_involve_linked_sync_membership(v_target_twin, p_target_role_id, v_user_id);
                END LOOP;
        END LOOP;
END;
$$;

CREATE OR REPLACE FUNCTION space_role_involve_linked_propagate_membership(
    p_twin_id uuid,
    p_space_role_id uuid,
    p_user_id uuid,
    p_add boolean
) RETURNS void
    LANGUAGE plpgsql
AS
$$
DECLARE
    v_depth integer;
    v_rule  space_role_involve_linked%ROWTYPE;
    v_link  twin_link%ROWTYPE;
BEGIN
    v_depth := COALESCE(NULLIF(current_setting('app.space_role_involve_linked_depth', true), ''), '0')::integer;
    IF v_depth >= 32 THEN
        RAISE EXCEPTION 'space_role_involve_linked propagation depth exceeded';
    END IF;
    PERFORM set_config('app.space_role_involve_linked_depth', (v_depth + 1)::text, true);

    FOR v_rule IN
        SELECT * FROM space_role_involve_linked WHERE propagation_by_space_role_id = p_space_role_id
        LOOP
            IF v_rule.forward_else_backward THEN
                FOR v_link IN
                    SELECT * FROM twin_link WHERE link_id = v_rule.link_id AND src_twin_id = p_twin_id
                    LOOP
                        PERFORM space_role_involve_linked_apply_rule(v_rule.id, v_link.src_twin_id, v_link.dst_twin_id, p_user_id, p_add);
                    END LOOP;
            ELSE
                FOR v_link IN
                    SELECT * FROM twin_link WHERE link_id = v_rule.link_id AND dst_twin_id = p_twin_id
                    LOOP
                        PERFORM space_role_involve_linked_apply_rule(v_rule.id, v_link.src_twin_id, v_link.dst_twin_id, p_user_id, p_add);
                    END LOOP;
            END IF;
        END LOOP;

    PERFORM set_config('app.space_role_involve_linked_depth', v_depth::text, true);
END;
$$;

CREATE OR REPLACE FUNCTION space_role_involve_linked_reinit()
    RETURNS void
    LANGUAGE plpgsql
AS
$$
DECLARE
    v_rule_id uuid;
BEGIN
    PERFORM set_config('app.space_role_involve_linked_trigger', 'on', true);
    PERFORM set_config('app.space_role_involve_linked_skip_propagate', 'on', true);
    PERFORM set_config('app.space_role_involve_linked_force_delete', 'on', true);

    -- Drop auto-only memberships, then clear remaining counters before rebuild.
    DELETE FROM space_role_user WHERE added_manually = false;
    UPDATE space_role_user SET involves_count = 0 WHERE involves_count <> 0;

    PERFORM set_config('app.space_role_involve_linked_force_delete', 'off', true);
    PERFORM set_config('app.space_role_involve_linked_auto', 'on', true);

    -- skip_propagate stays on: each rule backfills itself, chained inserts must not increment twice.
    FOR v_rule_id IN SELECT id FROM space_role_involve_linked LOOP
            PERFORM space_role_involve_linked_backfill_rule(v_rule_id);
        END LOOP;

    PERFORM set_config('app.space_role_involve_linked_skip_propagate', 'off', true);
    PERFORM set_config('app.space_role_involve_linked_auto', 'off', true);
    PERFORM set_config('app.space_role_involve_linked_trigger', 'off', true);
END;
$$;

-- ---------------------------------------------------------------------------
-- space_role_user membership flags
-- ---------------------------------------------------------------------------

CREATE OR REPLACE FUNCTION space_role_user_before_insert_wrapper()
    RETURNS trigger
    LANGUAGE plpgsql
AS
$$
BEGIN
    IF current_setting('app.space_role_involve_linked_auto', true) = 'on' THEN
        NEW.added_manually := false;
        NEW.involves_count := GREATEST(COALESCE(NEW.involves_count, 0), 1);
    ELSE
        NEW.added_manually := COALESCE(NEW.added_manually, true);
        NEW.involves_count := COALESCE(NEW.involves_count, 0);
    END IF;
    RETURN NEW;
END;
$$;

CREATE OR REPLACE FUNCTION space_role_user_before_update_wrapper()
    RETURNS trigger
    LANGUAGE plpgsql
AS
$$
BEGIN
    -- Counter is owned by involvement triggers. Manual membership is promoted by Java / this wrapper.
    IF current_setting('app.space_role_involve_linked_trigger', true) IS DISTINCT FROM 'on'
        AND NEW.involves_count IS DISTINCT FROM OLD.involves_count THEN
        NEW.involves_count := OLD.involves_count;
    END IF;
    RETURN NEW;
END;
$$;

CREATE OR REPLACE FUNCTION space_role_user_before_delete_wrapper()
    RETURNS trigger
    LANGUAGE plpgsql
AS
$$
BEGIN
    IF current_setting('app.space_role_involve_linked_force_delete', true) = 'on' THEN
        RETURN OLD;
    END IF;
    IF COALESCE(OLD.involves_count, 0) > 0 THEN
        UPDATE space_role_user
        SET added_manually = false
        WHERE id = OLD.id;
        RETURN NULL;
    END IF;
    RETURN OLD;
END;
$$;

CREATE OR REPLACE FUNCTION space_role_user_after_insert_wrapper()
    RETURNS trigger
    LANGUAGE plpgsql
AS
$$
DECLARE
    v_prev_perm    text := current_setting('app.permission_mater_space_user_by_space_role_user_trigger', true);
    v_prev_involve text := current_setting('app.space_role_involve_linked_trigger', true);
    v_prev_auto    text := current_setting('app.space_role_involve_linked_auto', true);
BEGIN
    PERFORM set_config('app.permission_mater_space_user_by_space_role_user_trigger', 'on', true);
    PERFORM permission_mater_space_user_by_space_role_user_insert(NEW.twin_id, NEW.space_role_id, NEW.user_id);
    PERFORM set_config('app.permission_mater_space_user_by_space_role_user_trigger', COALESCE(v_prev_perm, 'off'), true);

    IF current_setting('app.space_role_involve_linked_skip_propagate', true) IS DISTINCT FROM 'on' THEN
        PERFORM set_config('app.space_role_involve_linked_trigger', 'on', true);
        PERFORM set_config('app.space_role_involve_linked_auto', 'on', true);
        PERFORM space_role_involve_linked_propagate_membership(NEW.twin_id, NEW.space_role_id, NEW.user_id, true);
        PERFORM set_config('app.space_role_involve_linked_auto', COALESCE(v_prev_auto, 'off'), true);
        PERFORM set_config('app.space_role_involve_linked_trigger', COALESCE(v_prev_involve, 'off'), true);
    END IF;
    RETURN NEW;
END;
$$;

CREATE OR REPLACE FUNCTION space_role_user_after_update_wrapper()
    RETURNS trigger
    LANGUAGE plpgsql
AS
$$
DECLARE
    v_prev_perm    text := current_setting('app.permission_mater_space_user_by_space_role_user_trigger', true);
    v_prev_involve text := current_setting('app.space_role_involve_linked_trigger', true);
    v_prev_auto    text := current_setting('app.space_role_involve_linked_auto', true);
BEGIN
    IF NEW.twin_id IS DISTINCT FROM OLD.twin_id
        OR NEW.user_id IS DISTINCT FROM OLD.user_id
        OR NEW.space_role_id IS DISTINCT FROM OLD.space_role_id THEN
        PERFORM set_config('app.permission_mater_space_user_by_space_role_user_trigger', 'on', true);
        PERFORM permission_mater_space_user_by_space_role_user_insert(NEW.twin_id, NEW.space_role_id, NEW.user_id);
        PERFORM permission_mater_space_user_by_space_role_user_delete(OLD.twin_id, OLD.space_role_id, OLD.user_id);
        PERFORM set_config('app.permission_mater_space_user_by_space_role_user_trigger', COALESCE(v_prev_perm, 'off'), true);

        IF current_setting('app.space_role_involve_linked_skip_propagate', true) IS DISTINCT FROM 'on' THEN
            PERFORM set_config('app.space_role_involve_linked_trigger', 'on', true);
            PERFORM set_config('app.space_role_involve_linked_auto', 'on', true);
            PERFORM space_role_involve_linked_propagate_membership(OLD.twin_id, OLD.space_role_id, OLD.user_id, false);
            PERFORM space_role_involve_linked_propagate_membership(NEW.twin_id, NEW.space_role_id, NEW.user_id, true);
            PERFORM set_config('app.space_role_involve_linked_auto', COALESCE(v_prev_auto, 'off'), true);
            PERFORM set_config('app.space_role_involve_linked_trigger', COALESCE(v_prev_involve, 'off'), true);
        END IF;
    END IF;
    RETURN NEW;
END;
$$;

CREATE OR REPLACE FUNCTION space_role_user_after_delete_wrapper()
    RETURNS trigger
    LANGUAGE plpgsql
AS
$$
DECLARE
    v_prev_perm    text := current_setting('app.permission_mater_space_user_by_space_role_user_trigger', true);
    v_prev_involve text := current_setting('app.space_role_involve_linked_trigger', true);
    v_prev_auto    text := current_setting('app.space_role_involve_linked_auto', true);
BEGIN
    PERFORM set_config('app.permission_mater_space_user_by_space_role_user_trigger', 'on', true);
    PERFORM permission_mater_space_user_by_space_role_user_delete(OLD.twin_id, OLD.space_role_id, OLD.user_id);
    PERFORM set_config('app.permission_mater_space_user_by_space_role_user_trigger', COALESCE(v_prev_perm, 'off'), true);

    IF current_setting('app.space_role_involve_linked_skip_propagate', true) IS DISTINCT FROM 'on' THEN
        PERFORM set_config('app.space_role_involve_linked_trigger', 'on', true);
        PERFORM set_config('app.space_role_involve_linked_auto', 'on', true);
        PERFORM space_role_involve_linked_propagate_membership(OLD.twin_id, OLD.space_role_id, OLD.user_id, false);
        PERFORM set_config('app.space_role_involve_linked_auto', COALESCE(v_prev_auto, 'off'), true);
        PERFORM set_config('app.space_role_involve_linked_trigger', COALESCE(v_prev_involve, 'off'), true);
    END IF;
    RETURN OLD;
END;
$$;

DROP TRIGGER IF EXISTS space_role_user_before_insert_wrapper_trigger ON space_role_user;
CREATE TRIGGER space_role_user_before_insert_wrapper_trigger
    BEFORE INSERT ON space_role_user
    FOR EACH ROW
EXECUTE PROCEDURE space_role_user_before_insert_wrapper();

DROP TRIGGER IF EXISTS space_role_user_before_update_wrapper_trigger ON space_role_user;
CREATE TRIGGER space_role_user_before_update_wrapper_trigger
    BEFORE UPDATE ON space_role_user
    FOR EACH ROW
EXECUTE PROCEDURE space_role_user_before_update_wrapper();

DROP TRIGGER IF EXISTS space_role_user_before_delete_wrapper_trigger ON space_role_user;
CREATE TRIGGER space_role_user_before_delete_wrapper_trigger
    BEFORE DELETE ON space_role_user
    FOR EACH ROW
EXECUTE PROCEDURE space_role_user_before_delete_wrapper();

-- after wrappers already exist; functions above replace their bodies

-- Auto insert must be marked before the row is written.
CREATE OR REPLACE FUNCTION space_role_user_add_involved(
    p_twin_id uuid,
    p_space_role_id uuid,
    p_user_id uuid
) RETURNS void
    LANGUAGE plpgsql
AS
$$
DECLARE
    v_prev_auto text := current_setting('app.space_role_involve_linked_auto', true);
BEGIN
    IF current_setting('app.space_role_involve_linked_trigger', true) IS DISTINCT FROM 'on' THEN
        RAISE EXCEPTION 'Function can be called only from trigger';
    END IF;

    PERFORM set_config('app.space_role_involve_linked_auto', 'on', true);
    INSERT INTO space_role_user (id, twin_id, space_role_id, user_id, created_by_user_id, involves_count, added_manually)
    VALUES (uuid_generate_v7_custom(), p_twin_id, p_space_role_id, p_user_id,
            '00000000-0000-0000-0000-000000000000', 1, false)
    ON CONFLICT (twin_id, space_role_id, user_id)
        DO UPDATE SET involves_count = space_role_user.involves_count + 1;
    PERFORM set_config('app.space_role_involve_linked_auto', COALESCE(v_prev_auto, 'off'), true);
END;
$$;

-- ---------------------------------------------------------------------------
-- twin_link wrappers (fold relation-twin delete into the after-delete wrapper)
-- ---------------------------------------------------------------------------

CREATE OR REPLACE FUNCTION twin_link_after_insert_wrapper()
    RETURNS trigger
    LANGUAGE plpgsql
AS
$$
DECLARE
    v_prev_involve text := current_setting('app.space_role_involve_linked_trigger', true);
    v_prev_auto    text := current_setting('app.space_role_involve_linked_auto', true);
BEGIN
    PERFORM set_config('app.space_role_involve_linked_trigger', 'on', true);
    PERFORM set_config('app.space_role_involve_linked_auto', 'on', true);
    PERFORM space_role_involve_linked_apply_link(NEW.link_id, NEW.src_twin_id, NEW.dst_twin_id, true);
    PERFORM set_config('app.space_role_involve_linked_auto', COALESCE(v_prev_auto, 'off'), true);
    PERFORM set_config('app.space_role_involve_linked_trigger', COALESCE(v_prev_involve, 'off'), true);
    RETURN NEW;
END;
$$;

CREATE OR REPLACE FUNCTION twin_link_after_update_wrapper()
    RETURNS trigger
    LANGUAGE plpgsql
AS
$$
DECLARE
    v_prev_involve text := current_setting('app.space_role_involve_linked_trigger', true);
    v_prev_auto    text := current_setting('app.space_role_involve_linked_auto', true);
BEGIN
    IF NEW.link_id IS DISTINCT FROM OLD.link_id
        OR NEW.src_twin_id IS DISTINCT FROM OLD.src_twin_id
        OR NEW.dst_twin_id IS DISTINCT FROM OLD.dst_twin_id THEN
        PERFORM set_config('app.space_role_involve_linked_trigger', 'on', true);
        PERFORM set_config('app.space_role_involve_linked_auto', 'on', true);
        PERFORM space_role_involve_linked_apply_link(OLD.link_id, OLD.src_twin_id, OLD.dst_twin_id, false);
        PERFORM space_role_involve_linked_apply_link(NEW.link_id, NEW.src_twin_id, NEW.dst_twin_id, true);
        PERFORM set_config('app.space_role_involve_linked_auto', COALESCE(v_prev_auto, 'off'), true);
        PERFORM set_config('app.space_role_involve_linked_trigger', COALESCE(v_prev_involve, 'off'), true);
    END IF;
    RETURN NEW;
END;
$$;

CREATE OR REPLACE FUNCTION twin_link_after_delete_wrapper()
    RETURNS trigger
    LANGUAGE plpgsql
AS
$$
DECLARE
    v_prev_involve text := current_setting('app.space_role_involve_linked_trigger', true);
    v_prev_auto    text := current_setting('app.space_role_involve_linked_auto', true);
BEGIN
    PERFORM set_config('app.space_role_involve_linked_trigger', 'on', true);
    PERFORM set_config('app.space_role_involve_linked_auto', 'on', true);
    PERFORM space_role_involve_linked_apply_link(OLD.link_id, OLD.src_twin_id, OLD.dst_twin_id, false);
    PERFORM set_config('app.space_role_involve_linked_auto', COALESCE(v_prev_auto, 'off'), true);
    PERFORM set_config('app.space_role_involve_linked_trigger', COALESCE(v_prev_involve, 'off'), true);

    IF OLD.relation_twin_id IS NOT NULL THEN
        DELETE FROM twin WHERE id = OLD.relation_twin_id;
    END IF;
    RETURN OLD;
END;
$$;

DROP TRIGGER IF EXISTS twin_link_after_insert_wrapper_trigger ON twin_link;
CREATE TRIGGER twin_link_after_insert_wrapper_trigger
    AFTER INSERT ON twin_link
    FOR EACH ROW
EXECUTE PROCEDURE twin_link_after_insert_wrapper();

DROP TRIGGER IF EXISTS twin_link_after_update_wrapper_trigger ON twin_link;
CREATE TRIGGER twin_link_after_update_wrapper_trigger
    AFTER UPDATE ON twin_link
    FOR EACH ROW
EXECUTE PROCEDURE twin_link_after_update_wrapper();

DROP TRIGGER IF EXISTS twin_link_delete_relation_twin ON twin_link;
DROP TRIGGER IF EXISTS twin_link_after_delete_wrapper_trigger ON twin_link;
CREATE TRIGGER twin_link_after_delete_wrapper_trigger
    AFTER DELETE ON twin_link
    FOR EACH ROW
EXECUTE PROCEDURE twin_link_after_delete_wrapper();

-- ---------------------------------------------------------------------------
-- rule wrappers
-- ---------------------------------------------------------------------------

CREATE OR REPLACE FUNCTION space_role_involve_linked_before_insert_wrapper()
    RETURNS trigger
    LANGUAGE plpgsql
AS
$$
BEGIN
    IF NEW.id IS NULL THEN
        NEW.id := uuid_generate_v7_custom();
    END IF;
    PERFORM space_role_involve_linked_validate(NEW.id, NEW.propagation_by_space_role_id, NEW.link_id,
                                               NEW.forward_else_backward, NEW.space_role_id);
    RETURN NEW;
END;
$$;

CREATE OR REPLACE FUNCTION space_role_involve_linked_before_update_wrapper()
    RETURNS trigger
    LANGUAGE plpgsql
AS
$$
BEGIN
    PERFORM space_role_involve_linked_validate(NEW.id, NEW.propagation_by_space_role_id, NEW.link_id,
                                               NEW.forward_else_backward, NEW.space_role_id);
    RETURN NEW;
END;
$$;

CREATE OR REPLACE FUNCTION space_role_involve_linked_after_insert_wrapper()
    RETURNS trigger
    LANGUAGE plpgsql
AS
$$
DECLARE
    v_prev_involve text := current_setting('app.space_role_involve_linked_trigger', true);
    v_prev_auto    text := current_setting('app.space_role_involve_linked_auto', true);
BEGIN
    PERFORM set_config('app.space_role_involve_linked_trigger', 'on', true);
    PERFORM set_config('app.space_role_involve_linked_auto', 'on', true);
    PERFORM space_role_involve_linked_backfill_rule(NEW.id);
    PERFORM set_config('app.space_role_involve_linked_auto', COALESCE(v_prev_auto, 'off'), true);
    PERFORM set_config('app.space_role_involve_linked_trigger', COALESCE(v_prev_involve, 'off'), true);
    RETURN NEW;
END;
$$;

CREATE OR REPLACE FUNCTION space_role_involve_linked_after_update_wrapper()
    RETURNS trigger
    LANGUAGE plpgsql
AS
$$
DECLARE
    v_prev_involve text := current_setting('app.space_role_involve_linked_trigger', true);
    v_prev_auto    text := current_setting('app.space_role_involve_linked_auto', true);
BEGIN
    IF NEW.propagation_by_space_role_id IS DISTINCT FROM OLD.propagation_by_space_role_id
        OR NEW.link_id IS DISTINCT FROM OLD.link_id
        OR NEW.forward_else_backward IS DISTINCT FROM OLD.forward_else_backward
        OR NEW.space_role_id IS DISTINCT FROM OLD.space_role_id THEN
        PERFORM set_config('app.space_role_involve_linked_trigger', 'on', true);
        PERFORM set_config('app.space_role_involve_linked_auto', 'on', true);
        PERFORM space_role_involve_linked_unbackfill_rule(OLD.id, OLD.propagation_by_space_role_id, OLD.link_id,
                                                          OLD.forward_else_backward, OLD.space_role_id);
        PERFORM space_role_involve_linked_backfill_rule(NEW.id);
        PERFORM set_config('app.space_role_involve_linked_auto', COALESCE(v_prev_auto, 'off'), true);
        PERFORM set_config('app.space_role_involve_linked_trigger', COALESCE(v_prev_involve, 'off'), true);
    END IF;
    RETURN NEW;
END;
$$;

CREATE OR REPLACE FUNCTION space_role_involve_linked_after_delete_wrapper()
    RETURNS trigger
    LANGUAGE plpgsql
AS
$$
DECLARE
    v_prev_involve text := current_setting('app.space_role_involve_linked_trigger', true);
    v_prev_auto    text := current_setting('app.space_role_involve_linked_auto', true);
BEGIN
    PERFORM set_config('app.space_role_involve_linked_trigger', 'on', true);
    PERFORM set_config('app.space_role_involve_linked_auto', 'on', true);
    PERFORM space_role_involve_linked_unbackfill_rule(OLD.id, OLD.propagation_by_space_role_id, OLD.link_id,
                                                      OLD.forward_else_backward, OLD.space_role_id);
    PERFORM set_config('app.space_role_involve_linked_auto', COALESCE(v_prev_auto, 'off'), true);
    PERFORM set_config('app.space_role_involve_linked_trigger', COALESCE(v_prev_involve, 'off'), true);
    RETURN OLD;
END;
$$;

DROP TRIGGER IF EXISTS space_role_involve_linked_before_insert_wrapper_trigger ON space_role_involve_linked;
CREATE TRIGGER space_role_involve_linked_before_insert_wrapper_trigger
    BEFORE INSERT ON space_role_involve_linked
    FOR EACH ROW
EXECUTE PROCEDURE space_role_involve_linked_before_insert_wrapper();

DROP TRIGGER IF EXISTS space_role_involve_linked_before_update_wrapper_trigger ON space_role_involve_linked;
CREATE TRIGGER space_role_involve_linked_before_update_wrapper_trigger
    BEFORE UPDATE ON space_role_involve_linked
    FOR EACH ROW
EXECUTE PROCEDURE space_role_involve_linked_before_update_wrapper();

DROP TRIGGER IF EXISTS space_role_involve_linked_after_insert_wrapper_trigger ON space_role_involve_linked;
CREATE TRIGGER space_role_involve_linked_after_insert_wrapper_trigger
    AFTER INSERT ON space_role_involve_linked
    FOR EACH ROW
EXECUTE PROCEDURE space_role_involve_linked_after_insert_wrapper();

DROP TRIGGER IF EXISTS space_role_involve_linked_after_update_wrapper_trigger ON space_role_involve_linked;
CREATE TRIGGER space_role_involve_linked_after_update_wrapper_trigger
    AFTER UPDATE ON space_role_involve_linked
    FOR EACH ROW
EXECUTE PROCEDURE space_role_involve_linked_after_update_wrapper();

DROP TRIGGER IF EXISTS space_role_involve_linked_after_delete_wrapper_trigger ON space_role_involve_linked;
CREATE TRIGGER space_role_involve_linked_after_delete_wrapper_trigger
    AFTER DELETE ON space_role_involve_linked
    FOR EACH ROW
EXECUTE PROCEDURE space_role_involve_linked_after_delete_wrapper();

-- relation_twin_id was added later; guard the column for databases that already have it
DO
$$
BEGIN
    IF NOT EXISTS(
        SELECT 1
        FROM information_schema.columns
        WHERE table_name = 'twin_link'
          AND column_name = 'relation_twin_id'
    ) THEN
        RAISE EXCEPTION 'twin_link.relation_twin_id is required for the after-delete wrapper';
    END IF;
END
$$;
