package johnsmith.configoverhauled.impl.client.mods;

/**
 * Controls how focus elevates from a country back to its parent continent when navigating with
 * {@code F6} / {@code Shift + F6} and {@code Escape}.
 */
public enum LandmarkElevationMode {
    /**
     * Pressing {@code F6} / {@code Shift + F6} while focused on a country first elevates focus to
     * the current continent; pressing again moves to the next/previous continent.
     */
    ELEVATE_ON_LANDMARK_KEY,
    /**
     * Pressing {@code F6} / {@code Shift + F6} jumps directly to the next/previous continent;
     * pressing {@code Escape} elevates focus to the current continent before closing the screen.
     */
    ELEVATE_ON_ESCAPE
}
