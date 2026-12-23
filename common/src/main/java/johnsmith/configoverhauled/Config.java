package johnsmith.configoverhauled;

import johnsmith.configoverhauled.api.core.Category;
import johnsmith.configoverhauled.api.core.ConfigManager;
import johnsmith.configoverhauled.api.core.Group;
import johnsmith.configoverhauled.api.core.property.MirrorableProperty;
import johnsmith.configoverhauled.api.core.property.Property;
import johnsmith.configoverhauled.api.data.KeyBind;
import johnsmith.configoverhauled.api.data.KeyCategory;
import johnsmith.configoverhauled.api.data.KeyCodes;
import johnsmith.configoverhauled.api.data.KeyModifier;
import johnsmith.configoverhauled.api.registry.ConfigRegistry;
import johnsmith.configoverhauled.impl.client.mods.LandmarkElevationMode;
import johnsmith.configoverhauled.impl.client.mods.TabBoundaryMode;
import johnsmith.configoverhauled.impl.client.mods.drop.DropReminderLevel;

import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Items;

public class Config {
    public static final ConfigManager MANAGER = ConfigRegistry.getOrCreateManager(Constants.MOD_ID)
            .withIntroduction()
            .setModIcon(Identifier.fromNamespaceAndPath(Constants.MOD_ID, "textures/gui/mod_icon.png"))
            .withManifest()
            .withIcon(Items.REPEATER)
            .withFallbackTexture(Identifier.withDefaultNamespace("textures/item/repeater.png"));

    public static final Category CATEGORY_CLIENT = MANAGER.define("client_settings")
            .asCategory()
            .withManifest()
            .withIcon(Items.COMPARATOR)
            .withFallbackTexture(Identifier.withDefaultNamespace("textures/item/comparator.png"));

    public static final Group GROUP_NAVIGATION = CATEGORY_CLIENT.define("navigation").asGroup();
    public static final Group GROUP_ALERT = CATEGORY_CLIENT.define("alert").asGroup();
    public static final Group GROUP_GUI = CATEGORY_CLIENT.define("gui").asGroup();
    public static final Group GROUP_DEBUG = CATEGORY_CLIENT.define("debug").asGroup();

    // --- Navigation ---
    public static final Property<Boolean> DOUBLE_CLICK_OPEN_CONFIG = GROUP_NAVIGATION.define("double_click_open_config")
            .asProperty()
            .clientSide()
            .asBoolean(true)
            .withComment("Allows double-clicking config or category buttons on the landing page to open them directly.")
            .register();

    public static final Property<TabBoundaryMode> TAB_BOUNDARY_MODE = GROUP_NAVIGATION.define("tab_boundary_mode")
            .asProperty()
            .clientSide()
            .asEnum(TabBoundaryMode.ADVANCE)
            .withComment("Controls whether pressing Tab at the end of a pane wraps within the same pane or advances to the next pane.")
            .register();

    public static final Property<LandmarkElevationMode> LANDMARK_ELEVATION_MODE = GROUP_NAVIGATION.define("landmark_elevation_mode")
            .asProperty()
            .clientSide()
            .asEnum(LandmarkElevationMode.ELEVATE_ON_LANDMARK_KEY)
            .withComment("Controls whether F6/Shift+F6 first elevates focus from a country back to its parent continent, or jumps directly while Escape elevates.")
            .register();

    public static final Property<KeyBind> KEY_FOCUS_SEARCH = GROUP_NAVIGATION.define("key_focus_search")
            .asProperty()
            .clientSide()
            .asKeyBind(KeyBind.of(KeyCodes.F, KeyModifier.CTRL))
            .excludeCategory(KeyCategory.MOUSE_PRIMARY)
            .excludeKey(KeyCodes.ESCAPE)
            .withComment("Shortcut to focus the outliner search bar on the Mods screen and Config Landing Page.")
            .register();

    public static final Property<KeyBind> KEY_NEXT_PANE = GROUP_NAVIGATION.define("key_next_pane")
            .asProperty()
            .clientSide()
            .asKeyBind(KeyBind.of(KeyCodes.F6))
            .excludeCategory(KeyCategory.MOUSE_PRIMARY)
            .excludeKey(KeyCodes.ESCAPE)
            .withComment("Shortcut to move keyboard focus to the next top-level continent/landmark.")
            .register();

