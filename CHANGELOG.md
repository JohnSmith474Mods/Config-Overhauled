# Config Overhauled 2.1: ModMenu++

### Added

* **Unified Cross-Loader Accessible Mods Screen (`ConfigOverhauledModsScreen`)**:
  * Added a 100% narrated, keyboard-accessible Mods screen styled pixel-for-pixel after Config Overhauled's landing page (`190 / 8 / 322` outliner/gap/content split, vanilla scroll panels with top/bottom dividers, integrated bold+underlined `Mods` header, bottom-aligned search/collapse bar, and `150px` centered footer buttons for **Open Mods Folder** and **Done**).
  * Unified square-only mod icon rendering via `ModIconCache` with per-frame budgeted decoding and silent fallback to `minecraft:textures/item/name_tag.png` for missing or non-square third-party logos.
  * Added square icon buttons for **Filter** (`All` → `Configurable` → `Config Overhauled`), **Libraries** (`Libraries Shown` / `Libraries Hidden`), and a consolidated content-panel footer strip (`Homepage`, `Issues`, `Sources`, `Wiki` left-aligned; `Configure` right-aligned) showing all 4 link slots in dev environments and only active links in production.
  * Added marquee scrolling for overflowing mod titles, subtitles, `Authors:` lists, and `Contributors:` lists, collapsible parent mod rows with `[+] N mods` gold subtitles, preserved hanging indentation on wrapped description lines, optional localized rich-text mod descriptions via `config_overhauled.mod_description.<modId>` (`<b>`, `<i>`, `<u>`, `<s>`, `<obf>`, `<sga>`, `<rainbow>`, `<color:#RRGGBB>`) with seasonal April Fools / Halloween / Christmas variants (`enable_festive_descriptions`), Christmas ModMenu++ iconography, toggleable festive snowfall (`enable_festive_snow`) across all Config Overhauled screens, and hover transfer-arrow icon highlights.

* **Cross-Loader Mod Discovery & Read-Only Public API (`api.client.mods`)**:
  * Introduced the strictly additive, read-only public API surface (`ModCatalog.get()`, `DiscoveredMod`, `ModLink`, `ModBadge`, `CatalogMode`, `DiscoverySource`, `ModsScreenFactory.create(Screen)`) backed by a client-only `IModDiscoveryAdapter` SPI so `IPlatformHelper` stays dedicated-server-safe.
  * **Fabric (Soft Opt-In Mod Menu):** Delegates to an isolated `ModMenuBridge` when Mod Menu is installed (`ALL_MODS`, preserving 60-module `fabric-api` folding, dummy parents, library badges, and `ModMenuApi` overrides). When Mod Menu is absent, injects a Mixin-free wizard-hat button on `TitleScreen` and `PauseScreen` opening CO's Mods screen in `CONFIG_OVERHAULED_ONLY` mode.
  * **Forge & NeoForge:** Native `ModList` / `IModInfo` adapters wiring `ConfigScreenHandler.ConfigScreenFactory` (Forge) and `IConfigScreenFactory` (NeoForge).

* **Mixin-Free Screen Interception & Persistent Switcher**:
  * Intercepts native/Mod Menu Mods screen openings purely via loader screen events (`ScreenEvents.BEFORE_INIT` / `AFTER_INIT` on Fabric; `ScreenEvent.Opening` / `ScreenEvent.Init.Post` on Forge & NeoForge) with single-parent session tracking so pressing **Done** always returns directly to `TitleScreen` / `PauseScreen`.
  * Added a stable bottom-right square switcher button (same coordinates across CO, Mod Menu, Forge, and NeoForge) paired with `use_accessible_mods_screen` and `hide_mods_screen_cycle_button` client settings.

* **Multi-Layer "Panes & Elements" Accessibility Navigation (`LandmarkFocusController`)**:
  * Unified keyboard navigation across both `ConfigOverhauledModsScreen` and `DefaultConfigLandingScreen` into ordered top-level panes (`Header → Outliner → Contents → Search Bar → Page Footer → Screen Switcher`).
  * Added structured narrator readouts (`Title → Subtitle → Content → Footer`, skipping absent sections) when focusing panes, keyboard scrolling for the Contents pane, `Space` (stationary collapse/expand) vs. `Enter` (open screen) separation on outliner items, and clicking non-interactable surfaces to clear focus.
  * Added configurable client settings under **Navigation**: `tab_boundary_mode` (`ADVANCE` default / `WRAP`), `landmark_elevation_mode` (`ELEVATE_ON_LANDMARK_KEY` default / `ELEVATE_ON_ESCAPE`), `key_focus_search` (`Ctrl+F`), `key_next_pane` (`F6`), `key_previous_pane` (`Shift+F6`), and `key_narrator_speak` (`Shift+Space`, stops or directly repeats the currently focused element).

* **Drag-and-Drop Mod JAR Validation Pipeline, Session Log & Quit Reminder**:
  * Added `onFilesDrop` support with a 3-stage architecture: per-loader `IModJarInspector` strategies (Gson + Fabric `VersionPredicate`; NightConfig TOML + Maven `VersionRange`), an 11-rule `:common` `ModDropPipeline` (archive integrity, eager multi-loader compatibility, server-only side, Minecraft/loader/Java version ranges, duplicate/update/downgrade detection with Windows file-lock handling, required deps across installed + sibling dropped JARs, incompatibilities/conflicts, recommended deps, and CO-only Mod Menu notice), and a true modal overlay (`ModDropModalOverlay`).
  * Added chronological `SessionDropLog` accessible from the header `warnings.png` button and a Mixin-free `TitleScreen` **Quit Game** reminder (`QuitReminderScreen`) governed by `drop_reminder_level` (`ALL`, `WARNING` default, `ERROR`, `OFF`).

### Changed

* **Client Settings Organization**:
  * Split Config Overhauled's **Accessibility & Dev Tools** client config group into **Navigation** (`navigation`) and **Debug** (`debug`), updating all landing-page and curriculum manifest deep links accordingly.

### Fixed

* **Config Screen Search Bar & Footer Duplication**:
  * Reset `HeaderAndFooterLayout` on every `DefaultConfigScreen#init()` so returning from sub-screens (such as `RegistrySelectionScreen` / `RegistryListSelectionScreen`) or resizing the window no longer stacks stale footer widgets behind the new ones, fixing the visually frozen search bar.
