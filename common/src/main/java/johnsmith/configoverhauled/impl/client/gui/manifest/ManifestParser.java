package johnsmith.configoverhauled.impl.client.gui.manifest;

import johnsmith.configoverhauled.api.core.Category;
import johnsmith.configoverhauled.api.core.ConfigContainer;
import johnsmith.configoverhauled.api.core.ConfigManager;
import johnsmith.configoverhauled.api.core.Group;
import johnsmith.configoverhauled.api.core.property.Property;
import johnsmith.configoverhauled.impl.client.gui.ConfigTranslationHelper;
import johnsmith.configoverhauled.impl.platform.Services;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Parses localized manifest markup strings into renderable styled spans and clickable deep-link runs.
 * <p>
 * Supported tags:
 * <ul>
 *     <li>{@code <config:id/>} or {@code <config:id>label</config>}</li>
 *     <li>{@code <category:path/>} or {@code <category:path>label</category>}</li>
 *     <li>{@code <group:path/>} or {@code <group:path>label</group>}</li>
 *     <li>{@code <property:path/>} or {@code <property:path>label</property>}</li>
 *     <li>Inline styling: {@code <b>...</b>}, {@code <i>...</i>}, {@code <u>...</u>}</li>
 * </ul>
 * Paths may optionally be prefixed with {@code <containerId>/} to cross-reference another container.
 */
public final class ManifestParser {
    private static final Set<String> WARNED_TARGETS = ConcurrentHashMap.newKeySet();

    public record Document(List<Span> spans) {
        public static final Document EMPTY = new Document(List.of());

        public boolean isEmpty() {
            return this.spans.isEmpty();
        }
    }

    public record Span(
            String text,
            boolean bold,
            boolean italic,
            boolean underlined,
            @Nullable ConfigNavigationTarget target,
            @Nullable String unresolvedReference,
            int customColor
    ) {
        public Span(
                String text,
                boolean bold,
                boolean italic,
                boolean underlined,
                @Nullable ConfigNavigationTarget target,
                @Nullable String unresolvedReference
        ) {
            this(text, bold, italic, underlined, target, unresolvedReference, 0);
        }

        public boolean isLink() {
            return this.target != null;
        }

        public boolean isUnresolved() {
            return this.unresolvedReference != null;
        }
    }

    private ManifestParser() {}

