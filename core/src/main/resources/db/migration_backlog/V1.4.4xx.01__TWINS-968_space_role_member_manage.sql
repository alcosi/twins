-- TWINS-968: restrict space role member management (users and user groups).
-- space_role.edit_permission_id gates who may change membership of the role.
-- When a FieldTyperSpaceRoleUsers field is configured for the same role, that field's
-- edit permission additionally restricts the dedicated manage API.
-- space_role.user_search_id limits which users may be assigned to the role.
-- TwinAction.SPACE_ROLE_MEMBER_MANAGE is allow-by-default and can be restricted
-- per twin class via twin_action_permission / twin_action_validator_rule.

ALTER TABLE space_role
    ADD COLUMN IF NOT EXISTS edit_permission_id uuid;

ALTER TABLE space_role
    ADD COLUMN IF NOT EXISTS user_search_id uuid;

ALTER TABLE space_role
    DROP CONSTRAINT IF EXISTS space_role_edit_permission_id_fk;
ALTER TABLE space_role
    ADD CONSTRAINT space_role_edit_permission_id_fk
        FOREIGN KEY (edit_permission_id) REFERENCES permission (id) ON UPDATE CASCADE;

ALTER TABLE space_role
    DROP CONSTRAINT IF EXISTS space_role_user_search_id_fk;
ALTER TABLE space_role
    ADD CONSTRAINT space_role_user_search_id_fk
        FOREIGN KEY (user_search_id) REFERENCES user_search (id) ON UPDATE CASCADE;

CREATE INDEX IF NOT EXISTS idx_space_role_edit_permission_id ON space_role (edit_permission_id);
CREATE INDEX IF NOT EXISTS idx_space_role_user_search_id ON space_role (user_search_id);

-- i18n UUID follows the twin.actions.* block (00000000-0000-0000-0012-0000000000XX).
-- Slot 056 is the next free after WORKLOG_ADD_ALIEN (055).
INSERT INTO i18n (id, name, key, i18n_type_id, domain_id)
VALUES ('00000000-0000-0000-0012-000000000056', 'Space role member manage', 'twin.actions.space_role_member_manage', 'twinAction', null)
ON CONFLICT DO NOTHING;

INSERT INTO i18n_translation (i18n_id, locale, translation, usage_counter)
VALUES ('00000000-0000-0000-0012-000000000056', 'en', 'Space role member manage', 0)
ON CONFLICT DO NOTHING;

INSERT INTO twin_action (id, name_i18n_id)
VALUES ('SPACE_ROLE_MEMBER_MANAGE', '00000000-0000-0000-0012-000000000056')
ON CONFLICT DO NOTHING;
