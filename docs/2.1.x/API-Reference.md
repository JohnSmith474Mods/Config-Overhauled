---
description: "Complete package index and quick-reference signatures for the Config Overhauled 2.1.0 public API under johnsmith.configoverhauled.api."
---

# API Reference

All stable public APIs live under **`johnsmith.configoverhauled.api.*`**. Avoid importing classes under `johnsmith.configoverhauled.impl.*`—every common, dynamic, and client GUI extension point is accessible strictly through the `api` packages below.

---

## Package Overview

| Package | Physical Side | Contents |
| :--- | :--- | :--- |
| `api.core` | Common | `ConfigManager`, `ConfigContainer`, `Category`, `Group`, `ConfigEditSession`, `IIconFallbackStep` |
| `api.core.property` | Common | `Property`, `MirrorableProperty`, `AbstractProperty`, `AbstractPropertyBuilder`, `PropertySpec`, `PropertyType`, `PropertyBuildContext` |
| `api.data` | Common | `ConfigScope`, `ConfigDescription`, `BoundConflictPolicy`, `Color`, `KeyBind`, `KeyCodes`, `KeyModifier`, `KeyCategory` |
| `api.registry` | Common | `ConfigRegistry`, `DynamicPropertyTypeRegistry` |
| `api.factory` | Common | `ConfigFactory`, `DynamicPropertyContext`, `PropertyFactory` |
| `api.listener` | Common | `AbstractPropertyListener`, `BoundedPropertyListener`, and 12 concrete typed listeners |
| `api.client.input` | **Client Only** | `KeyBindHelper` |
| `api.client.gui` | **Client Only** | `ConfigTextResolver`, `RenderableIcon`, `SafeIconRenderer` |
| `api.client.gui.entry` | **Client Only** | `ConfigEntry`, `AbstractConfigEntry`, `AbstractOptionEntry`, `AbstractTextOptionEntry`, `AbstractButtonOptionEntry`, `AbstractListButtonEntry` |
| `api.client.gui.popup` | **Client Only** | `ConfigPopup`, `AbstractConfigPopup` |
| `api.client.gui.factory` | **Client Only** | `WidgetFactory` |
| `api.client.gui.registry` | **Client Only** | `WidgetRegistry` |
| `api.client.gui.screen` | **Client Only** | `ConfigScreen`, `ConfigScreenFactory` |
| `api.client.mods` | **Client Only** | `ModCatalog`, `DiscoveredMod`, `ModLink`, `ModBadge`, `CatalogMode`, `DiscoverySource`, `ModsScreenFactory` |

---

## `api.core`

### `ConfigManager`
* **Identity & Logging:** `modId()`, `logger()`, `logInfo(...)`, `logWarn(...)`, `logError(...)`, `logDebug(...)`
* **Lifecycle & Disk I/O:** `init()`, `init(Path)`, `attachServerConfig(MinecraftServer)`, `detachServerConfig()`, `loadScope(ConfigScope)`, `saveScope(ConfigScope)`, `load()`, `save()`, `saveAll()`, `getConfigDirectory()`
* **Hierarchy:** `mainConfig()`, `getConfig(String)`, `getConfigs()`, `hasSubConfigs()`, `define(String)` -> `IManagerDefineStep` (`asSubConfig()`, `asCategory()`), `getAllProperties()`, `findProperty(ConfigDescription)`, `getOrCreateDynamicProperty(...)`
* **Landing Page & Icons:** `withIntroduction()`, `withIntroduction(String)`, `introductionKey()`, `setModIcon(@Nullable Identifier)`, `modIcon()`, `withManifest()`, `withManifest(String)`, `withIconTexture(Identifier)`, `withIcon(Identifier|ItemLike)` -> `IIconFallbackStep<ConfigManager>`, `setLandingPageEnabled(boolean)`, `shouldShowLandingPage()`
* **Screen Wiring:** `createScreen(S parent)`, `setScreenFactory(Function<Object, Object>)`, `setAutoRegisterScreen(boolean)`, `isAutoRegisterScreenEnabled()`

