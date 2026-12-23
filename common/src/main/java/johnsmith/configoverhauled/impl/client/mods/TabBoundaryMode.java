package johnsmith.configoverhauled.impl.client.mods;

/**
 * Controls what happens when pressing {@code Tab} / {@code Shift + Tab} at the boundary of a
 * top-level continent's focusable countries.
 */
public enum TabBoundaryMode {
    /** Wraps focus back to the first/last country within the same continent. */
    WRAP,
    /** Advances focus into the next/previous continent automatically. */
    ADVANCE
}
