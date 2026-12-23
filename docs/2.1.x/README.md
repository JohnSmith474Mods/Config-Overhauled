---
description: "Official developer documentation for Config Overhauled 2.1.0 — a unified MultiLoader configuration framework and accessible Mods screen for Minecraft 26.1+ on Fabric, Forge, and NeoForge."
---

# Welcome to Config Understood

<figure><img src="https://i.imgur.com/Ehc8xzQ.png" alt="Config Understood Banner"><figcaption></figcaption></figure>

**Config Overhauled** is a cross-platform configuration library for **Minecraft 26.1+** (**Java 25**) targeting **Fabric**, **Forge**, and **NeoForge** from a single shared `:common` codebase. It pairs a strongly typed, fluent configuration API with transactional GUI editing, interactive mod landing pages, cross-mod property mirroring, client-side key bindings, atomic server synchronization, and pure-API custom extensibility.

{% hint style="info" %}
**Looking for the 1.x documentation?** Version 2.0.0 introduces a reorganized `api.*` package layout, multi-config containers, recursive sub-groups, transactional editing, and zero-boilerplate screen registration. See the [Migration Guide (1.x to 2.0)](Migration-from-1.x.md) for a step-by-step upgrade checklist.
{% endhint %}

---

## What's New in 2.1.0 (ModMenu++)