### `ConfigContainer`
* **Constants:** `MAIN_ID = "main"`, `DEFAULT_ICON`, `DEFAULT_ICON_TEXTURE`
* **Identity & Metadata:** `id()`, `manager()`, `translationKey()`, `withManifest()`, `withManifest(String)`, `manifestKey()`, `legacyManifestKey()`, `withIconTexture(Identifier)`, `withIcon(Identifier|ItemLike)` -> `IIconFallbackStep<ConfigContainer>`, `iconTexture()`, `iconItemId()`, `iconItem()`
* **Lifecycle & I/O:** `init(Path)`, `attachServerConfig(Path)`, `detachServerConfig()`, `loadScope(ConfigScope)`, `saveScope(ConfigScope)`, `resaveScopeIfInitialized(ConfigScope)`, `load()`, `save()`, `saveAll()`
* **Hierarchy & Lookup:** `define(String)` -> `ICategoryStep` (`asCategory()`), `registerGroup(Category, String)`, `registerSubGroup(Group, String)`, `registerProperty(Property<T>)`, `registerMirroredProperty(Group, MirrorableProperty<T>)`, `getOrCreateDynamicProperty(...)`, `remove(Category|Group|Property)`, `removeFromGroup(Group, Property)`, `getCategories()`, `getGroupsIn(Category)`, `getSubGroupsIn(Group)`, `getPropertiesIn(Group)`, `getAllProperties()` *(owned only)*, `findProperty(ConfigDescription)`, `isEmpty()`, `hasPropertiesInScope(ConfigScope)`

### `Category`
* **Constants:** `DEFAULT_ICON`, `DEFAULT_ICON_TEXTURE`
* **Methods:** `id()`, `container()`, `manager()`, `translationKey()`, `legacyTranslationKey()`, `withManifest()`, `withManifest(String)`, `manifestKey()`, `legacyManifestKey()`, `withIconTexture(Identifier)`, `withIcon(Identifier|ItemLike)` -> `IIconFallbackStep<Category>`, `iconTexture()`, `iconItemId()`, `iconItem()`, `define(String)` -> `IGroupStep` (`asGroup()`), `groups()`, `remove(Group)`, `isEmpty()`, `hasSubGroups()`

### `Group`
* **Structure:** `id()`, `category()`, `parentGroup()`, `depth()`, `groupPath()`, `container()`, `manager()`, `translationKey()`, `legacyTranslationKey()`, `subGroups()`, `properties()`, `ownedProperties()`, `mirroredProperties()`, `remove(Group|Property)`, `isEmpty()`, `hasSubGroups()`
* **Mirroring:** `mirrorProperty(MirrorableProperty<T>)`, `mirrorProperty(MirrorableProperty<T>, T overriddenDefault)`
* **Fluent Builder Entry:** `define(String)` -> `IConfigStep` (`asProperty()`, `asSubGroup()`)
* **Scope Steps:** `IScopeStep` (`clientSide()` -> `IClientTypeStep`, `globalSide()`/`levelSide()` -> `IServerTypeStep`, `withScope(ConfigScope)` -> `ITypeStep`)
* **Specialized Builders:** `IBooleanBuilder`, `INumericBuilder<N>`, `IColorBuilder`, `IStringBuilder`, `IEnumBuilder<E>`, `IListBuilder<E>`, `IRegistryBuilder<R>`, `IKeyBindBuilder`, `IPropertyBuilder<T>`, `IMirrorableStep<T>`

### `IIconFallbackStep<T>`
* `withFallbackTexture(Identifier texturePath)` -> `T`
* `withDefaultFallback()` -> `T`

### `ConfigEditSession`
* **Instance:** `stage(Property<T>, T)`, `unstage(Property<?>)`, `pruneMatchingCommitted()`, `clear()`, `isStaged(Property<?>)`, `getStagedValue(Property<T>)`, `hasPendingChanges()`, `getPendingChangeCount()`, `getStagedSnapshot()`, `runScoped(Runnable)`, `callScoped(Supplier<R>)`
* **Static:** `callWithoutSession(Supplier<R>)`, `readCommitted(Property<T>)`, `resolveActiveStagedValue(Property<T>)`

---

## `api.core.property`

### `Property<T>` *(extends `Supplier<T>`)*
* **Identity & Metadata:** `resourceName()`, `parentGroup()`, `container()`, `configPath()`, `getUniqueId()`, `scope()`, `codec()`, `comment()`, `labelStyle()`, `propertyType()`, `isDynamic()`, `translationKey()`, `legacyTranslationKey()`, `descriptionTranslationKey()`, `legacyDescriptionTranslationKey()`
* **Defaults & Mirroring:** `defaultValue()`, `baseDefaultValue()`, `defaultOverrideOwner()`, `hasDefaultOverride()`, `canonicalProperty()`, `isMirroredIn(Group)`
* **Validation:** `validateValue(T)`, `isValidValue(T)`
* **State & Lifecycle:** `get()`, `set(T)`, `acceptAuthoritativeUpdate(Tag)`, `onSync(T)`, `onDisconnect()`, `onServerDetach()`, `encodeValueToNbt()`, `decodeValueFromNbt(Tag)`, `load(UnmodifiableCommentedConfig)`, `save(CommentedConfig)`
* **Listeners:** `addListener(Property.Listener)`, `addListener(Consumer<T>)`, `addListener(BiConsumer<T, T>)`, `removeListener(Property.Listener)`

