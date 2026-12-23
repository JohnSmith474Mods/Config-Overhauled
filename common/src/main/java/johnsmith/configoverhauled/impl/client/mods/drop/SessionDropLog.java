package johnsmith.configoverhauled.impl.client.mods.drop;

import johnsmith.configoverhauled.Config;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Chronological in-memory log of mod JAR drops and validation findings recorded during the current
 * game session, backing both the header history button and the Quit Game reminder.
 */
public final class SessionDropLog {

    public record Entry(List<String> fileNames, List<DropFinding> findings) {}

    private static final List<Entry> ENTRIES = new ArrayList<>();
    private static boolean quitReminderAcknowledged = false;

    private SessionDropLog() {}

    public static synchronized void record(DropValidationReport report) {
        if (report == null || report.manifests().isEmpty()) {
            return;
        }
        List<String> files = report.manifests().stream().map(DroppedModManifest::fileName).toList();
        ENTRIES.add(new Entry(files, List.copyOf(report.findings())));
        quitReminderAcknowledged = false;
    }

    public static synchronized boolean hasEntries() {
        return !ENTRIES.isEmpty();
    }

    public static synchronized int entryCount() {
        return ENTRIES.size();
    }

    public static synchronized List<Entry> entries() {
        return Collections.unmodifiableList(new ArrayList<>(ENTRIES));
    }

    public static synchronized @Nullable DropFinding.Severity highestSeverity() {
        DropFinding.Severity best = null;
        for (Entry entry : ENTRIES) {
            for (DropFinding finding : entry.findings()) {
                if (best == null || finding.severity().sortOrder < best.sortOrder) {
                    best = finding.severity();
                }
            }
        }
        return best;
    }

    public static synchronized boolean shouldRemindOnQuit() {
        if (quitReminderAcknowledged || ENTRIES.isEmpty()) {
            return false;
        }
        DropReminderLevel level = Config.DROP_REMINDER_LEVEL.get();
        if (level == null || level == DropReminderLevel.OFF) {
            return false;
        }
        DropFinding.Severity highest = highestSeverity();
        return switch (level) {
            case ALL -> highest != null;
            case WARNING -> highest == DropFinding.Severity.WARNING || highest == DropFinding.Severity.ERROR;
            case ERROR -> highest == DropFinding.Severity.ERROR;
            case OFF -> false;
        };
    }

    public static synchronized void acknowledgeQuitReminder() {
        quitReminderAcknowledged = true;
    }
}