* **Unified Accessible Mods Screen (`ConfigOverhauledModsScreen`):** Automatically layers a 100% narrated, keyboard-first Mods screen (styled identically to Config Overhauled's landing page) over **Mod Menu** (soft opt-in on Fabric), **Forge**, and **NeoForge** without Mixins—complete with a persistent bottom-right switcher button (optionally hideable) and a standalone CO-only Mods button on Fabric when Mod Menu is not installed.
* **Read-Only Mod Discovery API (`api.client.mods`):** Query discovered mods cross-loader via `ModCatalog.get()` (`DiscoveredMod`, `ModLink`, `ModBadge`, `CatalogMode`, `DiscoverySource`) or open Config Overhauled's Mods screen via `ModsScreenFactory.create(Screen)`.
* **Pane-Based Accessibility Navigation:** Unified `F6` / `Shift+F6` pane cycling, `Tab` / `Shift+Tab` element cycling, `Ctrl+F` search focus, `Shift+Space` narrator repeat/stop, and `Space` (collapse/expand) vs. `Enter` (open) separation across both the Mods screen and `DefaultConfigLandingScreen`, all configurable under **Client Settings -> Navigation**.
* **Drag-and-Drop Mod JAR Validation:** Drop `.jar` files onto the Mods screen to run eager cross-loader, Minecraft/loader/Java version-range, dependency, conflict, and duplicate checks in a scrollable modal overlay, backed by a chronological session log and an optional **Quit Game** reminder.
* **Custom Rich-Text & Seasonal Mod Descriptions:** Author localized, multi-line rich-text descriptions (`<b>`, `<i>`, `<u>`, `<s>`, `<obf>`, `<sga>`, `<rainbow>`, `<color:#RRGGBB>`) and holiday overrides (`.april_fools`, `.halloween`, `.christmas`) via `config_overhauled.mod_description.<modId>` in `lang/*.json` without affecting native mod screens. See [Custom Mod Descriptions](Custom-Mod-Descriptions.md).

---

## What's New in 2.0.0

* **Multi-Config Containers & Recursive Sub-Groups:** Split complex mods into multiple independent TOML documents (`main` plus named sub-configs) and nest sub-groups to arbitrary depth without boilerplate.
* **Zero-Boilerplate Initialization & Screen Registration:** Call `MANAGER.init()` with no arguments—Config Overhauled automatically resolves the platform config directory and registers your mod's config screen with ModMenu (Fabric), Forge, and NeoForge out of the box.
* **F-Bounded Fluent Property Builders:** Chain type-safe constraints directly after selecting a type—including `.range(...)`, dynamic dependent bounds (`Supplier<N>`), `.maxLength(...)`, `.pattern(...)`, `.minSize(...)`/`.unique()`, built-in `.asEnum(E)`, and composable `.withValidator(...)` predicates.
* **Client-Side Key Bindings:** First-class `asKeyBind(...)` properties with keyboard keys, mouse buttons, Left/Right/Any modifiers, modifier chords, opt-out category exclusions, live capture modal, and runtime `KeyBindHelper` utilities.
* **Compile-Time Cross-Mod Property Mirroring:** Library mods can opt individual properties into `.allowMirroring()` so dependent mods can mirror them into their own UIs and override default values without duplicating TOML storage or network sync.
* **Landing Pages & Interactive Manifests:** Automatically present a mod landing screen with an introduction, square mod icon, clickable deep-linked documentation (`<config:>`, `<category:>`, `<group:>`, `<property:>`), auto-generated hierarchy trees, and an in-game dev manifest editor.
* **Transactional Editing & Atomic Batch Sync:** Edits are staged in a `ConfigEditSession` (with live dynamic-bound previews), committed atomically via `ConfigBatchUpdateRequestPacket`, and ordered so anchor properties apply before dependent properties.
* **Pure-API Extensibility:** Build custom static `PropertyType` builders, custom dynamic `DynamicPropertyContext<T>` types, and custom `AbstractOptionEntry` / `AbstractConfigPopup` UI widgets without ever touching internal `impl` classes.

---

## Try the In-Game Interactive Curriculum

Config Overhauled 2.0.0 ships with a built-in **Interactive Curriculum** sub-config (`curriculum`) directly inside Config Overhauled's own in-game configuration menu. Open **Mods -> Config Overhauled -> Config** in a development client to explore live, hands-on examples of:

1. Multi-config landing pages, icons, and interactive manifest tags.
2. Fluent property types, dynamic dependent bounds, validation, and label styling.
3. Client-side key bindings, exclusions, and conflict warnings.
4. Cross-mod/cross-container property mirroring and default overrides.
5. Pure-API custom `PropertyType` (`IntRangeProperty`) and custom modal widgets (`IntRangeEntry` + `IntRangePopup`).

---

## Documentation Guide

### Getting Started
* [Getting Started & Setup](Getting-Started.md) — Gradle dependencies for Common, Fabric, Forge, and NeoForge; zero-boilerplate bootstrap; automatic and manual screen registration.
* [Architecture & Hierarchy](Architecture-and-Hierarchy.md) — The 5-tier configuration tree, operational scopes (`CLIENT`, `GLOBAL`, `LEVEL`), TOML file layout, and automatic 1.x file migration.

### Defining Configurations
* [Properties & Fluent Builders](Properties-and-Fluent-Builders.md) — Complete fluent builder syntax, data types, validation, dynamic dependent bounds, `Supplier<T>` interop, and reactive `onChanged` listeners.
* [Client-Side Key Bindings](Key-Bindings.md) — `KeyBind`, `KeyCodes`, `KeyModifier`, `KeyCategory`, opt-out exclusions, and client-side `KeyBindHelper` runtime matching.
* [Cross-Mod Property Mirroring](Property-Mirroring.md) — Opting in with `.allowMirroring()`, mirroring properties across mods or containers, and overriding effective defaults safely.

### UI, Manifests & Tooling
* [Landing Page & Interactive Manifests](Landing-Page-and-Manifests.md) — Landing screen activation, introductions, MC 26.1+ safe icon fallbacks, manifest markup tags, and the in-game dev Manifest Editor.
* [Config Screen, Search & Localization](Config-Screen-and-Localization.md) — Transactional editing & Shift-scoped footer actions, smart search filter tags, Option A/B translation key resolution, and `/config_overhauled` CLI tools.
* [Custom Mod Descriptions](Custom-Mod-Descriptions.md) — Localized rich-text formatting tags, hanging-indent wrapping, Narrator tag stripping, and seasonal holiday descriptions for ModMenu++.

### Networking & Extensibility
* [Synchronization & Network Protocol](Synchronization-and-Network-Protocol.md) — Authority rules, `ConfigEditSession` batch commits, `ConfigSyncPacket` & `ConfigBatchUpdateRequestPacket`, and loader transport wiring.
* [Custom Properties & Widgets](Custom-Properties-and-Widgets.md) — Creating pure-API `PropertyType` builders, `AbstractOptionEntry` widgets, `AbstractConfigPopup` modals, and 3-tier `WidgetRegistry` overrides.
* [Dynamic Properties & Datapacks](Dynamic-Properties-and-Datapacks.md) — Runtime dynamic property allocation, 5-field `ConfigDescription` codecs, `DynamicPropertyTypeRegistry`, and concrete property listeners.

### Migration & Reference
* [Migration Guide (1.x to 2.0)](Migration-from-1.x.md) — Breaking changes, deprecated shorthands, automatic migrations, and upgrade checklist from Config Overhauled 1.x.
* [API Reference](API-Reference.md) — Complete package map and quick-reference signatures for the `johnsmith.configoverhauled.api.*` public API.
