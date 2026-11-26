package johnsmith.configoverhauled;

import johnsmith.configoverhauled.api.core.Category;
import johnsmith.configoverhauled.api.core.ConfigManager;
import johnsmith.configoverhauled.api.core.Group;
import johnsmith.configoverhauled.api.core.property.MirrorableProperty;
import johnsmith.configoverhauled.api.core.property.Property;
import johnsmith.configoverhauled.api.registry.ConfigRegistry;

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

    public static final Group GROUP_ACCESSIBILITY = CATEGORY_CLIENT.define("accessibility").asGroup();
    public static final Group GROUP_ALERT = CATEGORY_CLIENT.define("alert").asGroup();
    public static final Group GROUP_GUI = CATEGORY_CLIENT.define("gui").asGroup();

    public static final Property<Integer> DATA_GEN_LINK_COLOR = GROUP_ACCESSIBILITY.define("data_gen_link_color")
            .asProperty()
            .clientSide()
            .asRGBColor(0x00FFFF)
            .withComment("Specifies the default visualization color for generated data links.")
            .register();

    public static final Property<Boolean> DOUBLE_CLICK_OPEN_CONFIG = GROUP_ACCESSIBILITY.define("double_click_open_config")
            .asProperty()
            .clientSide()
            .asBoolean(true)
            .withComment("Allows double-clicking config or category buttons on the landing page to open them directly.")
            .register();

    public static final Property<Boolean> SHOW_RELOAD_ALERT = GROUP_ALERT.define("show_reload_alert")
            .asProperty()
            .clientSide()
            .asBoolean(true)
            .withComment("Specifies whether to show a /reload alert for leaving the config screen after editing a LEVEL scoped config.")
            .register();

    public static final MirrorableProperty<Boolean> PREFIX_SUB_GROUPS = GROUP_GUI.define("prefix_sub_groups")
            .asProperty()
            .clientSide()
            .asBoolean(true)
            .withComment("Specifies whether sub-group headers should be prefixed with their parent group title (e.g., \"Parent: Child\").")
            .allowMirroring()
            .register();

    static {
        CurriculumConfig.init();
    }
}