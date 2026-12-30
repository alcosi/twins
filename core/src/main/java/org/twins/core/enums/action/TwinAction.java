package org.twins.core.enums.action;

import lombok.Getter;

@Getter
public enum TwinAction {
    CREATE,
    EDIT,
    DELETE,
    MOVE,
    COMMENT,
    WATCH,
    WORKLOG_ADD,
    /**
     * Deny-by-default: granted only when explicitly protected on the twin's class
     * (twin_action_permission / twin_action_validator_rule row, inherited counts) AND the check passes.
     */
    WORKLOG_ADD_ALIEN(false),
    ATTACHMENT_ADD,
    HISTORY_VIEW,
    SPACE_ROLE_MEMBER_MANAGE;

    /**
     * true — standard allow-by-default semantics: the action is granted unless the twin's class
     * config restricts it. false — deny-by-default: without an explicit class config row the action
     * is silently restricted for everyone (with a null restriction reason — there is no config row
     * to take an action_restriction_reason_id from).
     */
    private final boolean defaultAllow;

    TwinAction() {
        this(true);
    }

    TwinAction(boolean defaultAllow) {
        this.defaultAllow = defaultAllow;
    }
}
