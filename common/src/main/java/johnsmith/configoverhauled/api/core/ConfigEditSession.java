package johnsmith.configoverhauled.api.core;

import johnsmith.configoverhauled.api.core.property.Property;
import johnsmith.configoverhauled.api.core.property.AbstractProperty;

import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

/**
 * Transactional client editing session holding staged draft property edits until explicitly
 * committed or discarded.
 * <p>
 * Supports scoped thread-local read overlays via {@link #runScoped(Runnable)} and
 * {@link #callScoped(Supplier)} so GUI widgets, tooltips, search queries, and dynamic dependent-bound
 * suppliers (e.g., {@code () -> BASE_THRESHOLD.get() + 5}) transparently preview uncommitted draft
 * values while gameplay and server threads continue observing committed values until save.
 */
public final class ConfigEditSession {
    private static final ThreadLocal<ConfigEditSession> ACTIVE_SESSION = new ThreadLocal<>();
    private static final AtomicInteger ACTIVE_SESSION_DEPTH = new AtomicInteger(0);

    private final Map<Property<?>, Object> stagedValues = new LinkedHashMap<>();

    /**
     * Stages a candidate draft value for {@code property}.
     * If {@code newValue} equals the property's committed value, any existing draft for that
     * property is removed so the session accurately reflects zero net change.
     *
     * @param property The property being edited.
     * @param newValue The new draft value.
     * @param <T>      The property value type.
     * @return {@code true} if the staged state changed.
     */
    public <T> boolean stage(Property<T> property, T newValue) {
        Objects.requireNonNull(property, "Property cannot be null");
        Objects.requireNonNull(newValue, "Staged value cannot be null");

        Property<T> canonical = property.canonicalProperty();
        T committed = readCommitted(canonical);
        if (Objects.equals(committed, newValue)) {
            return this.stagedValues.remove(canonical) != null;
        }
        Object previous = this.stagedValues.put(canonical, newValue);
        return !Objects.equals(previous, newValue);
    }

    /**
     * Removes any staged draft value for a single property.
     *
     * @param property The property to unstage.
     * @return {@code true} if a draft was removed.
     */
    public boolean unstage(Property<?> property) {
        return property != null && this.stagedValues.remove(property.canonicalProperty()) != null;
    }

    /**
     * Removes any staged drafts whose values now match the property's committed value
     * (e.g., after an authoritative server sync arrives).
     *
     * @return {@code true} if any staged entries were pruned.
     */
    public boolean pruneMatchingCommitted() {
        if (this.stagedValues.isEmpty()) {
            return false;
        }
        return callWithoutSession(() -> {
            boolean removed = false;
            var it = this.stagedValues.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<Property<?>, Object> entry = it.next();
                if (Objects.equals(entry.getKey().get(), entry.getValue())) {
                    it.remove();
                    removed = true;
                }
            }
            return removed;
        });
    }

    /**
     * Discards all staged draft values.
     */
    public void clear() {
        this.stagedValues.clear();
    }

    /**
     * Checks whether {@code property} currently has an uncommitted staged draft value.
     */
    public boolean isStaged(Property<?> property) {
        return property != null && this.stagedValues.containsKey(property.canonicalProperty());
    }

    /**
     * Retrieves the staged draft value for {@code property}, or {@code null} if unstaged.
     */
    @SuppressWarnings("unchecked")
    public <T> @Nullable T getStagedValue(Property<T> property) {
        return property == null ? null : (T) this.stagedValues.get(property.canonicalProperty());
    }

    /**
     * Returns whether any uncommitted draft values exist in this session.
     */
    public boolean hasPendingChanges() {
        return !this.stagedValues.isEmpty();
    }

    /**
     * Returns the number of properties with uncommitted draft values.
     */
    public int getPendingChangeCount() {
        return this.stagedValues.size();
    }

    /**
     * Returns an unmodifiable snapshot view of all staged {@code Property -> draftValue} entries
     * in insertion order.
     */
    public Map<Property<?>, Object> getStagedSnapshot() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(this.stagedValues));
    }

    /**
     * Executes {@code action} with this session bound as the active thread-local read overlay.
     * Nested invocations restore the previous session cleanly on exit.
     */
    public void runScoped(Runnable action) {
        ConfigEditSession previous = ACTIVE_SESSION.get();
        ACTIVE_SESSION.set(this);
        ACTIVE_SESSION_DEPTH.incrementAndGet();
        try {
            action.run();
        } finally {
            ACTIVE_SESSION_DEPTH.decrementAndGet();
            if (previous == null) {
                ACTIVE_SESSION.remove();
            } else {
                ACTIVE_SESSION.set(previous);
            }
        }
    }

    /**
     * Executes {@code supplier} with this session bound as the active thread-local read overlay.
     * Nested invocations restore the previous session cleanly on exit.
     */
    public <R> R callScoped(Supplier<R> supplier) {
        ConfigEditSession previous = ACTIVE_SESSION.get();
        ACTIVE_SESSION.set(this);
        ACTIVE_SESSION_DEPTH.incrementAndGet();
        try {
            return supplier.get();
        } finally {
            ACTIVE_SESSION_DEPTH.decrementAndGet();
            if (previous == null) {
                ACTIVE_SESSION.remove();
            } else {
                ACTIVE_SESSION.set(previous);
            }
        }
    }

    /**
     * Executes {@code supplier} with any active thread-local read overlay temporarily suspended,
     * reading true committed runtime values.
     */
    public static <R> R callWithoutSession(Supplier<R> supplier) {
        ConfigEditSession previous = ACTIVE_SESSION.get();
        if (previous == null) {
            return supplier.get();
        }
        ACTIVE_SESSION.remove();
        try {
            return supplier.get();
        } finally {
            ACTIVE_SESSION.set(previous);
        }
    }

    /**
     * Reads the true committed value of {@code property}, bypassing any active edit session overlay.
     */
    public static <T> T readCommitted(Property<T> property) {
        return callWithoutSession(property::get);
    }

    /**
     * Fast-path lookup invoked by {@link AbstractProperty#get()} to resolve a staged draft value
     * if an edit session is active on the current thread.
     *
     * @param property The property being read.
     * @param <T>      The property value type.
     * @return The staged draft value, or {@code null} if no session is active or the property is unstaged.
     */
    @SuppressWarnings("unchecked")
    public static <T> @Nullable T resolveActiveStagedValue(Property<T> property) {
        if (property == null || ACTIVE_SESSION_DEPTH.get() <= 0) {
            return null;
        }
        ConfigEditSession active = ACTIVE_SESSION.get();
        if (active == null || active.stagedValues.isEmpty()) {
            return null;
        }
        return (T) active.stagedValues.get(property.canonicalProperty());
    }
}
