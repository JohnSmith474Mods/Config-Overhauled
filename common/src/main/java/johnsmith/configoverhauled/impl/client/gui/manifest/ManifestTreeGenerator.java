package johnsmith.configoverhauled.impl.client.gui.manifest;

import johnsmith.configoverhauled.api.core.Category;
import johnsmith.configoverhauled.api.core.ConfigContainer;
import johnsmith.configoverhauled.api.core.Group;
import johnsmith.configoverhauled.api.core.property.Property;
import johnsmith.configoverhauled.api.data.ConfigScope;
import johnsmith.configoverhauled.impl.client.gui.ConfigTranslationHelper;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Synthesizes a structured, clickable ASCII tree overview document for a {@link ConfigContainer}
 * or {@link Category} whenever no explicit localized manifest is defined.
 */
public final class ManifestTreeGenerator {
    private static final int PIPE_COLOR = 0xFF7A7A7A;
    private static final int MUTED_COLOR = 0xFF9E9E9E;
    private static final int HEADER_COLOR = 0xFFFFEE88;
    private static final int SCOPE_CLIENT_COLOR = 0xFF77CCFF;
    private static final int SCOPE_GLOBAL_COLOR = 0xFF99EE88;
    private static final int SCOPE_LEVEL_COLOR = 0xFFFFBB66;

    private ManifestTreeGenerator() {}

    public static ManifestParser.Document forContainer(ConfigContainer container, boolean isIngame) {
        List<ManifestParser.Span> spans = new ArrayList<>();
        List<Category> categories = container.getCategories();

        if (categories.isEmpty()) {
            spans.add(new ManifestParser.Span("No categories defined in this configuration.", false, true, false, null, null, MUTED_COLOR));
            return new ManifestParser.Document(List.copyOf(spans));
        }

        // Root node (clickable config link)
        spans.add(new ManifestParser.Span(
                ConfigTranslationHelper.translateContainer(container).getString(),
                true, false, false,
                ConfigNavigationTarget.ofContainer(container),
                null
        ));
        appendScopeSummary(spans, collectScopes(container));
        spans.add(newline());

        for (int i = 0; i < categories.size(); i++) {
            Category category = categories.get(i);
            boolean lastCategory = (i == categories.size() - 1);
            String branch = lastCategory ? "└─ " : "├─ ";
            String childPrefix = lastCategory ? "   " : "│  ";

            spans.add(pipe(branch));
            spans.add(new ManifestParser.Span(
                    ConfigTranslationHelper.translateCategory(category).getString(),
                    true, false, false,
                    ConfigNavigationTarget.ofCategory(category),
                    null
            ));
            boolean available = ConfigNavigationTarget.isCategoryAvailable(category, isIngame);
            if (!available) {
                spans.add(muted(" (in-world)"));
            }
            spans.add(newline());

            List<Group> groups = category.groups();
            for (int g = 0; g < groups.size(); g++) {
                appendGroupTree(spans, groups.get(g), childPrefix, g == groups.size() - 1, isIngame);
            }
        }

        return new ManifestParser.Document(List.copyOf(spans));
    }

    public static ManifestParser.Document forCategory(Category category, boolean isIngame) {
        List<ManifestParser.Span> spans = new ArrayList<>();
        List<Group> groups = category.groups();

        if (groups.isEmpty()) {
            spans.add(new ManifestParser.Span("No groups defined in this category.", false, true, false, null, null, MUTED_COLOR));
            return new ManifestParser.Document(List.copyOf(spans));
        }

        // Root node (clickable category link)
        spans.add(new ManifestParser.Span(
                ConfigTranslationHelper.translateCategory(category).getString(),
                true, false, false,
                ConfigNavigationTarget.ofCategory(category),
                null
        ));
        appendScopeSummary(spans, collectScopes(category));
        spans.add(newline());

        for (int g = 0; g < groups.size(); g++) {
            appendGroupTree(spans, groups.get(g), "", g == groups.size() - 1, isIngame);
        }

        return new ManifestParser.Document(List.copyOf(spans));
    }

    public static String describeContainerSummary(ConfigContainer container) {
        List<Category> categories = container.getCategories();
        int catCount = categories.size();
        int propCount = 0;
        for (Category category : categories) {
            propCount += countProperties(category.groups());
        }
        String scopes = formatScopes(collectScopes(container));
        String base = container.id() + " │ "
                + catCount + (catCount == 1 ? " category" : " categories")
                + ", " + propCount + (propCount == 1 ? " property" : " properties");
        return scopes.isEmpty() ? base : base + " │ " + scopes;
    }

    public static String describeCategorySummary(Category category) {
        int groupCount = countGroups(category.groups());
        int propCount = countProperties(category.groups());
        String scopes = formatScopes(collectScopes(category));
        String containerTitle = ConfigTranslationHelper.translateContainer(category.container()).getString();
        String base = containerTitle + " › " + category.id()
                + " │ " + groupCount + (groupCount == 1 ? " group" : " groups")
                + ", " + propCount + (propCount == 1 ? " property" : " properties");
        return scopes.isEmpty() ? base : base + " │ " + scopes;
    }

