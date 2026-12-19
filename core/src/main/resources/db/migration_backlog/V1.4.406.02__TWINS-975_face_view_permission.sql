-- TWINS-975: the face component view controllers (NB001, PG001, PG002, TC001, WT001..WT011) are guarded with
-- @ProtectedBy({FACE_MANAGE, FACE_VIEW}) - the same pair as the generic FaceViewController. Backfill: FACE_VIEW
-- is granted to every user group that exists at the migration time, so that nobody loses the faces they can open
-- today. Groups created later get the permission the regular way (edit group permissions).
--
-- The grant row follows the group scope, the same way as the admin UI writes it:
--   * domain / business account group => permission_grant_user_group (schema-level grant) with the permission
--     schema of the group scope: the business account schema when the group belongs to one, else the domain schema;
--   * system group (no domain, no business account) => permission_grant_global.
-- The two bootstrap-managed groups (DOMAIN_ADMIN, DOMAIN_ADMIN_VIEWER) get FACE_VIEW from their grant rule at the
-- application start (SystemEntityBootstrapData: ALL_PERMISSIONS / keys ending with _VIEW); the grant written here
-- matches that rule, so the bootstrap keeps it - whichever of the two runs first.
-- Idempotent: a group that already has the permission is skipped (not exists + on conflict do nothing).
-- The materialization (permission_mater_user_group / permission_mater_global) is maintained by the row triggers.

insert into permission_grant_user_group (id, permission_schema_id, permission_id, user_group_id, granted_by_user_id)
select gen_random_uuid(),
       coalesce(ba.permission_schema_id, d.permission_schema_id),
       '00000000-0000-0004-0042-000000000003'::uuid,
       ug.id,
       '00000000-0000-0000-0000-000000000000'::uuid
from user_group ug
         left join domain d on d.id = ug.domain_id
         left join domain_business_account ba on ba.id = ug.business_account_id
where (ug.domain_id is not null or ug.business_account_id is not null)
  and coalesce(ba.permission_schema_id, d.permission_schema_id) is not null
  and not exists (select 1
                  from permission_grant_user_group g
                  where g.user_group_id = ug.id
                    and g.permission_id = '00000000-0000-0004-0042-000000000003'::uuid)
on conflict do nothing;

insert into permission_grant_global (id, permission_id, user_group_id, granted_by_user_id)
select gen_random_uuid(),
       '00000000-0000-0004-0042-000000000003'::uuid,
       ug.id,
       '00000000-0000-0000-0000-000000000000'::uuid
from user_group ug
where ug.domain_id is null
  and ug.business_account_id is null
  and not exists (select 1
                  from permission_grant_global g
                  where g.user_group_id = ug.id
                    and g.permission_id = '00000000-0000-0004-0042-000000000003'::uuid)
on conflict do nothing;
