-- STORAGE permissions (MCRU): guard the standalone storage endpoints
-- (POST /private/storage/v1 -> STORAGE_CREATE, PUT /private/storage/v1 -> STORAGE_UPDATE,
-- GET/POST search,count,group -> STORAGE_VIEW or STORAGE_MANAGE). No STORAGE_DELETE yet —
-- add the permission row together with the delete endpoint.
-- i18n ids are deterministic: uuid v5, namespace 94200000-0000-0000-0000-000000000001,
-- name 'TWINS-942:<PERMISSION_KEY>:<i18nType>'
insert into i18n (id, name, key, i18n_type_id) VALUES
                                                          ('f809c2fc-0e29-5592-92b8-e70b4cfa1070', 'Storage manage name', null, 'permissionName'),
                                                          ('a75996be-3f4c-52bc-ac43-b3c0f38f4968', 'Storage manage description', null, 'permissionDescription'),
                                                          ('07200be9-6a28-5e50-85ba-5faee1353abc', 'Storage create name', null, 'permissionName'),
                                                          ('95ac7813-1427-50a2-96d9-8a06d3c2606b', 'Storage create description', null, 'permissionDescription'),
                                                          ('0ac8dacd-42f9-57e1-9743-0c51ad9f0f0f', 'Storage view name', null, 'permissionName'),
                                                          ('6172a8a8-a3be-571d-9afa-fb6172cc036c', 'Storage view description', null, 'permissionDescription'),
                                                          ('550a433b-da7c-5c8d-b55f-ec397856288c', 'Storage update name', null, 'permissionName'),
                                                          ('e1aadf09-0a7f-5c0f-a6ab-9292dcc175a8', 'Storage update description', null, 'permissionDescription')
on conflict (id) do update set name = excluded.name, key = excluded.key, i18n_type_id = excluded.i18n_type_id;
insert into i18n_translation (i18n_id, locale, translation, usage_counter) VALUES
                                                                                      ('f809c2fc-0e29-5592-92b8-e70b4cfa1070', 'en', 'Storage manage', 0),
                                                                                      ('a75996be-3f4c-52bc-ac43-b3c0f38f4968', 'en', 'Storage manage', 0),
                                                                                      ('07200be9-6a28-5e50-85ba-5faee1353abc', 'en', 'Storage create', 0),
                                                                                      ('95ac7813-1427-50a2-96d9-8a06d3c2606b', 'en', 'Storage create', 0),
                                                                                      ('0ac8dacd-42f9-57e1-9743-0c51ad9f0f0f', 'en', 'Storage view', 0),
                                                                                      ('6172a8a8-a3be-571d-9afa-fb6172cc036c', 'en', 'Storage view', 0),
                                                                                      ('550a433b-da7c-5c8d-b55f-ec397856288c', 'en', 'Storage update', 0),
                                                                                      ('e1aadf09-0a7f-5c0f-a6ab-9292dcc175a8', 'en', 'Storage update', 0)
on conflict (i18n_id,locale) do update set translation = excluded.translation, usage_counter = excluded.usage_counter;
INSERT INTO permission (id, key, permission_group_id, name_i18n_id, description_i18n_id) VALUES
    ('00000000-0000-0004-0063-000000000001', 'STORAGE_MANAGE', '00000000-0000-0000-0005-000000000001', 'f809c2fc-0e29-5592-92b8-e70b4cfa1070', 'a75996be-3f4c-52bc-ac43-b3c0f38f4968'),
    ('00000000-0000-0004-0063-000000000002', 'STORAGE_CREATE', '00000000-0000-0000-0005-000000000001', '07200be9-6a28-5e50-85ba-5faee1353abc', '95ac7813-1427-50a2-96d9-8a06d3c2606b'),
    ('00000000-0000-0004-0063-000000000003', 'STORAGE_VIEW',   '00000000-0000-0000-0005-000000000001', '0ac8dacd-42f9-57e1-9743-0c51ad9f0f0f', '6172a8a8-a3be-571d-9afa-fb6172cc036c'),
    ('00000000-0000-0004-0063-000000000004', 'STORAGE_UPDATE', '00000000-0000-0000-0005-000000000001', '550a433b-da7c-5c8d-b55f-ec397856288c', 'e1aadf09-0a7f-5c0f-a6ab-9292dcc175a8')
on conflict (id) do update set key=excluded.key;
-- grants to Domain admin group
INSERT INTO permission_grant_global (id, permission_id, user_group_id, granted_by_user_id, granted_at) VALUES ('00000000-0000-0000-0007-000000000466'::uuid, '00000000-0000-0004-0063-000000000001'::uuid, '00000000-0000-0000-0006-000000000001'::uuid, '00000000-0000-0000-0000-000000000000'::uuid, DEFAULT) on conflict do nothing;
INSERT INTO permission_grant_global (id, permission_id, user_group_id, granted_by_user_id, granted_at) VALUES ('00000000-0000-0000-0007-000000000467'::uuid, '00000000-0000-0004-0063-000000000002'::uuid, '00000000-0000-0000-0006-000000000001'::uuid, '00000000-0000-0000-0000-000000000000'::uuid, DEFAULT) on conflict do nothing;
INSERT INTO permission_grant_global (id, permission_id, user_group_id, granted_by_user_id, granted_at) VALUES ('00000000-0000-0000-0007-000000000468'::uuid, '00000000-0000-0004-0063-000000000003'::uuid, '00000000-0000-0000-0006-000000000001'::uuid, '00000000-0000-0000-0000-000000000000'::uuid, DEFAULT) on conflict do nothing;
INSERT INTO permission_grant_global (id, permission_id, user_group_id, granted_by_user_id, granted_at) VALUES ('00000000-0000-0000-0007-000000000469'::uuid, '00000000-0000-0004-0063-000000000004'::uuid, '00000000-0000-0000-0006-000000000001'::uuid, '00000000-0000-0000-0000-000000000000'::uuid, DEFAULT) on conflict do nothing;