### `MirrorableProperty<T>` *(extends `Property<T>`)*
* `baseDefaultValue()`, `defaultOverrideOwner()`, `overrideDefault(String requestingModId, T newDefault)`

### Extension Classes
* `PropertyType<T, B extends Group.IOptionalStep<T, B>>` — `@FunctionalInterface` (`createBuilder(PropertyBuildContext, T)`, default `supportsScope(ConfigScope)`)
* `PropertyBuildContext` — Carries `(group, resourceName, scope)`, `specBuilder(defaultValue, codec)`, and `register(Property<T>)`
* `PropertySpec<T>` — Immutable specification encapsulating metadata, comments, `Style`, validators, listeners, dynamic flag, and `PropertyType`
* `AbstractProperty<T>` — Base implementation providing thread-safe runtime/disk state, `ConfigEditSession` integration, NightConfig <-> `JavaOps` bridging, NBT encoding, and protected hooks `coerce(T)`, `checkConstraints(T)`, `buildFormattedComment()`
* `AbstractPropertyBuilder<T, B>` — Reusable F-Bounded base builder implementing all `IOptionalStep` modifiers and `.allowMirroring()`

---

## `api.data`

* `ConfigScope` — `CLIENT`, `GLOBAL`, `LEVEL`
* `BoundConflictPolicy` — `PREFER_LOWER`, `PREFER_UPPER`, `PREFER_STATIC`
* `ConfigDescription(String modId, String configId, String category, String group, String property)` — `CODEC`, `groupSegments()`, 4-arg convenience constructor (`configId = "main"`)
* `Color` — `RGB_CODEC` (`#RRGGBB`), `ARGB_CODEC` (`#AARRGGBB`)
* `KeyBind` — `UNBOUND`, `CODEC`, `unbound()`, `of(...)`, `parse(String)`, immutable `with*` / `toggleModifier`, `serializeString()`, `fallbackDisplayString()`
* `KeyCodes` — Canonical `key.keyboard.*` / `key.mouse.*` constants, `ANY_*` virtual modifiers, `UNBOUND`, `normalize(String)`, classification helpers
* `KeyModifier` — `CTRL`, `SHIFT`, `ALT`, `SUPER` (`serializedName()`, `translationKey()`, `leftKeyCode()`, `rightKeyCode()`, `anyKeyCode()`, `parse(String)`, `fromKeyCode(String)`)
* `KeyCategory` — `KEYBOARD`, `MOUSE`, `MOUSE_PRIMARY`, `MODIFIER_KEYS`, `FUNCTION_KEYS`, `NUMPAD`, `NAVIGATION`, `WHITESPACE`, `LETTERS`, `DIGITS`, `PUNCTUATION`, `SYSTEM` (`displayName()`, `matches(String)`)

---

## `api.registry`, `api.factory` & `api.listener`

### `ConfigRegistry`
* `registerManager(ConfigManager)`, `getManager(String)`, `getOrCreateManager(String)`, `saveAllSynchronously()`, `getAllManagers()`, `getDependentModIDs()`

### `DynamicPropertyTypeRegistry`
* **Built-In `TypeDefinition<T>` Constants:** `FLOAT`, `INTEGER`, `DOUBLE`, `LONG`, `RGB_COLOR`, `ARGB_COLOR`, `BOOLEAN`, `STRING`, `BLOCK`, `ITEM`, `BLOCKS`, `ITEMS`
* **Methods:** `register(modId, typeId, codec, Function<DynamicPropertyContext<T>, Property<T>>)` *(recommended)*, `register(modId, typeId, codec, PropertyFactory<T>)`, `get(String id)`

### `DynamicPropertyContext<T>`
* Record `(resourceName, group, scope, defaultValue, @Nullable min, @Nullable max, codec)` with `specBuilder()`, `toSpec()`, `toSpec(@Nullable PropertyType<T, ?>)`

