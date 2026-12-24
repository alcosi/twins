package org.twins.bootstrap;

import org.junit.jupiter.api.Test;
import org.twins.core.enums.consts.SystemIds;
import org.twins.core.service.permission.Permissions;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.lang.reflect.RecordComponent;
import java.util.*;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Invariants of the bootstrap declarations in {@link SystemEntityBootstrapData}.
 *
 * <p>The startup grant reconciliation treats {@code SYSTEM_PERMISSIONS} as the single source of
 * truth: a permission missing from that list loses its grants on the next restart, no matter how
 * it got into the database (enum constant, Flyway migration, manual SQL). These tests turn that
 * contract into a CI check, so the drift that caused the 14-permission revocation incident
 * (ATTACHMENT_RESTRICTION / RESOURCE / STORAGE, TWINS-916/942/960) becomes structurally
 * impossible instead of discipline-dependent.</p>
 */
class SystemEntityBootstrapDataTest {

    /**
     * P0 guard: every {@link Permissions} enum constant must have a {@code SYSTEM_PERMISSIONS}
     * entry (and vice versa — an entry without an enum constant is dead data no endpoint checks).
     */
    @Test
    void everyPermissionsEnumConstantHasSystemPermissionEntryAndViceVersa() {
        Set<UUID> declaredIds = SystemEntityBootstrapData.SYSTEM_PERMISSIONS.stream()
                .map(SystemEntityBootstrapData.SystemPermission::id)
                .collect(Collectors.toSet());
        Set<UUID> enumIds = new HashSet<>();
        for (Permissions permission : Permissions.values()) {
            enumIds.add(permission.getId());
            assertTrue(declaredIds.contains(permission.getId()),
                    "Permissions." + permission.name() + " (" + permission.getId()
                            + ") has no SystemEntityBootstrapData.SYSTEM_PERMISSIONS entry —"
                            + " the startup reconciliation would delete its grants from the system user groups");
        }
        for (SystemEntityBootstrapData.SystemPermission declared : SystemEntityBootstrapData.SYSTEM_PERMISSIONS)
            assertTrue(enumIds.contains(declared.id()),
                    "SYSTEM_PERMISSIONS entry '" + declared.key() + "' (" + declared.id()
                            + ") has no Permissions enum constant — nothing can ever reference it");
    }

    /** Duplicate ids/keys/i18n ids would make the canonical grant set ambiguous. */
    @Test
    void systemPermissionsAreUniqueByIdKeyAndI18n() {
        assertNoDuplicates(SystemEntityBootstrapData.SYSTEM_PERMISSIONS.stream()
                        .map(SystemEntityBootstrapData.SystemPermission::id).toList(),
                "permission id");
        assertNoDuplicates(SystemEntityBootstrapData.SYSTEM_PERMISSIONS.stream()
                        .map(SystemEntityBootstrapData.SystemPermission::key).toList(),
                "permission key");
        List<UUID> i18nIds = new ArrayList<>();
        SystemEntityBootstrapData.SYSTEM_PERMISSIONS.forEach(p -> {
            i18nIds.add(p.name().i18nId());
            i18nIds.add(p.description().i18nId());
        });
        assertNoDuplicates(i18nIds, "permission name/description i18n id");
    }

    /**
     * Whole-file guard: i18n ids must be unique across ALL bootstrap declarations, not just
     * SYSTEM_PERMISSIONS. A duplicated i18n id — e.g. two permission sections picking the "next
     * free" {@code 0012-*} block independently on parallel branches, as happened when the main
     * merge brought in WORKLOG (0064) on top of TWIN LINK (0058) — makes the startup upsert
     * flip-flop the shared i18n row between two different texts.
     */
    @Test
    void i18nIdsAreUniqueAcrossAllBootstrapDeclarations() {
        Set<UUID> seen = new HashSet<>();
        for (Field field : SystemEntityBootstrapData.class.getDeclaredFields()) {
            if (!Modifier.isStatic(field.getModifiers())) continue;
            field.setAccessible(true);
            Object value;
            try {
                value = field.get(null);
            } catch (IllegalAccessException e) {
                throw new IllegalStateException("cannot read " + field.getName(), e);
            }
            collectI18nIds(value, seen, field.getName());
        }
    }

    private void collectI18nIds(Object node, Set<UUID> seen, String where) {
        if (node == null) return;
        if (node instanceof SystemEntityBootstrapData.I18n i18n) {
            assertTrue(seen.add(i18n.i18nId()),
                    "duplicate i18n id in bootstrap declarations (conflicting use in " + where + "): " + i18n.i18nId());
            return;
        }
        if (node instanceof Collection<?> collection) {
            for (Object element : collection)
                collectI18nIds(element, seen, where);
            return;
        }
        if (node.getClass().isRecord())
            for (RecordComponent component : node.getClass().getRecordComponents()) {
                try {
                    collectI18nIds(component.getAccessor().invoke(node), seen, where);
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException("cannot read component " + component.getName(), e);
                }
            }
        // enums, strings, UUIDs and primitives carry no i18n — nothing to collect
    }

