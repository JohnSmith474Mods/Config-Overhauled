package johnsmith.configoverhauled;

import com.mojang.serialization.Codec;

import johnsmith.configoverhauled.api.core.Category;
import johnsmith.configoverhauled.api.core.ConfigContainer;
import johnsmith.configoverhauled.api.core.Group;
import johnsmith.configoverhauled.api.core.property.MirrorableProperty;
import johnsmith.configoverhauled.api.core.property.Property;
import johnsmith.configoverhauled.api.data.BoundConflictPolicy;
import johnsmith.configoverhauled.api.data.KeyBind;
import johnsmith.configoverhauled.api.data.KeyCategory;
import johnsmith.configoverhauled.api.data.KeyCodes;
import johnsmith.configoverhauled.api.data.KeyModifier;
import johnsmith.configoverhauled.curriculum.IntRange;
import johnsmith.configoverhauled.curriculum.IntRangeProperty;

import net.minecraft.ChatFormatting;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Interactive 5-lesson serial curriculum demonstrating Config Overhauled's public API and UI
 * capabilities for both players and mod developers.
 * <p>
 * This class doubles as a runnable, annotated reference schema bundled in the mod's sources and
 * Javadoc JARs. Every built-in property type, scope, fluent builder modifier, and custom
 * {@link johnsmith.configoverhauled.api.core.property.PropertyType} extension is exercised here:
 * <ol>
 *     <li>{@link #LESSON_BASICS} — Primitive controls, static &amp; draft-aware dynamic bounds,
 *         {@link BoundConflictPolicy}, and composable custom validators.</li>
 *     <li>{@link #LESSON_RICH_TYPES} — RGB/ARGB colors, client-side {@link KeyBind} capture &amp; exclusions,
 *         size-constrained unique lists, single/multi Block &amp; Item registry pickers, and a public-API
 *         custom {@link IntRangeProperty}.</li>
 *     <li>{@link #LESSON_HIERARCHY} — Arbitrary-depth recursive sub-groups ({@link Group.IConfigStep#asSubGroup()}).</li>
 *     <li>{@link #LESSON_SCOPES} — Mixing {@code CLIENT}, {@code GLOBAL}, and {@code LEVEL} scopes
 *         inside a single category.</li>
 *     <li>{@link #LESSON_POWER_TOOLS} — Search tags, modal utilities, label styling &amp; automatic
 *         label interpolation, custom translation keys, transactional {@code onChanged} listeners,
 *         and compile-time {@link MirrorableProperty} mirroring.</li>
 * </ol>
 * <p>
 * Defined in its own class as a named sub-config ({@code curriculum}) to illustrate modular
 * multi-file configuration authoring without cluttering {@link Config}. For the matching custom
 * property and client widget implementation, see {@link IntRangeProperty} and
 * {@code johnsmith.configoverhauled.curriculum.client.CurriculumClient}.
 */
public final class CurriculumConfig {
    /**
     * Sample enumeration used by {@link #PRESET_DIFFICULTY} to demonstrate Config Overhauled's
     * built-in case-insensitive enum serialization and cycling button widget.
     */
    public enum CurriculumPreset {
        /** Introductory preset option. */
        BEGINNER,
        /** Mid-tier preset option. */
        INTERMEDIATE,
        /** Advanced preset option. */
        ARCHITECT
    }

    /**
     * Named sub-config container ({@code curriculum}) hosting all five interactive lessons.
     * Generates its own scope-split TOML files ({@code curriculum-client.toml},
     * {@code curriculum-global.toml}, and per-world {@code curriculum-level.toml}).
     */
    public static final ConfigContainer CURRICULUM = Config.MANAGER
            .define("curriculum")           // Starts a named config definition on the mod's ConfigManager
            .asSubConfig()                  // Registers a separate config file family (curriculum-*.toml) alongside the main config
            .withManifest()                 // Enables a localized landing-page manifest (<translationKey>.manifest)
            .withIcon(Items.KNOWLEDGE_BOOK) // Renders an ItemStack icon on the landing page once a world is loaded
            .withFallbackTexture(           // Texture fallback used on the title screen before item models load
                    Identifier.withDefaultNamespace("textures/item/knowledge_book.png")
            );

    // region Lesson 1: Basics & Input Widgets

    /** Lesson 1 category: core primitive widgets, dependent dynamic bounds, and custom validators. */
    public static final Category LESSON_BASICS = CURRICULUM
            .define("basics")
            .asCategory() // Registers a top-level category tab inside this config container
            .withManifest()
            .withIcon(Items.LEVER)
            .withFallbackTexture(Identifier.withDefaultNamespace("textures/item/lever.png"));

    /** Group containing standard primitive controls (boolean, int, long, double, string, enum). */
    public static final Group GROUP_PRIMITIVES = LESSON_BASICS
            .define("primitives")
            .asGroup(); // Creates a collapsible top-level group section inside the category

    /** Standard boolean toggle demonstrating {@code asBoolean} and client-side scoping. */
    public static final Property<Boolean> TOGGLE_SWITCH = GROUP_PRIMITIVES
            .define("toggle_switch")
            .asProperty()    // Branches the group definition into the fluent property builder
            .clientSide()    // Scopes this property to *-client.toml (local to the player, never server-synced)
            .asBoolean(true) // Binds a boolean property with its default value
            .withComment(    // Appends a TOML comment line (chain multiple calls for multi-line comments)
                    "Lesson 1: Boolean toggle widget (click or press Enter/Space when focused)."
            )
            .register();     // Finalizes validation specs and binds the property to the ConfigManager

    /** Bounded integer {@code [0..64]} demonstrating static numeric ranges and step hints. */
    public static final Property<Integer> BOUNDED_INTEGER = GROUP_PRIMITIVES
            .define("bounded_integer")
            .asProperty()
            .clientSide()
            .asInteger(16) // Binds a 32-bit integer property with its default value
            .range(0, 64)  // Enforces static inclusive [min..max] bounds on disk, network, and GUI input
            .step(1)       // Declares the preferred numeric increment step for controls and future sliders
            .withComment("Lesson 1: Bounded integer input [0..64] with inline validation and detailed Edit (pencil) modal.")
            .withComment("Defined using the fluent F-Bounded .asInteger(16).range(0, 64).step(1) pipeline.")
            .register();

    /** Unbounded 64-bit integer suitable for world seeds, timestamps, or large counters. */
    public static final Property<Long> LARGE_COUNTER = GROUP_PRIMITIVES
            .define("large_counter")
            .asProperty()
            .clientSide()
            .asLong(202601L) // Binds a 64-bit long property with its default value
            .withComment("Lesson 1: 64-bit long integer input for seeds, timestamps, or large counters.")
            .register();

    /** Bounded double-precision decimal {@code [0.1..10.0]} demonstrating fractional numeric input. */
    public static final Property<Double> PRECISE_MULTIPLIER = GROUP_PRIMITIVES
            .define("precise_multiplier")
            .asProperty()
            .clientSide()
            .asDouble(1.5D) // Binds a 64-bit floating-point double property with its default value
            .range(0.1D, 10.0D)
            .step(0.1D)
            .withComment("Lesson 1: Bounded floating-point double input [0.1..10.0].")
            .register();

    /** String property capped at 64 characters via {@link Group.IStringBuilder#maxLength(int)}. */
    public static final Property<String> GREETING_TEXT = GROUP_PRIMITIVES
            .define("greeting_text")
            .asProperty()
            .clientSide()
            .asString("Hello, Config Overhauled!") // Binds a string property with its default value
            .maxLength(64)                         // Rejects strings exceeding the specified character limit
            .withComment("Lesson 1: String input with inline editing, maxLength(64) validation, and expanded Edit (pencil) modal.")
            .register();

    /** Enum property cycling through {@link CurriculumPreset} using the built-in enum codec. */
    public static final Property<CurriculumPreset> PRESET_DIFFICULTY = GROUP_PRIMITIVES
            .define("preset_difficulty")
            .asProperty()
            .clientSide()
            .asEnum(CurriculumPreset.BEGINNER) // Binds an enum property using the built-in case-insensitive enum codec
            .withComment("Lesson 1: Enum cycle button using Config Overhauled's built-in case-insensitive enum codec.")
            .register();

    /** Group demonstrating live draft-aware dependent numeric bounds and conflict resolution. */
    public static final Group GROUP_DEPENDENT = LESSON_BASICS.define("dependent_bounds").asGroup();

    /** Lower anchor {@code [1..50]} whose staged or saved value dynamically drives {@link #DEPENDENT_CEILING}'s minimum. */
    public static final Property<Integer> BASE_THRESHOLD = GROUP_DEPENDENT
            .define("base_threshold")
            .asProperty()
            .clientSide()
            .asInteger(20)
            .range(1, 50)
            .step(1)
            .withComment("Lesson 1 (Dependent Bounds): Lower anchor value [1..50].")
            .withComment("Raising this dynamically previews an upward shift on 'dependent_ceiling' (Base Threshold + 5) even before saving!")
            .register();

    /** Upper anchor {@code [10..60]} whose staged or saved value dynamically drives {@link #DEPENDENT_CEILING}'s maximum. */
    public static final Property<Integer> UPPER_CAP = GROUP_DEPENDENT
            .define("upper_cap")
            .asProperty()
            .clientSide()
            .asInteger(45)
            .range(10, 60)
            .step(1)
            .withComment("Lesson 1 (Dependent Bounds): Upper anchor value [10..60].")
            .withComment("Lowering this below Base Threshold + 5 triggers BoundConflictPolicy.PREFER_LOWER on 'dependent_ceiling'!")
            .register();

    /**
     * Dynamically bounded integer whose effective interval is {@code [BASE_THRESHOLD + 5 .. UPPER_CAP]}.
     * Uses {@link BoundConflictPolicy#PREFER_LOWER} so that when the two anchors cross
     * (e.g., {@code BASE_THRESHOLD = 45}, {@code UPPER_CAP = 20}), the value pins cleanly to the lower bound.
     */
    public static final Property<Integer> DEPENDENT_CEILING = GROUP_DEPENDENT
            .define("dependent_ceiling")
            .asProperty()
            .clientSide()
            .asInteger(30)
            .range(() -> BASE_THRESHOLD.get() + 5, UPPER_CAP)  // Binds live Supplier bounds (Properties implement Supplier<T>) that preview staged drafts live
            .onBoundConflict(BoundConflictPolicy.PREFER_LOWER) // Resolves inverted dynamic bounds (lower > upper) by pinning to the lower bound
            .step(1)
            .withComment("Lesson 1 (Dependent Bounds): Dynamically bounded to [base_threshold + 5 .. upper_cap].")
            .withComment("Defined via .range(() -> BASE_THRESHOLD.get() + 5, UPPER_CAP).onBoundConflict(BoundConflictPolicy.PREFER_LOWER).")
            .withComment("Try staging Base Threshold = 45 and Upper Cap = 20 to watch draft-aware bounds pin cleanly!")
            .register();

    /** Group demonstrating composable custom predicates and regular-expression validators. */
    public static final Group GROUP_VALIDATORS = LESSON_BASICS.define("custom_validators").asGroup();

    /** Bounded integer {@code [2..256]} restricted to powers of two via {@link Group.IOptionalStep#withValidator}. */
    public static final Property<Integer> POWER_OF_TWO_SIZE = GROUP_VALIDATORS
            .define("power_of_two_size")
            .asProperty()
            .clientSide()
            .asInteger(16)
            .range(2, 256)
            .withValidator(v -> (v & (v - 1)) == 0, "Must be a power of two (2, 4, 8, 16, 32, 64, 128, 256)") // Appends a custom validation predicate with a GUI/log error message
            .withComment("Lesson 1 (Custom Validators): Bounded [2..256] AND restricted to powers of two via .withValidator(...).")
            .withComment("Try entering 15 inline or in the Edit modal to see live custom validation feedback.")
            .register();

    /** String property composing {@code maxLength}, regex {@code pattern}, and a custom predicate validator. */
    public static final Property<String> CUSTOM_IDENTIFIER = GROUP_VALIDATORS
            .define("custom_identifier")
            .asProperty()
            .clientSide()
            .asString("my_mod:example_entry")
            .maxLength(48)
            .pattern("^[a-z0-9_.-]+:[a-z0-9_./-]+$", "Must be a lowercase namespace:path identifier") // Enforces a regular expression match with an optional custom error message
            .withValidator(s -> !s.startsWith("minecraft:"), "Reserved 'minecraft:' namespace is not allowed")
            .withComment("Lesson 1 (Custom Validators): Composes .maxLength(48), .pattern(...), and chained .withValidator(...).")
            .withComment("Try 'UPPER:bad' (pattern check) or 'minecraft:stone' (custom predicate check)!")
            .register();

    // endregion

    // region Lesson 2: Colors, Lists & Registries

    /** Lesson 2 category: RGB/ARGB color pickers, structured lists, registry pickers, and custom property types. */
    public static final Category LESSON_RICH_TYPES = CURRICULUM
            .define("rich_types")
            .asCategory()
            .withManifest()
            .withIcon(Items.DYE.cyan())
            .withFallbackTexture(Identifier.withDefaultNamespace("textures/item/cyan_dye.png"));

    /** Group showcasing opaque RGB and translucent ARGB color pickers. */
    public static final Group GROUP_COLORS = LESSON_RICH_TYPES.define("colors").asGroup();

    /** Group showcasing client-side {@link KeyBind} properties with chord capture, side cycling, and opt-out exclusions. */
    public static final Group GROUP_KEYBINDS = LESSON_RICH_TYPES.define("keybinds").asGroup();

    /** Group showcasing Codec-backed lists and single/multi Block &amp; Item registry pickers. */
    public static final Group GROUP_COLLECTIONS = LESSON_RICH_TYPES.define("collections").asGroup();

    /** Group showcasing a third-party-style custom {@link johnsmith.configoverhauled.api.core.property.PropertyType}. */
    public static final Group GROUP_CUSTOM_TYPES = LESSON_RICH_TYPES.define("custom_types").asGroup();

    /** Opaque 24-bit RGB color property with inline hex editing and visual HSV picker popup. */
    public static final Property<Integer> ACCENT_RGB = GROUP_COLORS
            .define("accent_rgb")
            .asProperty()
            .clientSide()
            .asRGBColor(0x38BDF8) // Binds an opaque 24-bit RGB color (0xRRGGBB) with an HSV color picker
            .withComment("Lesson 2: Opaque RGB color picker with live HSV wheel and Hex input.")
            .register();

    /** Translucent 32-bit ARGB color property with alpha slider and checkerboard swatch preview. */
    public static final Property<Integer> OVERLAY_ARGB = GROUP_COLORS
            .define("overlay_argb")
            .asProperty()
            .clientSide()
            .asARGBColor(0xB01E293B) // Binds a translucent 32-bit ARGB color (0xAARRGGBB) with alpha channel support
            .withComment("Lesson 2: Translucent ARGB color picker with Alpha channel and checkerboard preview.")
            .register();

    /**
     * Client-side editor shortcut ({@code Ctrl + Z}) demonstrating {@link Group.IClientTypeStep#asKeyBind(KeyBind)}
     * together with opt-out category and individual key exclusions.
     */
    public static final Property<KeyBind> EDITOR_UNDO_SHORTCUT = GROUP_KEYBINDS
            .define("editor_undo_shortcut")
            .asProperty()
            .clientSide()
            .asKeyBind(KeyBind.of(KeyCodes.Z, KeyModifier.CTRL)) // Binds a client-side KeyBind supporting keys, mouse buttons, and modifier chords
            .excludeCategory(KeyCategory.MOUSE_PRIMARY)          // Opts out of Left/Right mouse clicks while keeping all other buttons allowed
            .excludeKey(KeyCodes.ESCAPE)                         // Opts out of an individual key via KeyCodes constants
            .withComment("Lesson 2: Client-side KeyBind chord (Ctrl + Z) with .excludeCategory(MOUSE_PRIMARY) and .excludeKey(ESCAPE).")
            .withComment("Click the row button directly to open the capture modal (supports keyboard, mouse, modifiers, and chords).")
            .register();

    /**
     * Client-side modifier-only key binding ({@code Left Shift}) demonstrating Left/Right/Any side cycling
     * and non-blocking same-mod conflict detection against {@link #EDITOR_UNDO_SHORTCUT}.
     */
    public static final Property<KeyBind> INSPECT_MODIFIER = GROUP_KEYBINDS
            .define("inspect_modifier")
            .asProperty()
            .clientSide()
            .asKeyBind(KeyBind.of(KeyCodes.LEFT_SHIFT)) // Modifier-only bind distinguishing Left/Right by default (with Any-side cycling in modal)
            .withComment("Lesson 2: Modifier-only KeyBind defaulting to Left Shift. Use the Side button in the modal to cycle Left / Right / Any.")
            .register();

    /** Codec-backed string list enforcing 1–6 unique entries with Structured and Raw JSON editor modes. */
    public static final Property<List<String>> FAVORITE_TAGS = GROUP_COLLECTIONS
            .define("favorite_tags")
            .asProperty()
            .clientSide()
            .asList(         // Binds a homogeneous list serialized with the supplied element Codec
                    List.of("#scope:client", "#modified", "#group:colors"),
                    Codec.STRING
            )
            .sizeRange(1, 6) // Enforces inclusive minimum and maximum element counts on the list
            .unique()        // Rejects duplicate elements in the list
            .withComment("Lesson 2: List property featuring Structured reorderable rows, sizeRange(1, 6) + unique() validation, and Raw JSON editing.")
            .register();

    /** Single {@link Block} registry selector property. */
    public static final Property<Block> FEATURED_BLOCK = GROUP_COLLECTIONS
            .define("featured_block")
            .asProperty()
            .clientSide()
            .asBlock(Blocks.BOOKSHELF) // Binds a single Block registry reference with a searchable block picker
            .withComment("Lesson 2: Single Block registry selector.")
            .register();

    /** Single {@link Item} registry selector property. */
    public static final Property<Item> FEATURED_ITEM = GROUP_COLLECTIONS
            .define("featured_item")
            .asProperty()
            .clientSide()
            .asItem(Items.COMPASS) // Binds a single Item registry reference with a searchable item picker
            .withComment("Lesson 2: Single Item registry selector.")
            .register();

    /** Multi-select ordered {@link Block} registry list property. */
    public static final Property<List<Block>> PALETTE_BLOCKS = GROUP_COLLECTIONS
            .define("palette_blocks")
            .asProperty()
            .clientSide()
            .asBlocks( // Binds an ordered list of Block registry references with a dual-list picker
                    List.of(Blocks.OAK_PLANKS, Blocks.BOOKSHELF, Blocks.CHISELED_BOOKSHELF)
            )
            .withComment("Lesson 2: Multi-Block registry picker with search and ordering.")
            .register();

    /** Multi-select ordered {@link Item} registry list property. */
    public static final Property<List<Item>> STARTER_ITEMS = GROUP_COLLECTIONS
            .define("starter_items")
            .asProperty()
            .clientSide()
            .asItems(List.of(Items.WRITABLE_BOOK, Items.SPYGLASS)) // Binds an ordered list of Item registry references with a dual-list picker
            .withComment("Lesson 2: Multi-Item registry picker with search and ordering.")
            .register();

    /**
     * Custom {@link IntRange} property demonstrating how external mods plug a custom
     * {@link johnsmith.configoverhauled.api.core.property.PropertyType} and specialized builder into the fluent pipeline.
     *
     * @see IntRangeProperty
     */
    public static final Property<IntRange> BONUS_ROLL_RANGE = GROUP_CUSTOM_TYPES
            .define("bonus_roll_range")
            .asProperty()
            .clientSide()
            .as(IntRangeProperty.TYPE, new IntRange(4, 12)) // Plugs a custom PropertyType and its specialized builder directly into the pipeline
            .bounds(0, 64)                                  // Custom IntRangeProperty.Builder modifier constraining both endpoints to [min..max]
            .minSpan(2)                                     // Custom IntRangeProperty.Builder modifier requiring (max - min) >= minSpan
            .withComment("Lesson 2 (Custom PropertyType): Inclusive [min..max] integer range built purely from Config Overhauled's public API.")
            .withComment("Defined via .as(IntRangeProperty.TYPE, new IntRange(4, 12)).bounds(0, 64).minSpan(2).")
            .register();

    // endregion

    // region Lesson 3: Groups & Recursive Sub-Groups

    /** Lesson 3 category: collapsible groups and arbitrary-depth recursive sub-group nesting. */
    public static final Category LESSON_HIERARCHY = CURRICULUM
            .define("hierarchy")
            .asCategory()
            .withManifest()
            .withIcon(Items.MAP)
            .withFallbackTexture(Identifier.withDefaultNamespace("textures/item/map.png"));

    /** Depth-0 root group hosting a direct property and a chain of nested sub-groups. */
    public static final Group GROUP_ROOT_SECTION = LESSON_HIERARCHY.define("root_section").asGroup();

    /** Top-level property sitting directly inside {@link #GROUP_ROOT_SECTION}. */
    public static final Property<Boolean> SECTION_ENABLED = GROUP_ROOT_SECTION
            .define("section_enabled")
            .asProperty()
            .clientSide()
            .asBoolean(true)
            .withComment("Lesson 3: Top-level group property. Right-click the group header above to collapse or expand.")
            .register();

    /** Depth-1 sub-group nested inside {@link #GROUP_ROOT_SECTION}. */
    public static final Group SUBGROUP_NESTED_BRANCH = GROUP_ROOT_SECTION
            .define("nested_branch")
            .asSubGroup(); // Creates a nested sub-group beneath the parent group (supports arbitrary depth)

    /** String property sitting inside the depth-1 sub-group {@link #SUBGROUP_NESTED_BRANCH}. */
    public static final Property<String> BRANCH_LABEL = SUBGROUP_NESTED_BRANCH
            .define("branch_label")
            .asProperty()
            .clientSide()
            .asString("Depth 1")
            .withComment("Lesson 3: Property inside a depth-1 sub-group framed by dotted divider lines.")
            .register();

    /** Depth-2 sub-group nested inside {@link #SUBGROUP_NESTED_BRANCH}. */
    public static final Group SUBGROUP_DEEP_LEAF = SUBGROUP_NESTED_BRANCH.define("deep_leaf").asSubGroup();

    /** Bounded integer sitting inside the depth-2 sub-group {@link #SUBGROUP_DEEP_LEAF}. */
    public static final Property<Integer> LEAF_POWER = SUBGROUP_DEEP_LEAF
            .define("leaf_power")
            .asProperty()
            .clientSide()
            .asInteger(42)
            .range(0, 100)
            .withComment("Lesson 3: Property inside a depth-2 sub-group demonstrating arbitrary nesting depth.")
            .register();

    /** Second property inside {@link #SUBGROUP_DEEP_LEAF} illustrating multi-property nested blocks. */
    public static final Property<Boolean> LEAF_ACTIVE = SUBGROUP_DEEP_LEAF
            .define("leaf_active")
            .asProperty()
            .clientSide()
            .asBoolean(true)
            .withComment("Lesson 3: Second property inside a depth-2 sub-group.")
            .register();

    // endregion

    // region Lesson 4: Client, Global & Level Scopes

    /** Lesson 4 category: side-by-side comparison of {@code CLIENT}, {@code GLOBAL}, and {@code LEVEL} scopes. */
    public static final Category LESSON_SCOPES = CURRICULUM
            .define("scopes")
            .asCategory()
            .withManifest()
            .withIcon(Items.ENDER_EYE)
            .withFallbackTexture(Identifier.withDefaultNamespace("textures/item/ender_eye.png"));

    /** Group mixing all three synchronization scopes inside a single category tab. */
    public static final Group GROUP_SCOPE_EXAMPLES = LESSON_SCOPES.define("scope_examples").asGroup();

    /** Client-scoped float demonstrating {@code asFloat} and local {@code curriculum-client.toml} persistence. */
    public static final Property<Float> CLIENT_HUD_SCALE = GROUP_SCOPE_EXAMPLES
            .define("client_hud_scale")
            .asProperty()
            .clientSide()
            .asFloat(1.0F) // Binds a 32-bit floating-point float property with its default value
            .range(0.5F, 2.0F)
            .withComment("Lesson 4 (CLIENT): Stored locally in curriculum-client.toml and always editable.")
            .register();

    /** Server-synced global double stored in {@code curriculum-global.toml} and locked for non-operators in multiplayer. */
    public static final Property<Double> GLOBAL_XP_MULTIPLIER = GROUP_SCOPE_EXAMPLES
            .define("global_xp_multiplier")
            .asProperty()
            .globalSide() // Scopes this property to *-global.toml (server-synced, operator-locked in multiplayer)
            .asDouble(1.0D)
            .range(0.1D, 10.0D)
            .withComment("Lesson 4 (GLOBAL): Stored in curriculum-global.toml and synced from server to clients.")
            .register();

    /** Per-world boolean stored in {@code world/serverconfig/} and shown only while loaded into a world. */
    public static final Property<Boolean> LEVEL_WEATHER_CYCLE = GROUP_SCOPE_EXAMPLES
            .define("level_weather_cycle")
            .asProperty()
            .levelSide() // Scopes this property per-world in serverconfig/ (only visible while loaded in a world)
            .asBoolean(true)
            .withComment("Lesson 4 (LEVEL): Stored per-world in serverconfig/ and only visible while in a world.")
            .register();

    // endregion

    // region Lesson 5: Search, Shortcuts & Manifests

    /** Lesson 5 category: smart search tags, modal shortcuts, label styling, translation overrides, and reactive listeners. */
    public static final Category LESSON_POWER_TOOLS = CURRICULUM
            .define("power_tools")
            .asCategory()
            .withManifest()
            .withIcon(Items.SPYGLASS)
            .withFallbackTexture(Identifier.withDefaultNamespace("textures/item/spyglass.png"));

    /** Group showcasing search filters ({@code #id:}, {@code #modified}) and modal ID/translation-key copying. */
    public static final Group GROUP_NAVIGATION = LESSON_POWER_TOOLS.define("navigation").asGroup();

    /** Target boolean for practicing plain-text and {@code #id:} search queries. */
    public static final Property<Boolean> SEARCH_ME_BY_NAME = GROUP_NAVIGATION
            .define("search_me_by_name")
            .asProperty()
            .clientSide()
            .asBoolean(false)
            .withComment("Lesson 5: Try typing 'search' or '#id:search_me_by_name' into the search bar below.")
            .register();

    /** Target integer for practicing the {@code #modified} search filter. */
    public static final Property<Integer> MODIFY_ME_FOR_FILTER = GROUP_NAVIGATION
            .define("modify_me_for_filter")
            .asProperty()
            .clientSide()
            .asInteger(10)
            .range(1, 100)
            .withComment("Lesson 5: Change this value, then type '#modified' in the search bar to filter modified entries.")
            .register();

    /** Target string for practicing {@code Copy ID} and {@code Shift+Click} translation-key copying inside the Edit modal. */
    public static final Property<String> COPY_MY_ID_IN_POPUP = GROUP_NAVIGATION
            .define("copy_my_id_in_popup")
            .asProperty()
            .clientSide()
            .asString("Click Edit (pencil) then Copy ID!")
            .withComment("Lesson 5: Open the Edit (pencil) modal to copy this property's ID or Shift+Click to copy its translation key.")
            .register();

    /** Group showcasing developer-focused builder utilities: label styling, key overrides, and commit listeners. */
    public static final Group GROUP_BUILDER_UTILITIES = LESSON_POWER_TOOLS.define("builder_utilities").asGroup();

    /**
     * Intentionally omits a label translation key in {@code en_us.json} to demonstrate automatic
     * {@code snake_case -> Title Case} label interpolation combined with {@link Group.IOptionalStep#withLabelStyle(ChatFormatting...)}.
     */
    public static final Property<Boolean> STYLED_FALLBACK_LABEL = GROUP_BUILDER_UTILITIES
            .define("styled_fallback_label")
            .asProperty()
            .clientSide()
            .asBoolean(true)
            .withLabelStyle(ChatFormatting.AQUA, ChatFormatting.ITALIC) // Merges ChatFormatting styles onto the resolved (or auto-interpolated) GUI label
            .withComment("Lesson 5 (Label Styling & Interpolation): Intentionally has no lang entry for its label.")
            .withComment("Config Overhauled interpolates 'styled_fallback_label' -> 'Styled Fallback Label' and merges .withLabelStyle(AQUA, ITALIC).")
            .register();

    /**
     * Demonstrates overriding the canonical localization key via {@link Group.IOptionalStep#withTranslationKey(String)}
     * and applying an arbitrary RGB hex color via {@link Group.IOptionalStep#withLabelStyle(java.util.function.UnaryOperator)}.
     */
    public static final Property<String> CUSTOM_KEY_PROPERTY = GROUP_BUILDER_UTILITIES
            .define("custom_key_property")
            .asProperty()
            .clientSide()
            .asString("Shared translation key")
            .withTranslationKey("config_overhauled.curriculum.shared_custom_key") // Overrides the default canonical localization key for both label and .tooltip
            .withLabelStyle(style -> style.withColor(0xFFD700))
            .withComment("Lesson 5 (Custom Translation Key): Overrides the canonical key via .withTranslationKey(...) and applies a hex color via .withLabelStyle(UnaryOperator<Style>).")
            .withComment("Open the Edit modal and Shift+Click 'Copy ID' to inspect the overridden key!")
            .register();

    /** Tracks how many times {@link #REACTIVE_TOGGLE} has been committed during the active game session. */
    private static final AtomicInteger REACTIVE_COMMIT_COUNT = new AtomicInteger(0);

    /**
     * Boolean property demonstrating {@link Group.IOptionalStep#onChanged(java.util.function.BiConsumer)}.
     * Because GUI edits are staged transactionally, the listener only fires once the player commits via Save
     * (or when disk load / server sync changes the active value), receiving {@code (oldValue, newValue)} directly
     * without requiring a static self-reference or manual {@link Property#get()} call.
     */
    public static final Property<Boolean> REACTIVE_TOGGLE = GROUP_BUILDER_UTILITIES
            .define("reactive_toggle")
            .asProperty()
            .clientSide()
            .asBoolean(false)
            .onChanged((oldValue, newValue) -> { // Registers a persistent transition listener (0-arg Listener, 1-arg Consumer<T>, or 2-arg BiConsumer<T, T>)
                int count = REACTIVE_COMMIT_COUNT.incrementAndGet();
                Constants.LOG.info("[Config Overhauled Curriculum] reactive_toggle committed (#{}): {} -> {}", count, oldValue, newValue);
            })
            .withComment("Lesson 5 (Reactive Listener): Attaches an .onChanged((oldValue, newValue) -> ...) callback that only fires when committed or loaded with a changed value.")
            .register();

    /**
     * Mirrored view of {@link Config#PREFIX_SUB_GROUPS} demonstrating compile-time opt-in property
     * mirroring via {@link Group.IOptionalStep#allowMirroring()} and
     * {@link Group#mirrorProperty(MirrorableProperty)}.
     * <p>
     * Editing this row updates {@code main-client.toml} directly without duplicating disk storage,
     * translation keys, or network sync in {@code curriculum-client.toml}. Dependent mods mirroring
     * an opted-in library property can also supply an external default override via
     * {@link Group#mirrorProperty(MirrorableProperty, Object)}.
     */
    public static final MirrorableProperty<Boolean> MIRRORED_PREFIX_SUB_GROUPS = GROUP_BUILDER_UTILITIES
            .mirrorProperty(Config.PREFIX_SUB_GROUPS); // Mirrors an opted-in MirrorableProperty without duplicating disk storage or sync

    // endregion

    private CurriculumConfig() {}

    /**
     * Triggers static initialization of the curriculum sub-config so all lessons
     * are registered prior to {@link Config#MANAGER}'s {@code init()} call.
     */
    public static void init() {
        // Static fields register the sub-config, categories, groups, and properties.
    }
}