    public static String describeCompactCategorySubtitle(Category category) {
        int propCount = countProperties(category.groups());
        String scopes = formatScopes(collectScopes(category));
        String countText = propCount + (propCount == 1 ? " property" : " properties");
        return scopes.isEmpty() ? countText : scopes + " • " + countText;
    }

    private static void appendGroupTree(
            List<ManifestParser.Span> spans,
            Group group,
            String prefix,
            boolean isLast,
            boolean isIngame
    ) {
        String branch = isLast ? "└─ " : "├─ ";
        String nextPrefix = prefix + (isLast ? "   " : "│  ");

        spans.add(pipe(prefix + branch));
        spans.add(new ManifestParser.Span(
                ConfigTranslationHelper.translateGroup(group).getString(),
                false, false, false,
                ConfigNavigationTarget.ofGroup(group),
                null
        ));
        spans.add(newline());

        List<Property<?>> visibleProps = new ArrayList<>();
        for (Property<?> prop : group.properties()) {
            if (isIngame || prop.scope() != ConfigScope.LEVEL) {
                visibleProps.add(prop);
            }
        }
        List<Group> subGroups = group.subGroups();

        int totalChildren = visibleProps.size() + subGroups.size();
        int idx = 0;

        for (Property<?> prop : visibleProps) {
            boolean lastChild = (idx == totalChildren - 1);
            spans.add(pipe(nextPrefix + (lastChild ? "└─ " : "├─ ")));
            spans.add(new ManifestParser.Span(
                    ConfigTranslationHelper.translateProperty(prop).getString(),
                    false, false, false,
                    ConfigNavigationTarget.ofProperty(group, prop),
                    null
            ));
            spans.add(scopeBadge(prop.scope()));
            spans.add(newline());
            idx++;
        }

        for (Group sub : subGroups) {
            boolean lastChild = (idx == totalChildren - 1);
            appendGroupTree(spans, sub, nextPrefix, lastChild, isIngame);
            idx++;
        }
    }

    private static Set<ConfigScope> collectScopes(ConfigContainer container) {
        Set<ConfigScope> scopes = EnumSet.noneOf(ConfigScope.class);
        for (Category category : container.getCategories()) {
            collectScopesRecursive(category.groups(), scopes);
        }
        return scopes;
    }

    private static Set<ConfigScope> collectScopes(Category category) {
        Set<ConfigScope> scopes = EnumSet.noneOf(ConfigScope.class);
        collectScopesRecursive(category.groups(), scopes);
        return scopes;
    }

    private static void collectScopesRecursive(List<Group> groups, Set<ConfigScope> out) {
        for (Group group : groups) {
            for (Property<?> prop : group.properties()) {
                out.add(prop.scope());
            }
            collectScopesRecursive(group.subGroups(), out);
        }
    }

    private static int countGroups(List<Group> groups) {
        int count = 0;
        for (Group group : groups) {
            count++;
            count += countGroups(group.subGroups());
        }
        return count;
    }

    private static int countProperties(List<Group> groups) {
        int count = 0;
        for (Group group : groups) {
            count += group.properties().size();
            count += countProperties(group.subGroups());
        }
        return count;
    }

    private static String formatScopes(Set<ConfigScope> scopes) {
        if (scopes.isEmpty()) {
            return "";
        }
        List<String> names = new ArrayList<>();
        if (scopes.contains(ConfigScope.CLIENT)) names.add("Client");
        if (scopes.contains(ConfigScope.GLOBAL)) names.add("Global");
        if (scopes.contains(ConfigScope.LEVEL)) names.add("Level");
        return String.join("/", names);
    }

    private static void appendScopeSummary(List<ManifestParser.Span> spans, Set<ConfigScope> scopes) {
        String formatted = formatScopes(scopes);
        if (!formatted.isEmpty()) {
            spans.add(new ManifestParser.Span("  [" + formatted + "]", false, false, false, null, null, HEADER_COLOR));
        }
    }

    private static ManifestParser.Span scopeBadge(ConfigScope scope) {
        return switch (scope) {
            case CLIENT -> new ManifestParser.Span(" [Client]", false, false, false, null, null, SCOPE_CLIENT_COLOR);
            case GLOBAL -> new ManifestParser.Span(" [Global]", false, false, false, null, null, SCOPE_GLOBAL_COLOR);
            case LEVEL -> new ManifestParser.Span(" [Level]", false, false, false, null, null, SCOPE_LEVEL_COLOR);
        };
    }

    private static ManifestParser.Span pipe(String text) {
        return new ManifestParser.Span(text, false, false, false, null, null, PIPE_COLOR);
    }

    private static ManifestParser.Span muted(String text) {
        return new ManifestParser.Span(text, false, true, false, null, null, MUTED_COLOR);
    }

    private static ManifestParser.Span newline() {
        return new ManifestParser.Span("\n", false, false, false, null, null, 0);
    }
}
