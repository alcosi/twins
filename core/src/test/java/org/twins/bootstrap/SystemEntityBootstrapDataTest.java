package org.twins.bootstrap;

import org.junit.jupiter.api.Test;
import org.twins.core.enums.consts.SystemIds;
import org.twins.core.service.permission.Permissions;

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
     * The VIEW_ONLY rule feeds {@code DOMAIN_ADMIN_VIEWER}: it must admit only read-scoped keys
     * and never a {@code *_MANAGE} (or any other mutating) permission.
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
                            || SystemEntityBootstrapData.VIEW_ONLY_EXTRA_PERMISSION_KEYS.contains(key),
                    "VIEW_ONLY admitted '" + key + "' which is neither *_VIEW nor a declared extra");
            assertFalse(key.endsWith("_MANAGE"),
                    "VIEW_ONLY admitted mutating permission '" + key + "' to a view-only group");
        }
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
