-- Worklog: rename twin action TIME_TRACK -> WORKLOG_ADD (worklog feature naming).
-- All five FK references to twin_action.id (twin_action_permission, twin_action_validator_rule,
-- face_tw006_action, twin_class_field_recompute_on_action, twin_recompute_on_action) use
-- ON UPDATE CASCADE, so dependent rows follow automatically.
UPDATE twin_action SET id = 'WORKLOG_ADD' WHERE id = 'TIME_TRACK';

-- keep display metadata consistent with the new action name
UPDATE i18n SET name = 'Worklog add', key = 'twin.actions.worklog_add'
WHERE id = '00000000-0000-0000-0012-000000000044';
UPDATE i18n_translation SET translation = 'Worklog add'
WHERE i18n_id = '00000000-0000-0000-0012-000000000044';
