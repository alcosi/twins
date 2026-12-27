package org.twins.face.enums.widget;

/**
 * Default visibility of a WT001 table column ({@code face_wt001_column.visibility}) — one value instead of the
 * former {@code show_by_default} boolean flag, so that a pinned column cannot be configured as hidden.
 */
public enum FaceWT001ColumnVisibility {
    /**
     * The column is visible before the user changes the column set (the former {@code show_by_default = true}).
     */
    SHOW,

    /**
     * The column is hidden until the user turns it on (the former {@code show_by_default = false}).
     */
    HIDE,

    /**
     * Counts as shown (the deprecated {@code showByDefault} DTO field is true) and additionally the column
     * stays visible to the client during horizontal scrolling of the table.
     */
    PIN
}