    /**
     * The VIEW_ONLY rule feeds {@code DOMAIN_ADMIN_VIEWER}: it must admit {@code *_VIEW} and
     * {@code *_MANAGE} keys. TwinFaces gates the Settings area with {@code DOMAIN_MANAGE} and
     * each Settings tab with that section's {@code *_MANAGE} permission.
     * CREATE / UPDATE / DELETE stay excluded.
     */
    @Test
    void viewOnlyRuleAdmitsOnlyReadScopedPermissions() {
        List<String> admittedKeys = SystemEntityBootstrapData.SYSTEM_PERMISSIONS.stream()
                .filter(p -> SystemEntityBootstrapService.isGrantedByRule(
                        SystemEntityBootstrapData.SystemUserGroupGrantRule.VIEW_ONLY, p))
                .map(SystemEntityBootstrapData.SystemPermission::key)
                .toList();
        for (String key : admittedKeys) {
            assertTrue(key.endsWith(SystemEntityBootstrapData.VIEW_PERMISSION_KEY_SUFFIX)
                            || key.endsWith(SystemEntityBootstrapData.MANAGE_PERMISSION_KEY_SUFFIX)
                            || SystemEntityBootstrapData.VIEW_ONLY_EXTRA_PERMISSION_KEYS.contains(key),
                    "VIEW_ONLY admitted '" + key + "' which is neither *_VIEW, *_MANAGE, nor a declared extra");
            assertFalse(key.endsWith("_CREATE") || key.endsWith("_UPDATE") || key.endsWith("_DELETE"),
                    "VIEW_ONLY admitted mutating permission '" + key + "' to a view-only group");
        }
        assertTrue(admittedKeys.contains(Permissions.TWIN_CLASS_MANAGE.name()),
                "VIEW_ONLY must admit TWIN_CLASS_MANAGE so the Settings Class tab stays visible");
        assertTrue(admittedKeys.contains(Permissions.USER_MANAGE.name()),
                "VIEW_ONLY must admit USER_MANAGE so the Settings User tab stays visible");
        assertTrue(admittedKeys.contains(Permissions.DOMAIN_BUSINESS_ACCOUNT_MANAGE.name()),
                "VIEW_ONLY must admit DOMAIN_BUSINESS_ACCOUNT_MANAGE so the Settings Business account tab stays visible");
        // every declared extra must actually resolve to a declared permission, or it is dead config
        Set<String> declaredKeys = SystemEntityBootstrapData.SYSTEM_PERMISSIONS.stream()
                .map(SystemEntityBootstrapData.SystemPermission::key)
                .collect(Collectors.toSet());
        for (String extra : SystemEntityBootstrapData.VIEW_ONLY_EXTRA_PERMISSION_KEYS)
            assertTrue(declaredKeys.contains(extra),
                    "VIEW_ONLY_EXTRA_PERMISSION_KEYS entry '" + extra + "' matches no SYSTEM_PERMISSIONS key");
    }

    /** ALL_PERMISSIONS grants everything except the deny marker; the marker itself is never granted. */
    @Test
    void allPermissionsRuleGrantsEverythingExceptDenyMarker() {
        for (SystemEntityBootstrapData.SystemPermission permission : SystemEntityBootstrapData.SYSTEM_PERMISSIONS) {
            boolean excluded = SystemEntityBootstrapData.SYSTEM_GROUP_GRANT_EXCLUDED_PERMISSIONS.contains(permission.id());
            assertEquals(!excluded,
                    SystemEntityBootstrapService.isGrantedByRule(
                            SystemEntityBootstrapData.SystemUserGroupGrantRule.ALL_PERMISSIONS, permission),
                    "ALL_PERMISSIONS verdict for '" + permission.key() + "'");
            if (excluded)
                assertFalse(SystemEntityBootstrapService.isGrantedByRule(
                        SystemEntityBootstrapData.SystemUserGroupGrantRule.VIEW_ONLY, permission),
                        "excluded (deny) permission '" + permission.key() + "' must never be granted");
        }
    }

    /** The hardcoded managed-group set must mirror {@code SYSTEM_USER_GROUPS}, or reconciliation skips a group. */
    @Test
    void managedUserGroupSetMirrorsDeclaredSystemUserGroups() {
        Set<UUID> declaredGroupIds = SystemEntityBootstrapData.SYSTEM_USER_GROUPS.stream()
                .map(SystemEntityBootstrapData.SystemUserGroup::id)
                .collect(Collectors.toSet());
        assertEquals(declaredGroupIds.size(), SystemEntityBootstrapData.SYSTEM_USER_GROUPS.size(),
                "duplicate system user group id in SYSTEM_USER_GROUPS");
        assertEquals(declaredGroupIds, SystemIds.UserGroup.ALL_SYSTEM_USER_GROUPS_SET,
                "SystemIds.UserGroup.ALL_SYSTEM_USER_GROUPS_SET must mirror SYSTEM_USER_GROUPS —"
                        + " a group missing from the set never gets its grants reconciled");
    }

    private void assertNoDuplicates(List<?> values, String what) {
        Set<Object> seen = new HashSet<>();
        for (Object value : values)
                assertTrue(seen.add(value), "duplicate " + what + " in SYSTEM_PERMISSIONS: " + value);
    }
}