    public static Document parse(
            String rawText,
            ConfigManager manager,
            @Nullable ConfigContainer contextContainer,
            @Nullable Category contextCategory
    ) {
        if (rawText == null || rawText.isEmpty()) {
            return Document.EMPTY;
        }

        String normalized = rawText.replace("\r\n", "\n").replace('\r', '\n');
        List<Span> spans = new ArrayList<>();

        int boldDepth = 0;
        int italicDepth = 0;
        int underlineDepth = 0;

        StringBuilder buffer = new StringBuilder();
        int len = normalized.length();
        int i = 0;

        while (i < len) {
            char c = normalized.charAt(i);
            if (c == '<') {
                int closeIdx = normalized.indexOf('>', i + 1);
                if (closeIdx > i + 1) {
                    String tagBody = normalized.substring(i + 1, closeIdx).trim();

                    // Style open/close tags
                    if (tagBody.equalsIgnoreCase("b")) {
                        flushText(spans, buffer, boldDepth > 0, italicDepth > 0, underlineDepth > 0);
                        boldDepth++;
                        i = closeIdx + 1;
                        continue;
                    } else if (tagBody.equalsIgnoreCase("/b")) {
                        flushText(spans, buffer, boldDepth > 0, italicDepth > 0, underlineDepth > 0);
                        boldDepth = Math.max(0, boldDepth - 1);
                        i = closeIdx + 1;
                        continue;
                    } else if (tagBody.equalsIgnoreCase("i")) {
                        flushText(spans, buffer, boldDepth > 0, italicDepth > 0, underlineDepth > 0);
                        italicDepth++;
                        i = closeIdx + 1;
                        continue;
                    } else if (tagBody.equalsIgnoreCase("/i")) {
                        flushText(spans, buffer, boldDepth > 0, italicDepth > 0, underlineDepth > 0);
                        italicDepth = Math.max(0, italicDepth - 1);
                        i = closeIdx + 1;
                        continue;
                    } else if (tagBody.equalsIgnoreCase("u")) {
                        flushText(spans, buffer, boldDepth > 0, italicDepth > 0, underlineDepth > 0);
                        underlineDepth++;
                        i = closeIdx + 1;
                        continue;
                    } else if (tagBody.equalsIgnoreCase("/u")) {
                        flushText(spans, buffer, boldDepth > 0, italicDepth > 0, underlineDepth > 0);
                        underlineDepth = Math.max(0, underlineDepth - 1);
                        i = closeIdx + 1;
                        continue;
                    }

                    // Reference link tags: <kind:path/> or <kind:path>label</kind>
                    int colonIdx = tagBody.indexOf(':');
                    if (colonIdx > 0) {
                        String kind = tagBody.substring(0, colonIdx).trim().toLowerCase(Locale.ROOT);
                        if (isReferenceKind(kind)) {
                            boolean selfClosing = tagBody.endsWith("/");
                            String rawPath = selfClosing
                                    ? tagBody.substring(colonIdx + 1, tagBody.length() - 1).trim()
                                    : tagBody.substring(colonIdx + 1).trim();

                            String customLabel = null;
                            int nextIndex = closeIdx + 1;

                            if (!selfClosing) {
                                String closingToken = "</" + kind + ">";
                                int endTagIdx = indexOfIgnoreCase(normalized, closingToken, closeIdx + 1);
                                if (endTagIdx >= 0) {
                                    customLabel = normalized.substring(closeIdx + 1, endTagIdx);
                                    nextIndex = endTagIdx + closingToken.length();
                                } else {
                                    // Treat unclosed tag gracefully as self-closing
                                    selfClosing = true;
                                }
                            }

                            flushText(spans, buffer, boldDepth > 0, italicDepth > 0, underlineDepth > 0);
                            ConfigNavigationTarget target = resolveTarget(kind, rawPath, manager, contextContainer, contextCategory);

                            if (target != null) {
                                String label = (customLabel != null && !customLabel.isBlank())
                                        ? customLabel
                                        : resolveAutoLabel(kind, target);
                                spans.add(new Span(label, boldDepth > 0, italicDepth > 0, underlineDepth > 0, target, null));
                            } else {
                                String ref = kind + ":" + rawPath;
                                String fallback = (customLabel != null && !customLabel.isBlank()) ? customLabel : rawPath;
                                warnUnresolved(manager, ref);
                                spans.add(new Span(fallback, boldDepth > 0, italicDepth > 0, underlineDepth > 0, null, ref));
                            }

                            i = nextIndex;
                            continue;
                        }
                    }
                }
            }

            buffer.append(c);
            i++;
        }

        flushText(spans, buffer, boldDepth > 0, italicDepth > 0, underlineDepth > 0);
        return new Document(List.copyOf(spans));
    }

    private static void flushText(List<Span> spans, StringBuilder buffer, boolean bold, boolean italic, boolean underlined) {
        if (!buffer.isEmpty()) {
            spans.add(new Span(buffer.toString(), bold, italic, underlined, null, null));
            buffer.setLength(0);
        }
    }

    private static boolean isReferenceKind(String kind) {
        return kind.equals("config") || kind.equals("category") || kind.equals("group") || kind.equals("property");
    }

    private static int indexOfIgnoreCase(String haystack, String needle, int fromIndex) {
        int max = haystack.length() - needle.length();
        for (int i = fromIndex; i <= max; i++) {
            if (haystack.regionMatches(true, i, needle, 0, needle.length())) {
                return i;
            }
        }
        return -1;
    }

    public static @Nullable ConfigNavigationTarget resolveTarget(
            String kind,
            String rawPath,
            ConfigManager manager,
            @Nullable ConfigContainer contextContainer,
            @Nullable Category contextCategory
    ) {
        if (rawPath == null || rawPath.isBlank()) {
            return null;
        }

        if ("config".equals(kind)) {
            return manager.getConfig(rawPath).map(ConfigNavigationTarget::ofContainer).orElse(null);
        }

        ConfigContainer explicitContainer = null;
        String remainder = rawPath;
        int slashIdx = rawPath.indexOf('/');
        if (slashIdx > 0) {
            String containerId = rawPath.substring(0, slashIdx).trim();
            remainder = rawPath.substring(slashIdx + 1).trim();
            explicitContainer = manager.getConfig(containerId).orElse(null);
            if (explicitContainer == null) {
                return null;
            }
        }

        // First try container/category-relative resolution when no explicit container was provided
        if (explicitContainer == null) {
            if (contextCategory != null) {
                ConfigNavigationTarget relative = resolveInCategory(kind, remainder, contextCategory);
                if (relative != null) {
                    return relative;
                }
            }
            if (contextContainer != null) {
                ConfigNavigationTarget inContext = resolveInContainer(kind, remainder, contextContainer);
                if (inContext != null) {
                    return inContext;
                }
            }
            if (contextContainer == null || !ConfigContainer.MAIN_ID.equals(contextContainer.id())) {
                return resolveInContainer(kind, remainder, manager.mainConfig());
            }
            return null;
        }

        return resolveInContainer(kind, remainder, explicitContainer);
    }

