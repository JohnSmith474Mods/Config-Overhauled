package johnsmith.configoverhauled.impl.client.mods;

import johnsmith.configoverhauled.Constants;

import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Resolves and parses optional localized rich-text mod descriptions declared under
 * {@code config_overhauled.mod_description.<modId>} (and seasonal {@code .april_fools},
 * {@code .halloween}, {@code .christmas} variants) in {@code assets/<modId>/lang/*.json}.
 * <p>
 * Supports nested and multi-line {@code <b>}, {@code <i>}, {@code <u>}, {@code <s>}, {@code <obf>},
 * {@code <sga>}, {@code <rainbow>}, and {@code <color:#RRGGBB>} tags without affecting native
 * Mod Menu, Forge, or NeoForge screens.
 */
public final class ModDescriptionFormatter {
    public static final String KEY_PREFIX = "config_overhauled.mod_description.";
    private static final long RAINBOW_PERIOD_MS = 4000L;
    private static final float RAINBOW_HUE_STEP_PER_CHAR = 0.045F;
    private static final float RAINBOW_SATURATION = 0.85F;
    private static final float RAINBOW_VALUE = 1.0F;
    private static final FontDescription SGA_FONT = new FontDescription.Resource(Identifier.withDefaultNamespace("alt"));
    private static final Pattern TAG_PATTERN = Pattern.compile(
            "<(/?)(b|i|u|s|obf|sga|rainbow|color)(?::(#[0-9a-fA-F]{6}))?>",
            Pattern.CASE_INSENSITIVE
    );

    private record StyleState(Style style, boolean rainbow) {}

    /**
     * Stateful parser session carrying the active style stack and rainbow phase across newline
     * boundaries so multi-line tags persist cleanly across wrapped lines.
     */
    public static final class ParseSession {
        private final Deque<StyleState> styleStack = new ArrayDeque<>();
        private final float rainbowPhase;
        private int rainbowCharCounter = 0;

        private ParseSession() {
            this.styleStack.push(new StyleState(Style.EMPTY, false));
            this.rainbowPhase = (System.currentTimeMillis() % RAINBOW_PERIOD_MS) / (float) RAINBOW_PERIOD_MS;
        }
    }

    private ModDescriptionFormatter() {}

    public static ParseSession newSession() {
        return new ParseSession();
    }

    public static String translationKey(String modId) {
        return KEY_PREFIX + modId;
    }

    public static String festiveTranslationKey(String modId, FestiveSeason season) {
        return KEY_PREFIX + modId + "." + season.keySuffix();
    }

    public static boolean hasRichDescription(String modId) {
        return resolveActiveKey(modId) != null;
    }

    public static String resolveRawDescription(String modId, String fallbackDescription) {
        String key = resolveActiveKey(modId);
        if (key != null) {
            return Language.getInstance().getOrDefault(key);
        }
        return fallbackDescription != null ? fallbackDescription : "";
    }

    private static String resolveActiveKey(String modId) {
        if (modId == null || modId.isBlank()) {
            return null;
        }
        Language lang = Language.getInstance();
        FestiveSeason season = FestiveSeason.active();
        if (season != FestiveSeason.NONE) {
            String festiveKey = festiveTranslationKey(modId, season);
            if (lang.has(festiveKey)) {
                return festiveKey;
            }
        }
        String baseKey = translationKey(modId);
        return lang.has(baseKey) ? baseKey : null;
    }

    /**
     * Strips supported rich-text tags for clean screen-reader narration.
     */
    public static String stripTags(String raw) {
        if (raw == null || raw.isEmpty()) {
            return "";
        }
        return TAG_PATTERN.matcher(raw).replaceAll("");
    }

    /**
     * Parses a single line of CO rich-text markup using {@code session} so open tags carry across newlines.
     */
    public static MutableComponent parseStyledLine(String line, boolean richEnabled, ParseSession session) {
        if (!richEnabled || line == null) {
            return Component.literal(line != null ? line : "");
        }
        if (line.indexOf('<') < 0) {
            MutableComponent plain = Component.empty();
            session.rainbowCharCounter = appendStyledSegment(plain, line, session.styleStack.peek(), session.rainbowPhase, session.rainbowCharCounter);
            return plain;
        }

        MutableComponent result = Component.empty();
        Matcher matcher = TAG_PATTERN.matcher(line);
        int cursor = 0;
        while (matcher.find()) {
            if (matcher.start() > cursor) {
                session.rainbowCharCounter = appendStyledSegment(
                        result,
                        line.substring(cursor, matcher.start()),
                        session.styleStack.peek(),
                        session.rainbowPhase,
                        session.rainbowCharCounter
                );
            }
            boolean closing = "/".equals(matcher.group(1));
            String tag = matcher.group(2).toLowerCase(Locale.ROOT);
            String colorArg = matcher.group(3);

            if (closing) {
                if (session.styleStack.size() > 1) {
                    session.styleStack.pop();
                }
            } else {
                StyleState current = session.styleStack.peek();
                StyleState next = switch (tag) {
                    case "b" -> new StyleState(current.style().withBold(true), current.rainbow());
                    case "i" -> new StyleState(current.style().withItalic(true), current.rainbow());
                    case "u" -> new StyleState(current.style().withUnderlined(true), current.rainbow());
                    case "s" -> new StyleState(current.style().withStrikethrough(true), current.rainbow());
                    case "obf" -> new StyleState(current.style().withObfuscated(true), current.rainbow());
                    case "sga" -> new StyleState(current.style().withFont(SGA_FONT), current.rainbow());
                    case "rainbow" -> new StyleState(current.style(), true);
                    case "color" -> new StyleState(parseColor(colorArg, current.style()), false);
                    default -> current;
                };
                session.styleStack.push(next);
            }
            cursor = matcher.end();
        }
        if (cursor < line.length()) {
            session.rainbowCharCounter = appendStyledSegment(
                    result,
                    line.substring(cursor),
                    session.styleStack.peek(),
                    session.rainbowPhase,
                    session.rainbowCharCounter
            );
        }
        return result;
    }

    private static int appendStyledSegment(
            MutableComponent target,
            String text,
            StyleState state,
            float rainbowPhase,
            int charCounter
    ) {
        if (!state.rainbow()) {
            target.append(Component.literal(text).withStyle(state.style()));
            return charCounter;
        }
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (Character.isWhitespace(c)) {
                target.append(Component.literal(String.valueOf(c)).withStyle(state.style()));
            } else {
                float hue = ((rainbowPhase - charCounter * RAINBOW_HUE_STEP_PER_CHAR) % 1.0F + 1.0F) % 1.0F;
                int rgb = Mth.hsvToRgb(hue, RAINBOW_SATURATION, RAINBOW_VALUE);
                target.append(Component.literal(String.valueOf(c)).withStyle(state.style().withColor(TextColor.fromRgb(rgb))));
                charCounter++;
            }
        }
        return charCounter;
    }

    private static Style parseColor(String hex, Style current) {
        if (hex == null || hex.length() != 7) {
            return current;
        }
        try {
            int rgb = Integer.parseInt(hex.substring(1), 16);
            return current.withColor(TextColor.fromRgb(rgb));
        } catch (NumberFormatException e) {
            Constants.LOG.debug("Ignoring invalid hex color tag '{}': {}", hex, e.getMessage());
            return current;
        }
    }
}
