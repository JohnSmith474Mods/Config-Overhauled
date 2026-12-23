package johnsmith.configoverhauled.impl.client.gui;

import johnsmith.configoverhauled.Config;
import johnsmith.configoverhauled.Constants;
import johnsmith.configoverhauled.api.client.input.KeyBindHelper;
import johnsmith.configoverhauled.impl.client.mods.LandmarkElevationMode;
import johnsmith.configoverhauled.impl.client.mods.TabBoundaryMode;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ComponentPath;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.AbstractContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.narration.NarrationTrigger;
import net.minecraft.client.gui.narration.ScreenNarrationCollector;
import net.minecraft.client.gui.navigation.FocusNavigationEvent;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import com.mojang.blaze3d.platform.InputConstants;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Unified "Continents &amp; Countries" multi-layer accessibility navigation controller shared by
 * {@code ConfigOverhauledModsScreen} and {@code DefaultConfigLandingScreen}.
 * <ul>
 *     <li>{@code F6} / {@code Shift + F6}: Navigate between top-level continents (and elevate from a
 *         country when {@link LandmarkElevationMode#ELEVATE_ON_LANDMARK_KEY} is active).</li>
 *     <li>{@code Tab} / {@code Shift + Tab}: Navigate strictly between the countries of the current
 *         continent (wrapping or advancing per {@link TabBoundaryMode}).</li>
 *     <li>Structured narrator readout when a continent is focused:
 *         {@code Title -> Subtitle -> Content -> Footer}, skipping absent sections.</li>
 *     <li>{@code KEY_NARRATOR_SPEAK}: Stops narrator if recently speaking, or repeats current focus.</li>
 * </ul>
 */
public final class LandmarkFocusController {
    private final List<Continent> continents = new ArrayList<>();
    private long lastNarratorSpeakMs = 0L;

    /**
     * Fluent specification object bundling a continent's bounds, narration sections, focusable
     * countries, and optional continent-level key handler.
     */
    public static final class ContinentSpec {
        private final Supplier<ScreenRectangle> boundsSupplier;
        private Supplier<@Nullable Component> titleSupplier = () -> null;
        private Supplier<@Nullable Component> subtitleSupplier = () -> null;
        private Supplier<@Nullable Component> contentSupplier = () -> null;
        private Supplier<@Nullable Component> footerSupplier = () -> null;
        private Supplier<List<GuiEventListener>> countriesSupplier = List::of;
        private @Nullable Predicate<KeyEvent> keyHandler = null;

        private ContinentSpec(Supplier<ScreenRectangle> boundsSupplier) {
            this.boundsSupplier = boundsSupplier;
        }

        public static ContinentSpec of(Supplier<ScreenRectangle> boundsSupplier) {
            return new ContinentSpec(boundsSupplier);
        }

        public ContinentSpec title(Supplier<@Nullable Component> titleSupplier) {
            this.titleSupplier = titleSupplier;
            return this;
        }

        public ContinentSpec subtitle(Supplier<@Nullable Component> subtitleSupplier) {
            this.subtitleSupplier = subtitleSupplier;
            return this;
        }

        public ContinentSpec content(Supplier<@Nullable Component> contentSupplier) {
            this.contentSupplier = contentSupplier;
            return this;
        }

        public ContinentSpec footer(Supplier<@Nullable Component> footerSupplier) {
            this.footerSupplier = footerSupplier;
            return this;
        }

        public ContinentSpec countries(Supplier<List<GuiEventListener>> countriesSupplier) {
            this.countriesSupplier = countriesSupplier;
            return this;
        }

        public ContinentSpec onKeyPressed(Predicate<KeyEvent> keyHandler) {
            this.keyHandler = keyHandler;
            return this;
        }
    }

    public Continent addContinent(ContinentSpec spec) {
        Continent continent = new Continent(
                spec.boundsSupplier,
                spec.titleSupplier,
                spec.subtitleSupplier,
                spec.contentSupplier,
                spec.footerSupplier,
                spec.countriesSupplier,
                spec.keyHandler
        );
        this.continents.add(continent);
        return continent;
    }

    public List<Continent> continents() {
        return this.continents;
    }

    public boolean handleKeyPressed(Screen screen, KeyEvent event, @Nullable EditBox searchBox) {
        GuiEventListener focused = screen.getFocused();

        // 1. Narrator Repeat / Stop (ignore when typing inside an EditBox)
        if (!(focused instanceof EditBox) && KeyBindHelper.matches(Config.KEY_NARRATOR_SPEAK.get(), event)) {
            long now = System.currentTimeMillis();
            if (now - this.lastNarratorSpeakMs <= Constants.Gui.NARRATOR_STOP_WINDOW_MS) {
                Minecraft.getInstance().getNarrator().clear();
                this.lastNarratorSpeakMs = 0L;
            } else {
                Minecraft.getInstance().getNarrator().clear();
                this.speakCurrentFocusDirectly(screen, focused);
                this.lastNarratorSpeakMs = now;
            }
            return true;
        }

        // 2. Focus Outliner Search (Ctrl+F)
        if (searchBox != null && KeyBindHelper.matches(Config.KEY_FOCUS_SEARCH.get(), event)) {
            focusWidget(screen, searchBox);
            searchBox.moveCursorToEnd(false);
            return true;
        }

        // 3. Previous / Next Continent (F6 / Shift+F6)
        boolean prevContinent = KeyBindHelper.matches(Config.KEY_PREVIOUS_PANE.get(), event);
        boolean nextContinent = !prevContinent && KeyBindHelper.matches(Config.KEY_NEXT_PANE.get(), event);
        if (prevContinent || nextContinent) {
            return this.handleContinentStep(screen, prevContinent);
        }

        // 4. Escape elevation (when ELEVATE_ON_ESCAPE is configured)
        if (event.key() == InputConstants.KEY_ESCAPE
                && Config.LANDMARK_ELEVATION_MODE.get() == LandmarkElevationMode.ELEVATE_ON_ESCAPE) {
            int ownerIdx = this.findOwningContinentIndex(focused);
            if (ownerIdx >= 0 && focused != this.continents.get(ownerIdx)) {
                focusWidget(screen, this.continents.get(ownerIdx));
                return true;
            }
        }

        // 5. Tab / Shift+Tab within current continent's countries
        if (event.key() == InputConstants.KEY_TAB) {
            boolean backward = (event.modifiers() & InputConstants.MOD_SHIFT) != 0;
            return this.handleTabWithinContinent(screen, backward);
        }

        return false;
    }

    private boolean handleContinentStep(Screen screen, boolean backward) {
        if (this.continents.isEmpty()) {
            return false;
        }
        GuiEventListener focused = screen.getFocused();
        int ownerIdx = this.findOwningContinentIndex(focused);

        if (ownerIdx < 0) {
            focusWidget(screen, this.continents.get(backward ? this.continents.size() - 1 : 0));
            return true;
        }

        Continent owner = this.continents.get(ownerIdx);
        // If focused on a country and ELEVATE_ON_LANDMARK_KEY is active, elevate to current continent first
        if (focused != owner && Config.LANDMARK_ELEVATION_MODE.get() == LandmarkElevationMode.ELEVATE_ON_LANDMARK_KEY) {
            focusWidget(screen, owner);
            return true;
        }

        int nextIdx = backward
                ? (ownerIdx - 1 + this.continents.size()) % this.continents.size()
                : (ownerIdx + 1) % this.continents.size();
        focusWidget(screen, this.continents.get(nextIdx));
        return true;
    }

    private boolean handleTabWithinContinent(Screen screen, boolean backward) {
        if (this.continents.isEmpty()) {
            return false;
        }
        GuiEventListener focused = screen.getFocused();
        int ownerIdx = this.findOwningContinentIndex(focused);
        if (ownerIdx < 0) {
            ownerIdx = 0;
        }

        Continent owner = this.continents.get(ownerIdx);
        List<GuiEventListener> countries = owner.activeCountries();

        if (focused == owner) {
            if (!countries.isEmpty()) {
                focusWidget(screen, backward ? countries.getLast() : countries.getFirst());
                return true;
            }
            if (Config.TAB_BOUNDARY_MODE.get() == TabBoundaryMode.ADVANCE) {
                int nextIdx = backward
                        ? (ownerIdx - 1 + this.continents.size()) % this.continents.size()
                        : (ownerIdx + 1) % this.continents.size();
                focusWidget(screen, this.continents.get(nextIdx));
            }
            return true;
        }

        int countryIdx = countries.indexOf(focused);
        if (countryIdx < 0) {
            if (!countries.isEmpty()) {
                focusWidget(screen, backward ? countries.getLast() : countries.getFirst());
            } else {
                focusWidget(screen, owner);
            }
            return true;
        }

        int targetCountryIdx = backward ? countryIdx - 1 : countryIdx + 1;
        if (targetCountryIdx >= 0 && targetCountryIdx < countries.size()) {
            focusWidget(screen, countries.get(targetCountryIdx));
            return true;
        }

        // At pane boundary
        if (Config.TAB_BOUNDARY_MODE.get() == TabBoundaryMode.WRAP) {
            int wrapped = backward ? countries.size() - 1 : 0;
            focusWidget(screen, countries.get(wrapped));
            return true;
        } else {
            // ADVANCE focuses the next/previous pane itself (not directly into its country)
            int nextContinentIdx = backward
                    ? (ownerIdx - 1 + this.continents.size()) % this.continents.size()
                    : (ownerIdx + 1) % this.continents.size();
            focusWidget(screen, this.continents.get(nextContinentIdx));
            return true;
        }
    }

    private void speakCurrentFocusDirectly(Screen screen, @Nullable GuiEventListener focused) {
        if (focused instanceof NarratableEntry entry) {
            ScreenNarrationCollector collector = new ScreenNarrationCollector();
            collector.update(entry::updateNarration, NarrationTrigger.KEYBOARD);
            String text = collector.collectNarrationText(true);
            if (text != null && !text.isBlank()) {
                Minecraft.getInstance().getNarrator().saySystemNow(Component.literal(text));
                return;
            }
        }
        screen.triggerImmediateNarration(true);
    }

    private int findOwningContinentIndex(@Nullable GuiEventListener target) {
        if (target == null) {
            return -1;
        }
        for (int i = 0; i < this.continents.size(); i++) {
            Continent c = this.continents.get(i);
            if (c == target || c.activeCountries().contains(target)) {
                return i;
            }
        }
        return -1;
    }

    private static void focusWidget(Screen screen, GuiEventListener target) {
        GuiEventListener prev = screen.getFocused();
        if (prev instanceof EditBox prevBox && prev != target) {
            prevBox.setFocused(false);
        }
        screen.setFocused(target);
        if (target instanceof EditBox box) {
            box.setFocused(true);
        }
        screen.triggerImmediateNarration(true);
    }

    /**
     * Focusable, narratable top-level continent landmark.
     */
    public static final class Continent extends AbstractContainerEventHandler implements NarratableEntry {
        private final Supplier<ScreenRectangle> boundsSupplier;
        private final Supplier<@Nullable Component> titleSupplier;
        private final Supplier<@Nullable Component> subtitleSupplier;
        private final Supplier<@Nullable Component> contentSupplier;
        private final Supplier<@Nullable Component> footerSupplier;
        private final Supplier<List<GuiEventListener>> countriesSupplier;
        private final @Nullable Predicate<KeyEvent> keyHandler;
        private boolean focused = false;

        Continent(
                Supplier<ScreenRectangle> boundsSupplier,
                Supplier<@Nullable Component> titleSupplier,
                Supplier<@Nullable Component> subtitleSupplier,
                Supplier<@Nullable Component> contentSupplier,
                Supplier<@Nullable Component> footerSupplier,
                Supplier<List<GuiEventListener>> countriesSupplier,
                @Nullable Predicate<KeyEvent> keyHandler
        ) {
            this.boundsSupplier = boundsSupplier;
            this.titleSupplier = titleSupplier;
            this.subtitleSupplier = subtitleSupplier;
            this.contentSupplier = contentSupplier;
            this.footerSupplier = footerSupplier;
            this.countriesSupplier = countriesSupplier;
            this.keyHandler = keyHandler;
        }

        public List<GuiEventListener> activeCountries() {
            List<GuiEventListener> raw = this.countriesSupplier.get();
            if (raw == null || raw.isEmpty()) {
                return List.of();
            }
            List<GuiEventListener> filtered = new ArrayList<>(raw.size());
            for (GuiEventListener listener : raw) {
                if (listener == null) {
                    continue;
                }
                if (listener instanceof AbstractWidget widget && (!widget.isVisible() || !widget.active)) {
                    continue;
                }
                filtered.add(listener);
            }
            return filtered;
        }

        @Override
        public @NotNull List<? extends GuiEventListener> children() {
            return List.of();
        }

        @Override
        public boolean isFocused() {
            return this.focused;
        }

        @Override
        public void setFocused(boolean focused) {
            this.focused = focused;
        }

        @Override
        public @Nullable ComponentPath nextFocusPath(FocusNavigationEvent event) {
            return !this.focused ? ComponentPath.leaf(this) : null;
        }

        @Override
        public @NotNull ScreenRectangle getRectangle() {
            return this.boundsSupplier.get();
        }

        @Override
        public boolean keyPressed(KeyEvent event) {
            return this.keyHandler != null && this.keyHandler.test(event);
        }

        @Override
        public @NotNull NarrationPriority narrationPriority(NarrationTrigger trigger) {
            return this.focused ? NarrationPriority.FOCUSED : NarrationPriority.NONE;
        }

        @Override
        public void updateNarration(NarrationElementOutput output) {
            List<String> parts = new ArrayList<>(4);
            appendSection(parts, "config_overhauled.mods.narration.section.title", this.titleSupplier.get());
            appendSection(parts, "config_overhauled.mods.narration.section.subtitle", this.subtitleSupplier.get());
            appendSection(parts, "config_overhauled.mods.narration.section.content", this.contentSupplier.get());
            appendSection(parts, "config_overhauled.mods.narration.section.footer", this.footerSupplier.get());

            if (!parts.isEmpty()) {
                output.add(NarratedElementType.TITLE, Component.literal(String.join(". ", parts)));
            }
        }

        private static void appendSection(List<String> parts, String sectionKey, @Nullable Component value) {
            if (value == null) {
                return;
            }
            String text = value.getString().trim();
            if (!text.isEmpty()) {
                parts.add(Component.translatable(sectionKey, text).getString());
            }
        }
    }
}