### `api.listener.*`
* Base classes: `AbstractPropertyListener<T>` *(implements `Property.Listener`, `Supplier<T>`)* and `BoundedPropertyListener<T>`
* 12 concrete public-constructor listeners: `BooleanPropertyListener`, `IntegerPropertyListener`, `LongPropertyListener`, `FloatPropertyListener`, `DoublePropertyListener`, `RGBColorPropertyListener`, `ARGBColorPropertyListener`, `StringPropertyListener`, `BlockPropertyListener`, `ItemPropertyListener`, `BlocksPropertyListener`, `ItemsPropertyListener`

---

## `api.client.*` *(Client-Only)*

* **`KeyBindHelper` (`api.client.input`):** `matches(KeyBind, KeyEvent)`, `matchesMouse(KeyBind, MouseButtonEvent)`, `isDown(KeyBind)`, `isKeyCodeDown(String)`, `getCurrentlyHeldModifiers()`, `keyCodeFromKeyEvent`, `keyCodeFromMouseEvent`, `modifiersFromBits`, `modifiersFromEvent`, `getDisplayName(KeyBind)`, `getKeyDisplayName(String)`
* **`ConfigTextResolver` (`api.client.gui`):** `resolveContainerLabel`, `resolveCategoryLabel`, `resolveGroupLabel`, `resolvePropertyLabel`, `resolvePropertyDescription`, `resolveEnumValue`, `formatIdentifier`
* **`RenderableIcon` & `SafeIconRenderer` (`api.client.gui`):** `ofItem`, `ofBlock`, `ofStack`, `ofItemTag`, `cycling`, `ofTexture`
* **`WidgetRegistry` (`api.client.gui.registry`):** `global()`, `forMod(String)`, `registerGlobal(Class|PropertyType, WidgetFactory)`, `register(Class|PropertyType, WidgetFactory)`, `hasFactory(...)`, `createEntry(...)`
* **`WidgetFactory<P>` (`api.client.gui.factory`):** `@FunctionalInterface` `create(P property, ConfigScreen screen, Minecraft mc, Runnable onValueChanged)` -> `ConfigEntry`
* **`ConfigScreen` & `ConfigScreenFactory` (`api.client.gui.screen`):** `createDefault(Screen, ConfigManager)`, `createWithRegistry(Screen, ConfigManager, WidgetRegistry)`; screen lifecycle, `getEditSession()`, `stageValue`, `unstageValue`, `commitEditSession`, `discardEditSession`, `setDeferredTooltip`, `registerWidget`, `openPopup`, `closePopup`, `hasActivePopup`
* **Entries (`api.client.gui.entry`):** `ConfigEntry`, `AbstractConfigEntry`, `AbstractOptionEntry<T, W>`, `AbstractTextOptionEntry<T>`, `AbstractButtonOptionEntry<T>`, `AbstractListButtonEntry<E>`
* **Popups (`api.client.gui.popup`):** `ConfigPopup`, `AbstractConfigPopup<T>`

### `api.client.mods` *(Added in 2.1.0)*

* **`ModCatalog`:** `ModCatalog.get()` *(static cached entry point)*, `mode()` -> `CatalogMode`, `source()` -> `DiscoverySource`, `hasHierarchy()`, `hasLibraries()`, `allMods()`, `topLevelMods()`, `getMod(String modId)`, `getChildren(String parentModId)`
* **`DiscoveredMod`:** `modId()`, `displayName()`, `version()`, `summary()`, `description()`, `authors()`, `contributors()`, `links()` -> `List<ModLink>`, `badges()` -> `Set<ModBadge>`, `parentId()`, `childIds()`, `source()`, `isConfigOverhauled()`, `isLibrary()`, `isBuiltin()`, `isSyntheticParent()`, `hasConfigScreen()`, `createConfigScreen(@Nullable Screen parent)`
* **`ModLink`:** Record `(LinkKind kind, Component label, String url)` with `LinkKind` (`HOMEPAGE`, `ISSUES`, `SOURCES`, `WIKI`, `DISCORD`, `DONATE`, `CUSTOM`) and `ModLink.isSafeUrl(String)`
* **`ModBadge`:** `CONFIG_OVERHAULED`, `LIBRARY`, `BUILTIN`, `CLIENT_ONLY`, `DEPRECATED`, `SYNTHETIC_PARENT`
* **`CatalogMode`:** `ALL_MODS`, `CONFIG_OVERHAULED_ONLY`
* **`DiscoverySource`:** `FABRIC_MOD_MENU`, `FABRIC_CO_ONLY`, `FORGE`, `NEOFORGE`
* **`ModsScreenFactory`:** `ModsScreenFactory.create(@Nullable Screen parent)` -> `Screen`