package johnsmith.configoverhauled;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Constants {
    public static final String MOD_ID = "config_overhauled";
    public static final String MOD_NAME = "Config Overhauled";
    public static final Logger LOG = LoggerFactory.getLogger(MOD_NAME);

    public static final String COMMAND_ROOT = MOD_ID;
    public static final String COMMAND_LOCALIZATION = "localization";
    public static final String COMMAND_DUMP = "dump";

    public static final String ARG_MOD_ID = "mod_id";
    public static final String ARG_ONLY_MISSING_ENTRIES = "onlyMissingEntries";
    public static final String ARG_FORMAT = "format";
    public static final String ARG_SCOPE = "scope";

    /**
     * Pure-primitive GUI layout, timing, and color constants shared across client screens and overlays.
     */
    public static final class Gui {
        private Gui() {}

        public static final int MODAL_MAX_WIDTH = 420;
        public static final int MODAL_MAX_HEIGHT = 250;
        public static final double SCROLL_STEP_PX = 18.0;
        public static final long NARRATOR_STOP_WINDOW_MS = 1500L;

        public static final int COLOR_WHITE = 0xFFFFFFFF;
        public static final int COLOR_TEXT_BODY = 0xFFE6E6E6;
        public static final int COLOR_TEXT_SECONDARY = 0xFFCCCCCC;
        public static final int COLOR_TEXT_MUTED = 0xFFAAAAAA;
        public static final int COLOR_CO_ACCENT = 0xFF55FFFF;
        public static final int COLOR_FOCUS_OUTLINE = 0x88FFFFFF;

        public static final int COLOR_STATUS_SUCCESS = 0xFF55FF55;
        public static final int COLOR_STATUS_WARNING = 0xFFFFCC55;
        public static final int COLOR_STATUS_ERROR = 0xFFFF6666;
        public static final int COLOR_HISTORY_OK = 0xFF88DD88;

        public static final int COLOR_BADGE_CO = 0xFF1F6E7A;
        public static final int COLOR_BADGE_LIBRARY = 0xFF4B5563;
        public static final int COLOR_BADGE_BUILTIN = 0xFF3F6212;
        public static final int COLOR_BADGE_CLIENT = 0xFF4338CA;
        public static final int COLOR_BADGE_DEPRECATED = 0xFF991B1B;
        public static final int COLOR_BADGE_SYNTHETIC = 0xFF374151;

        public static final int COLOR_ICON_NORMAL = 0xFFE0E0E0;
        public static final int COLOR_ICON_HOVER = 0xFFFFFFA0;
        public static final int COLOR_ICON_DISABLED = 0x80A0A0A0;
        public static final int COLOR_ICON_MUTED = 0x80909090;
    }
}
