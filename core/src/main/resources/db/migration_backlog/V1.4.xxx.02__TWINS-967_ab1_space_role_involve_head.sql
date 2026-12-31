-- Space-role involvement over twin head hierarchy.
-- A rule copies membership of a source space role on a head twin onto a target
-- space role of each direct child twin that is itself a space.
-- involves_count is shared with linked involvement: expected_count sums both.
-- Requires V1.4.xxx.01 (space_role_involve_linked, twin_is_space, membership counters).

INSERT INTO i18n_type (id, name) VALUES ('spaceRoleInvolveHeadName', 'Space role involve head name')
    ON CONFLICT ON CONSTRAINT i18n_type_pk DO NOTHING;
INSERT INTO i18n_type (id, name) VALUES ('spaceRoleInvolveHeadDescription', 'Space role involve head description')
    ON CONFLICT ON CONSTRAINT i18n_type_pk DO NOTHING;

CREATE TABLE IF NOT EXISTS space_role_involve_head
(
    id                              uuid         NOT NULL
        CONSTRAINT space_role_involve_head_pk PRIMARY KEY,
    propagation_by_space_role_id    uuid         NOT NULL
        CONSTRAINT space_role_involve_head_propagation_by_space_role_id_fk
            REFERENCES space_role
            ON UPDATE CASCADE ON DELETE CASCADE,
    space_role_id                   uuid         NOT NULL
        CONSTRAINT space_role_involve_head_space_role_id_fk
            REFERENCES space_role
            ON UPDATE CASCADE ON DELETE CASCADE,
    name_i18n_id                    uuid         NOT NULL
        CONSTRAINT space_role_involve_head_name_i18n_id_fk
            REFERENCES i18n
            ON UPDATE CASCADE ON DELETE RESTRICT,
    description_i18n_id             uuid
        CONSTRAINT space_role_involve_head_description_i18n_id_fk
            REFERENCES i18n
            ON UPDATE CASCADE ON DELETE RESTRICT,
    created_by_user_id              uuid         NOT NULL
        CONSTRAINT space_role_involve_head_created_by_user_id_fk
            REFERENCES "user"
            ON UPDATE CASCADE ON DELETE CASCADE,
    created_at                      timestamp    DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX IF NOT EXISTS uidx_space_role_involve_head
    ON space_role_involve_head (propagation_by_space_role_id, space_role_id);

CREATE INDEX IF NOT EXISTS idx_space_role_involve_head_propagation_by_space_role_id
    ON space_role_involve_head (propagation_by_space_role_id);
CREATE INDEX IF NOT EXISTS idx_space_role_involve_head_space_role_id
    ON space_role_involve_head (space_role_id);
CREATE INDEX IF NOT EXISTS idx_space_role_involve_head_name_i18n_id
    ON space_role_involve_head (name_i18n_id);
CREATE INDEX IF NOT EXISTS idx_space_role_involve_head_description_i18n_id
    ON space_role_involve_head (description_i18n_id);
CREATE INDEX IF NOT EXISTS idx_space_role_involve_head_created_by_user_id
    ON space_role_involve_head (created_by_user_id);

CREATE OR REPLACE FUNCTION twin_class_matches_space_role(p_twin_class_id uuid, p_role_class_id uuid)
    RETURNS boolean
    LANGUAGE sql
    STABLE
AS
$$
SELECT p_twin_class_id IS NOT NULL
           AND p_role_class_id IS NOT NULL
           AND (p_twin_class_id = p_role_class_id
        OR twin_class_is_or_extends(p_twin_class_id, p_role_class_id));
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

    WITH RECURSIVE edges AS (
        SELECT r.propagation_by_space_role_id AS source_role_id, r.space_role_id AS target_role_id, r.id
        FROM space_role_involve_linked r
        UNION ALL
        SELECT r.propagation_by_space_role_id, r.space_role_id, r.id
        FROM space_role_involve_head r
    ),
    walk AS (
        SELECT e.target_role_id AS role_id, 1 AS depth
        FROM edges e
        WHERE e.source_role_id = p_target_role_id
          AND (p_rule_id IS NULL OR e.id <> p_rule_id)
        UNION
        SELECT e.target_role_id, w.depth + 1
        FROM edges e
                 JOIN walk w ON e.source_role_id = w.role_id
        WHERE w.depth < 32
          AND (p_rule_id IS NULL OR e.id <> p_rule_id)
    )
    SELECT EXISTS(SELECT 1 FROM walk WHERE role_id = p_source_role_id) INTO v_found;

    RETURN COALESCE(v_found, false);
END;
$$;

CREATE OR REPLACE FUNCTION space_role_involve_head_validate(
    p_rule_id uuid,
    p_source_role_id uuid,
    p_target_role_id uuid
) RETURNS void
    LANGUAGE plpgsql
AS
$$
DECLARE
    v_source_class_id   uuid;
    v_target_class_id   uuid;
    v_source_domain_id  uuid;
    v_target_domain_id  uuid;
    v_source_ba_id      uuid;
    v_target_ba_id      uuid;
    v_head_class_id     uuid;
BEGIN
    IF p_source_role_id IS NULL OR p_target_role_id IS NULL THEN
        RAISE EXCEPTION 'space_role_involve_head requires source role and target role';
    END IF;

    SELECT sr.twin_class_id, tc.domain_id, sr.business_account_id
    INTO v_source_class_id, v_source_domain_id, v_source_ba_id
    FROM space_role sr
             JOIN twin_class tc ON tc.id = sr.twin_class_id
    WHERE sr.id = p_source_role_id;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'source space role not found: %', p_source_role_id;
    END IF;

    SELECT sr.twin_class_id, tc.domain_id, sr.business_account_id, tc.head_twin_class_id
    INTO v_target_class_id, v_target_domain_id, v_target_ba_id, v_head_class_id
    FROM space_role sr
             JOIN twin_class tc ON tc.id = sr.twin_class_id
    WHERE sr.id = p_target_role_id;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'target space role not found: %', p_target_role_id;
    END IF;

    IF v_source_domain_id IS DISTINCT FROM v_target_domain_id THEN
        RAISE EXCEPTION 'space_role_involve_head roles must belong to the same domain';
    END IF;

    IF v_source_ba_id IS NOT NULL AND v_target_ba_id IS NOT NULL AND v_source_ba_id IS DISTINCT FROM v_target_ba_id THEN
        RAISE EXCEPTION 'space_role_involve_head roles belong to different business accounts';
    END IF;

    IF NOT COALESCE(twin_class_is_space(v_source_class_id), false)
        OR NOT COALESCE(twin_class_is_space(v_target_class_id), false) THEN
        RAISE EXCEPTION 'space_role_involve_head requires space classes on both roles';
    END IF;

    IF v_head_class_id IS NULL THEN
        RAISE EXCEPTION 'target space role class must have a head class';
    END IF;

    IF NOT COALESCE(twin_class_is_space(v_head_class_id), false) THEN
        RAISE EXCEPTION 'target space role head class must be a space';
    END IF;

    IF NOT twin_class_matches_space_role(v_head_class_id, v_source_class_id) THEN
        RAISE EXCEPTION 'source space role class does not match the target head class';
    END IF;

    IF space_role_involve_linked_has_cycle(p_rule_id, p_source_role_id, p_target_role_id) THEN
        RAISE EXCEPTION 'space_role_involve_head cycle detected';
    END IF;
END;
$$;

CREATE OR REPLACE FUNCTION space_role_involve_head_expected_count(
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
    v_rule              space_role_involve_head%ROWTYPE;
    v_head_twin_id      uuid;
    v_child_class_id    uuid;
    v_head_class_id     uuid;
    v_source_role_class uuid;
    v_target_role_class uuid;
BEGIN
    SELECT t.head_twin_id, t.twin_class_id
    INTO v_head_twin_id, v_child_class_id
    FROM twin t
    WHERE t.id = p_twin_id;

    IF v_head_twin_id IS NULL THEN
        RETURN 0;
    END IF;

    SELECT twin_class_id INTO v_head_class_id FROM twin WHERE id = v_head_twin_id;

    IF NOT COALESCE(twin_is_space(p_twin_id), false)
        OR NOT COALESCE(twin_is_space(v_head_twin_id), false) THEN
        RETURN 0;
    END IF;

    FOR v_rule IN
        SELECT * FROM space_role_involve_head WHERE space_role_id = p_space_role_id
        LOOP
            SELECT twin_class_id INTO v_source_role_class FROM space_role WHERE id = v_rule.propagation_by_space_role_id;
            SELECT twin_class_id INTO v_target_role_class FROM space_role WHERE id = v_rule.space_role_id;

            IF NOT twin_class_matches_space_role(v_child_class_id, v_target_role_class) THEN
                CONTINUE;
            END IF;
            IF NOT twin_class_matches_space_role(v_head_class_id, v_source_role_class) THEN
                CONTINUE;
            END IF;

            IF EXISTS(
                SELECT 1 FROM space_role_user
                WHERE twin_id = v_head_twin_id
                  AND space_role_id = v_rule.propagation_by_space_role_id
                  AND user_id = p_user_id
            ) THEN
                v_count := v_count + 1;
            END IF;
        END LOOP;

    RETURN v_count;
END;
$$;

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

    RETURN v_count + COALESCE(space_role_involve_head_expected_count(p_twin_id, p_space_role_id, p_user_id), 0);
END;
$$;

CREATE OR REPLACE FUNCTION space_role_involve_head_sync_child(
    p_child_twin_id uuid,
    p_target_role_id uuid,
    p_extra_head_twin_id uuid
) RETURNS void
    LANGUAGE plpgsql
AS
$$
DECLARE
    v_user_id      uuid;
    v_head_twin_id uuid;
BEGIN
    SELECT head_twin_id INTO v_head_twin_id FROM twin WHERE id = p_child_twin_id;

    FOR v_user_id IN
        SELECT user_id
        FROM space_role_user
        WHERE twin_id = p_child_twin_id
          AND space_role_id = p_target_role_id
        UNION
        SELECT user_id
        FROM space_role_user
        WHERE twin_id = v_head_twin_id
          AND space_role_id IN (
              SELECT propagation_by_space_role_id
              FROM space_role_involve_head
              WHERE space_role_id = p_target_role_id
          )
        UNION
        SELECT user_id
        FROM space_role_user
        WHERE twin_id = p_extra_head_twin_id
          AND space_role_id IN (
              SELECT propagation_by_space_role_id
              FROM space_role_involve_head
              WHERE space_role_id = p_target_role_id
          )
        LOOP
            PERFORM space_role_involve_linked_sync_membership(p_child_twin_id, p_target_role_id, v_user_id);
        END LOOP;
END;
$$;

CREATE OR REPLACE FUNCTION space_role_involve_head_apply_child(
    p_child_twin_id uuid,
    p_old_head_twin_id uuid
) RETURNS void
    LANGUAGE plpgsql
AS
$$
DECLARE
    v_rule space_role_involve_head%ROWTYPE;
BEGIN
    IF p_child_twin_id IS NULL OR NOT COALESCE(twin_is_space(p_child_twin_id), false) THEN
        RETURN;
    END IF;

    FOR v_rule IN
        SELECT r.*
        FROM space_role_involve_head r
                 JOIN space_role target_role ON target_role.id = r.space_role_id
                 JOIN twin child ON child.id = p_child_twin_id
        WHERE twin_class_matches_space_role(child.twin_class_id, target_role.twin_class_id)
        LOOP
            PERFORM space_role_involve_head_sync_child(p_child_twin_id, v_rule.space_role_id, p_old_head_twin_id);
        END LOOP;
END;
$$;

CREATE OR REPLACE FUNCTION space_role_involve_head_backfill_rule(p_rule_id uuid)
    RETURNS void
    LANGUAGE plpgsql
AS
$$
DECLARE
    v_rule              space_role_involve_head%ROWTYPE;
    v_target_role_class uuid;
    v_child_id          uuid;
BEGIN
    SELECT * INTO v_rule FROM space_role_involve_head WHERE id = p_rule_id;
    IF NOT FOUND THEN
        RETURN;
    END IF;

    SELECT twin_class_id INTO v_target_role_class FROM space_role WHERE id = v_rule.space_role_id;

    FOR v_child_id IN
        SELECT t.id
        FROM twin t
        WHERE twin_class_matches_space_role(t.twin_class_id, v_target_role_class)
        LOOP
            PERFORM space_role_involve_head_sync_child(v_child_id, v_rule.space_role_id, NULL);
        END LOOP;
END;
$$;

CREATE OR REPLACE FUNCTION space_role_involve_head_unbackfill_rule(
    p_target_role_id uuid
) RETURNS void
    LANGUAGE plpgsql
AS
$$
DECLARE
    v_target_role_class uuid;
    v_child_id          uuid;
BEGIN
    SELECT twin_class_id INTO v_target_role_class FROM space_role WHERE id = p_target_role_id;

    FOR v_child_id IN
        SELECT t.id
        FROM twin t
        WHERE twin_class_matches_space_role(t.twin_class_id, v_target_role_class)
        LOOP
            PERFORM space_role_involve_head_sync_child(v_child_id, p_target_role_id, NULL);
        END LOOP;
END;
$$;

CREATE OR REPLACE FUNCTION space_role_involve_head_propagate_membership(
    p_twin_id uuid,
    p_space_role_id uuid,
    p_user_id uuid
) RETURNS void
    LANGUAGE plpgsql
AS
$$
DECLARE
    v_depth    integer;
    v_rule     space_role_involve_head%ROWTYPE;
    v_child_id uuid;
    v_target_role_class uuid;
BEGIN
    v_depth := COALESCE(NULLIF(current_setting('app.space_role_involve_linked_depth', true), ''), '0')::integer;
    IF v_depth >= 32 THEN
        RAISE EXCEPTION 'space role involvement propagation depth exceeded';
    END IF;
    PERFORM set_config('app.space_role_involve_linked_depth', (v_depth + 1)::text, true);

    FOR v_rule IN
        SELECT * FROM space_role_involve_head WHERE propagation_by_space_role_id = p_space_role_id
        LOOP
            SELECT twin_class_id INTO v_target_role_class FROM space_role WHERE id = v_rule.space_role_id;
            FOR v_child_id IN
                SELECT t.id
                FROM twin t
                WHERE t.head_twin_id = p_twin_id
                  AND twin_class_matches_space_role(t.twin_class_id, v_target_role_class)
                LOOP
                    PERFORM space_role_involve_linked_sync_membership(v_child_id, v_rule.space_role_id, p_user_id);
                END LOOP;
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

    DELETE FROM space_role_user WHERE added_manually = false;
    UPDATE space_role_user SET involves_count = 0 WHERE involves_count <> 0;

    PERFORM set_config('app.space_role_involve_linked_force_delete', 'off', true);
    PERFORM set_config('app.space_role_involve_linked_auto', 'on', true);

    FOR v_rule_id IN SELECT id FROM space_role_involve_linked LOOP
            PERFORM space_role_involve_linked_backfill_rule(v_rule_id);
        END LOOP;

    FOR v_rule_id IN SELECT id FROM space_role_involve_head LOOP
            PERFORM space_role_involve_head_backfill_rule(v_rule_id);
        END LOOP;

    PERFORM set_config('app.space_role_involve_linked_skip_propagate', 'off', true);
    PERFORM set_config('app.space_role_involve_linked_auto', 'off', true);
    PERFORM set_config('app.space_role_involve_linked_trigger', 'off', true);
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
        PERFORM space_role_involve_head_propagate_membership(NEW.twin_id, NEW.space_role_id, NEW.user_id);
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
            PERFORM space_role_involve_head_propagate_membership(OLD.twin_id, OLD.space_role_id, OLD.user_id);
            PERFORM space_role_involve_linked_propagate_membership(NEW.twin_id, NEW.space_role_id, NEW.user_id, true);
            PERFORM space_role_involve_head_propagate_membership(NEW.twin_id, NEW.space_role_id, NEW.user_id);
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
        PERFORM space_role_involve_head_propagate_membership(OLD.twin_id, OLD.space_role_id, OLD.user_id);
        PERFORM set_config('app.space_role_involve_linked_auto', COALESCE(v_prev_auto, 'off'), true);
        PERFORM set_config('app.space_role_involve_linked_trigger', COALESCE(v_prev_involve, 'off'), true);
    END IF;
    RETURN OLD;
END;
$$;

CREATE OR REPLACE FUNCTION twin_before_delete_wrapper()
    RETURNS trigger
    LANGUAGE plpgsql
AS
$$
DECLARE
    v_prev_force text := current_setting('app.space_role_involve_linked_force_delete', true);
BEGIN
    INSERT INTO twin_archive(id, twin_class_id, head_twin_id, external_id, twin_status_id,
                             created_by_user_id, created_at, owner_business_account_id, owner_user_id,
                             hierarchy_tree)
    SELECT id, twin_class_id, head_twin_id, external_id,
           twin_status_id, created_by_user_id, created_at,
           owner_business_account_id, owner_user_id, hierarchy_tree
    FROM twin
    WHERE twin.id = old.id;

    -- Cascade delete of involved memberships must not be turned into a manual-flag update.
    PERFORM set_config('app.space_role_involve_linked_force_delete', 'on', true);
    PERFORM set_config('app.space_role_involve_head_force_delete_prev', COALESCE(v_prev_force, 'off'), true);
    RETURN OLD;
END;
$$;

CREATE OR REPLACE FUNCTION twin_after_insert_wrapper() RETURNS trigger
    LANGUAGE plpgsql
AS
$$
DECLARE
    v_prev_involve text := current_setting('app.space_role_involve_linked_trigger', true);
    v_prev_auto    text := current_setting('app.space_role_involve_linked_auto', true);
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

    PERFORM set_config('app.space_role_involve_linked_trigger', 'on', true);
    PERFORM set_config('app.space_role_involve_linked_auto', 'on', true);
    PERFORM space_role_involve_head_apply_child(NEW.id, NULL);
    PERFORM set_config('app.space_role_involve_linked_auto', COALESCE(v_prev_auto, 'off'), true);
    PERFORM set_config('app.space_role_involve_linked_trigger', COALESCE(v_prev_involve, 'off'), true);

    RETURN NEW;
END;
$$;

CREATE OR REPLACE FUNCTION twin_after_update_wrapper() RETURNS trigger
    LANGUAGE plpgsql
AS
$$
DECLARE
    v_prev_involve text := current_setting('app.space_role_involve_linked_trigger', true);
    v_prev_auto    text := current_setting('app.space_role_involve_linked_auto', true);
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

    IF OLD.head_twin_id IS DISTINCT FROM NEW.head_twin_id
        OR OLD.twin_class_id IS DISTINCT FROM NEW.twin_class_id THEN
        PERFORM set_config('app.space_role_involve_linked_trigger', 'on', true);
        PERFORM set_config('app.space_role_involve_linked_auto', 'on', true);
        PERFORM space_role_involve_head_apply_child(NEW.id, OLD.head_twin_id);
        PERFORM set_config('app.space_role_involve_linked_auto', COALESCE(v_prev_auto, 'off'), true);
        PERFORM set_config('app.space_role_involve_linked_trigger', COALESCE(v_prev_involve, 'off'), true);
    END IF;

    RETURN NEW;
END;
$$;

CREATE OR REPLACE FUNCTION twin_after_delete_wrapper() RETURNS trigger
    LANGUAGE plpgsql
AS
$$
DECLARE
    v_prev_force text := current_setting('app.space_role_involve_head_force_delete_prev', true);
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

    PERFORM set_config('app.space_role_involve_linked_force_delete', COALESCE(v_prev_force, 'off'), true);
    RETURN OLD;
END;
$$;

CREATE OR REPLACE FUNCTION space_role_involve_head_before_insert_wrapper()
    RETURNS trigger
    LANGUAGE plpgsql
AS
$$
BEGIN
    IF NEW.id IS NULL THEN
        NEW.id := uuid_generate_v7_custom();
    END IF;
    PERFORM space_role_involve_head_validate(NEW.id, NEW.propagation_by_space_role_id, NEW.space_role_id);
    RETURN NEW;
END;
$$;

CREATE OR REPLACE FUNCTION space_role_involve_head_before_update_wrapper()
    RETURNS trigger
    LANGUAGE plpgsql
AS
$$
BEGIN
    PERFORM space_role_involve_head_validate(NEW.id, NEW.propagation_by_space_role_id, NEW.space_role_id);
    RETURN NEW;
END;
$$;

CREATE OR REPLACE FUNCTION space_role_involve_head_after_insert_wrapper()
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
    PERFORM space_role_involve_head_backfill_rule(NEW.id);
    PERFORM set_config('app.space_role_involve_linked_auto', COALESCE(v_prev_auto, 'off'), true);
    PERFORM set_config('app.space_role_involve_linked_trigger', COALESCE(v_prev_involve, 'off'), true);
    RETURN NEW;
END;
$$;

CREATE OR REPLACE FUNCTION space_role_involve_head_after_update_wrapper()
    RETURNS trigger
    LANGUAGE plpgsql
AS
$$
DECLARE
    v_prev_involve text := current_setting('app.space_role_involve_linked_trigger', true);
    v_prev_auto    text := current_setting('app.space_role_involve_linked_auto', true);
BEGIN
    IF NEW.propagation_by_space_role_id IS DISTINCT FROM OLD.propagation_by_space_role_id
        OR NEW.space_role_id IS DISTINCT FROM OLD.space_role_id THEN
        PERFORM set_config('app.space_role_involve_linked_trigger', 'on', true);
        PERFORM set_config('app.space_role_involve_linked_auto', 'on', true);
        PERFORM space_role_involve_head_unbackfill_rule(OLD.space_role_id);
        PERFORM space_role_involve_head_backfill_rule(NEW.id);
        PERFORM set_config('app.space_role_involve_linked_auto', COALESCE(v_prev_auto, 'off'), true);
        PERFORM set_config('app.space_role_involve_linked_trigger', COALESCE(v_prev_involve, 'off'), true);
    END IF;
    RETURN NEW;
END;
$$;

CREATE OR REPLACE FUNCTION space_role_involve_head_after_delete_wrapper()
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
    PERFORM space_role_involve_head_unbackfill_rule(OLD.space_role_id);
    PERFORM set_config('app.space_role_involve_linked_auto', COALESCE(v_prev_auto, 'off'), true);
    PERFORM set_config('app.space_role_involve_linked_trigger', COALESCE(v_prev_involve, 'off'), true);
    RETURN OLD;
END;
$$;

DROP TRIGGER IF EXISTS space_role_involve_head_before_insert_wrapper_trigger ON space_role_involve_head;
CREATE TRIGGER space_role_involve_head_before_insert_wrapper_trigger
    BEFORE INSERT ON space_role_involve_head
    FOR EACH ROW
EXECUTE PROCEDURE space_role_involve_head_before_insert_wrapper();

DROP TRIGGER IF EXISTS space_role_involve_head_before_update_wrapper_trigger ON space_role_involve_head;
CREATE TRIGGER space_role_involve_head_before_update_wrapper_trigger
    BEFORE UPDATE ON space_role_involve_head
    FOR EACH ROW
EXECUTE PROCEDURE space_role_involve_head_before_update_wrapper();

DROP TRIGGER IF EXISTS space_role_involve_head_after_insert_wrapper_trigger ON space_role_involve_head;
CREATE TRIGGER space_role_involve_head_after_insert_wrapper_trigger
    AFTER INSERT ON space_role_involve_head
    FOR EACH ROW
EXECUTE PROCEDURE space_role_involve_head_after_insert_wrapper();

DROP TRIGGER IF EXISTS space_role_involve_head_after_update_wrapper_trigger ON space_role_involve_head;
CREATE TRIGGER space_role_involve_head_after_update_wrapper_trigger
    AFTER UPDATE ON space_role_involve_head
    FOR EACH ROW
EXECUTE PROCEDURE space_role_involve_head_after_update_wrapper();

DROP TRIGGER IF EXISTS space_role_involve_head_after_delete_wrapper_trigger ON space_role_involve_head;
CREATE TRIGGER space_role_involve_head_after_delete_wrapper_trigger
    AFTER DELETE ON space_role_involve_head
    FOR EACH ROW
EXECUTE PROCEDURE space_role_involve_head_after_delete_wrapper();
