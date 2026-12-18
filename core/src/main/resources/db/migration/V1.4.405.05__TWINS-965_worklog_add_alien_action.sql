-- Worklog: new twin action WORKLOG_ADD_ALIEN — gates logging time FOR ANOTHER user on a twin
-- (own-time logging stays gated by WORKLOG_ADD). The enum constant has defaultAllow=false, so the
-- app enforces it deny-by-default inside TwinActionService.loadActions: the action is granted only
-- when EXPLICITLY protected on the twin's class (twin_action_permission / twin_action_validator_rule
-- row, inherited counts) AND passed by the current user; a global WORKLOG_MANAGE permission overrides
-- (administration convention). Plain twin actions are allow-by-default, unsafe for alien time logging.

-- i18n entry + English translation for the action label.
-- UUID follows the twin.actions.* block (00000000-0000-0000-0012-0000000000XX). Slot 055: the block
-- is shared with Java bootstrap constants (SystemIds.I18n — glossary/status/link/field rows occupy
-- 047-054, 060-061), so the next free slot after migrations' 047 is 055, NOT 048.
INSERT INTO i18n (id, name, key, i18n_type_id, domain_id)
VALUES ('00000000-0000-0000-0012-000000000055', 'Worklog add alien', 'twin.actions.worklog_add_alien', 'twinAction', null)
ON CONFLICT DO NOTHING;

INSERT INTO i18n_translation (i18n_id, locale, translation, usage_counter)
VALUES ('00000000-0000-0000-0012-000000000055', 'en', 'Worklog add alien', 0)
ON CONFLICT DO NOTHING;

INSERT INTO twin_action (id, name_i18n_id)
VALUES ('WORKLOG_ADD_ALIEN', '00000000-0000-0000-0012-000000000055')
ON CONFLICT DO NOTHING;
