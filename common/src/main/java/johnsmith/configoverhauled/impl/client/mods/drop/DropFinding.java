package johnsmith.configoverhauled.impl.client.mods.drop;

import johnsmith.configoverhauled.Constants;

import net.minecraft.network.chat.Component;

/**
 * Single typed diagnostic produced by a {@link ModDropRule} during drag-and-drop JAR validation.
 */
public record DropFinding(Severity severity, String modLabel, Component message) {

    public enum Severity {
        ERROR(0, Constants.Gui.COLOR_STATUS_ERROR, "[ERROR] "),
        WARNING(1, Constants.Gui.COLOR_STATUS_WARNING, "[WARN] "),
        INFO(2, 0xFF77DDDD, "[INFO] ");

        public final int sortOrder;
        public final int color;
        public final String prefix;

        Severity(int sortOrder, int color, String prefix) {
            this.sortOrder = sortOrder;
            this.color = color;
            this.prefix = prefix;
        }
    }
}