    private static @Nullable ConfigNavigationTarget resolveInCategory(String kind, String remainder, Category category) {
        if ("group".equals(kind)) {
            Group group = findGroupByPath(category, remainder);
            return group != null ? ConfigNavigationTarget.ofGroup(group) : null;
        }
        if ("property".equals(kind)) {
            int lastDot = remainder.lastIndexOf('.');
            if (lastDot <= 0 || lastDot >= remainder.length() - 1) {
                return null;
            }
            String groupPath = remainder.substring(0, lastDot);
            String propName = remainder.substring(lastDot + 1);
            Group group = findGroupByPath(category, groupPath);
            if (group == null) {
                return null;
            }
            Property<?> prop = findPropertyInGroup(group, propName);
            return prop != null ? ConfigNavigationTarget.ofProperty(group, prop) : null;
        }
        return null;
    }

    private static @Nullable ConfigNavigationTarget resolveInContainer(String kind, String remainder, ConfigContainer container) {
        if ("category".equals(kind)) {
            Category cat = findCategory(container, remainder);
            return cat != null ? ConfigNavigationTarget.ofCategory(cat) : null;
        }

        int firstDot = remainder.indexOf('.');
        if (firstDot <= 0 || firstDot >= remainder.length() - 1) {
            return null;
        }
        String catId = remainder.substring(0, firstDot);
        String afterCat = remainder.substring(firstDot + 1);
        Category category = findCategory(container, catId);
        if (category == null) {
            return null;
        }

        return resolveInCategory(kind, afterCat, category);
    }

    private static @Nullable Category findCategory(ConfigContainer container, String categoryId) {
        for (Category category : container.getCategories()) {
            if (category.id().equals(categoryId)) {
                return category;
            }
        }
        return null;
    }

    private static @Nullable Group findGroupByPath(Category category, String groupPath) {
        for (Group top : category.groups()) {
            Group match = findGroupRecursive(top, groupPath);
            if (match != null) {
                return match;
            }
        }
        return null;
    }

    private static @Nullable Group findGroupRecursive(Group current, String targetPath) {
        if (current.groupPath().equals(targetPath)) {
            return current;
        }
        if (!targetPath.startsWith(current.groupPath() + ".")) {
            return null;
        }
        for (Group sub : current.subGroups()) {
            Group match = findGroupRecursive(sub, targetPath);
            if (match != null) {
                return match;
            }
        }
        return null;
    }

    private static @Nullable Property<?> findPropertyInGroup(Group group, String resourceName) {
        for (Property<?> property : group.properties()) {
            if (property.resourceName().equals(resourceName)) {
                return property;
            }
        }
        return null;
    }

    public static String resolveAutoLabel(String kind, ConfigNavigationTarget target) {
        return switch (kind) {
            case "config" -> ConfigTranslationHelper.translateContainer(target.container()).getString();
            case "category" -> ConfigTranslationHelper.translateCategory(target.category()).getString();
            case "group" -> ConfigTranslationHelper.translateGroup(target.group()).getString();
            case "property" -> ConfigTranslationHelper.translateProperty(target.property()).getString();
            default -> target.buildBreadcrumb().getString();
        };
    }

    private static void warnUnresolved(ConfigManager manager, String reference) {
        if (Services.PLATFORM.isDevelopmentEnvironment() && WARNED_TARGETS.add(manager.modId() + "|" + reference)) {
            manager.logWarn(
                    "[Config Overhauled] Unresolved manifest reference '<{}/>' in mod '{}'.",
                    reference, manager.modId()
            );
        }
    }
}
