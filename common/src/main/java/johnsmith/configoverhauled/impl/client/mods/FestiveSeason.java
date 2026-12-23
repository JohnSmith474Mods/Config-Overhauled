package johnsmith.configoverhauled.impl.client.mods;

import johnsmith.configoverhauled.Config;

import java.time.LocalDate;
import java.time.Month;

/**
 * Resolves the active seasonal event for festive ModMenu++ descriptions and iconography.
 */
public enum FestiveSeason {
    NONE(""),
    APRIL_FOOLS("april_fools"),
    HALLOWEEN("halloween"),
    CHRISTMAS("christmas");

    private final String keySuffix;

    FestiveSeason(String keySuffix) {
        this.keySuffix = keySuffix;
    }

    public String keySuffix() {
        return keySuffix;
    }

    /**
     * Returns the currently active festive season, or {@link #NONE} if outside seasonal windows
     * or if festive descriptions are disabled in client settings.
     */
    public static FestiveSeason active() {
        if (!Boolean.TRUE.equals(Config.ENABLE_FESTIVE_DESCRIPTIONS.get())) {
            return NONE;
        }
        return forDate(LocalDate.now());
    }

    public static FestiveSeason forDate(LocalDate date) {
        Month month = date.getMonth();
        int day = date.getDayOfMonth();
        if (month == Month.APRIL && day == 1) {
            return APRIL_FOOLS;
        }
        if ((month == Month.OCTOBER && day >= 25) || (month == Month.NOVEMBER && day == 1)) {
            return HALLOWEEN;
        }
        if (month == Month.DECEMBER) {
            return CHRISTMAS;
        }
        return NONE;
    }
}