    public static final Property<KeyBind> KEY_PREVIOUS_PANE = GROUP_NAVIGATION.define("key_previous_pane")
            .asProperty()
            .clientSide()
            .asKeyBind(KeyBind.of(KeyCodes.F6, KeyModifier.SHIFT))
            .excludeCategory(KeyCategory.MOUSE_PRIMARY)
            .excludeKey(KeyCodes.ESCAPE)
            .withComment("Shortcut to move keyboard focus to the previous top-level continent/landmark.")
            .register();

    public static final Property<KeyBind> KEY_NARRATOR_SPEAK = GROUP_NAVIGATION.define("key_narrator_speak")
            .asProperty()
            .clientSide()
            .asKeyBind(KeyBind.of(KeyCodes.SPACE, KeyModifier.SHIFT))
            .excludeCategory(KeyCategory.MOUSE_PRIMARY)
            .excludeKey(KeyCodes.ESCAPE)
            .withComment("Shortcut to stop the narrator if speaking, or repeat the currently focused landmark/element.")
            .register();

    // --- Alerts ---
    public static final Property<Boolean> SHOW_RELOAD_ALERT = GROUP_ALERT.define("show_reload_alert")
            .asProperty()
            .clientSide()
            .asBoolean(true)
            .withComment("Specifies whether to show a /reload alert for leaving the config screen after editing a LEVEL scoped config.")
            .register();

    public static final Property<DropReminderLevel> DROP_REMINDER_LEVEL = GROUP_ALERT.define("drop_reminder_level")
            .asProperty()
            .clientSide()
            .asEnum(DropReminderLevel.WARNING)
            .withComment("Minimum drag-and-drop finding severity that triggers a Quit Game reminder (ALL, WARNING, ERROR, OFF).")
            .register();

    // --- GUI ---
    public static final MirrorableProperty<Boolean> PREFIX_SUB_GROUPS = GROUP_GUI.define("prefix_sub_groups")
            .asProperty()
            .clientSide()
            .asBoolean(true)
            .withComment("Specifies whether sub-group headers should be prefixed with their parent group title (e.g., \"Parent: Child\").")
            .allowMirroring()
            .register();

    public static final Property<Boolean> USE_ACCESSIBLE_MODS_SCREEN = GROUP_GUI.define("use_accessible_mods_screen")
            .asProperty()
            .clientSide()
            .asBoolean(true)
            .withComment("Specifies whether opening the Mods menu uses Config Overhauled's accessible Mods screen instead of the native/Mod Menu screen.")
            .register();

    public static final Property<Boolean> HIDE_MODS_SCREEN_CYCLE_BUTTON = GROUP_GUI.define("hide_mods_screen_cycle_button")
            .asProperty()
            .clientSide()
            .asBoolean(false)
            .withComment("Hides the Mods screen switcher/cycle button on both Config Overhauled's Mods screen and the native/Mod Menu screen.")
            .register();

    public static final Property<Boolean> ENABLE_FESTIVE_DESCRIPTIONS = GROUP_GUI.define("enable_festive_descriptions")
            .asProperty()
            .clientSide()
            .asBoolean(true)
            .withComment("Enables seasonal April Fools, Halloween, and Christmas mod descriptions and festive ModMenu++ iconography.")
            .register();

    public static final Property<Boolean> ENABLE_FESTIVE_SNOW = GROUP_GUI.define("enable_festive_snow")
            .asProperty()
            .clientSide()
            .asBoolean(true)
            .withComment("Enables falling snow on Config Overhauled screens during the Christmas festive season.")
            .register();

    // --- Debug ---
    public static final Property<Integer> DATA_GEN_LINK_COLOR = GROUP_DEBUG.define("data_gen_link_color")
            .asProperty()
            .clientSide()
            .asRGBColor(0x00FFFF)
            .withComment("Specifies the default visualization color for generated data links.")
            .register();

    static {
        CurriculumConfig.init();
    }
}
