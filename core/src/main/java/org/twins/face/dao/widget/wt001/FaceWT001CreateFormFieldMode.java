package org.twins.face.dao.widget.wt001;

/**
 * How a WT001 create form field ({@code face_wt001_create_form_field.mode}) takes part in the create form —
 * what the client does with it on create. One value instead of the former independent {@code editable} /
 * {@code visible} flags, so that a conflicting combination cannot be configured.
 */
public enum FaceWT001CreateFormFieldMode {
    /**
     * Not rendered in the form; the preset value ({@code presetValue}) is sent on create as is.
     */
    HIDDEN,

    /**
     * Rendered as an input; the value entered by the user (prefilled with the preset when there is one)
     * is sent on create.
     */
    EDITABLE,

    /**
     * Rendered read-only with its preset; not sent on create — the value is shown for information only
     * (e.g. a field the server computes itself).
     */
    TRANSIENT,

    /**
     * Rendered read-only (locked) with its preset; the preset value is sent on create as is — the user sees the
     * value but cannot change it in the form. Distinct from the {@code immutable} flag of the twin class field:
     * that one makes the field non-editable for everyone, so such a field arrives as {@link #TRANSIENT} (its
     * preset cannot be sent).
     */
    IMMUTABLE
}
