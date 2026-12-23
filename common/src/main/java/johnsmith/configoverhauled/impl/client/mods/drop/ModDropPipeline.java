package johnsmith.configoverhauled.impl.client.mods.drop;

import johnsmith.configoverhauled.api.client.mods.CatalogMode;
import johnsmith.configoverhauled.impl.client.mods.ClientServices;
import johnsmith.configoverhauled.impl.client.mods.DefaultModCatalog;

import net.minecraft.network.chat.Component;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Broker / Chain-of-Responsibility pipeline executing all cross-platform mod JAR drop validation
 * rules against normalized {@link DroppedModManifest}s produced by {@link IModJarInspector}.
 */
public final class ModDropPipeline {

    public record DropContext(
            IModJarInspector inspector,
            CatalogMode catalogMode,
            Map<String, DroppedModManifest> batchByModId
    ) {}

    private static final List<ModDropRule> PER_JAR_RULES = List.of(
            ModDropPipeline::checkArchiveIntegrity,
            ModDropPipeline::checkLoaderCompatibility,
            ModDropPipeline::checkEnvironmentSide,
            ModDropPipeline::checkMinecraftVersion,
            ModDropPipeline::checkLoaderVersion,
            ModDropPipeline::checkJavaVersion,
            ModDropPipeline::checkExistingMod,
            ModDropPipeline::checkRequiredDependencies,
            ModDropPipeline::checkIncompatibilities,
            ModDropPipeline::checkRecommendedDependencies
    );

    private ModDropPipeline() {}

    public static DropValidationReport evaluate(List<Path> droppedPaths) {
        IModJarInspector inspector = ClientServices.JAR_INSPECTOR;
        List<DroppedModManifest> manifests = new ArrayList<>();
        for (Path path : droppedPaths) {
            if (path == null || !Files.isRegularFile(path)) {
                continue;
            }
            if (!path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".jar")) {
                continue;
            }
            manifests.add(inspector.inspectJar(path));
        }
        if (manifests.isEmpty()) {
            return new DropValidationReport(List.of(), List.of(), false);
        }

        Map<String, DroppedModManifest> batchByModId = new HashMap<>();
        for (DroppedModManifest m : manifests) {
            if (m.modId() != null && !m.modId().isBlank()) {
                batchByModId.putIfAbsent(m.modId(), m);
            }
        }

        CatalogMode catalogMode = DefaultModCatalog.get().mode();
        DropContext context = new DropContext(inspector, catalogMode, batchByModId);
        List<DropFinding> findings = new ArrayList<>();
        boolean hasExistingInstalled = false;

        for (DroppedModManifest manifest : manifests) {
            if (manifest.modId() != null && inspector.getInstalledModVersion(manifest.modId()).isPresent()) {
                hasExistingInstalled = true;
            }
            for (int i = 0; i < PER_JAR_RULES.size(); i++) {
                PER_JAR_RULES.get(i).evaluate(manifest, context, findings);
                if (manifest.unreadableZip()) {
                    break;
                }
                if (i == 1 && !manifest.hasActiveLoaderMetadata()) {
                    break;
                }
            }
        }

        // Batch-level rule: Fabric without Mod Menu notice
        if (catalogMode == CatalogMode.CONFIG_OVERHAULED_ONLY) {
            findings.add(new DropFinding(
                    DropFinding.Severity.INFO,
                    "",
                    Component.translatable("config_overhauled.mods.drop.co_only_notice")
            ));
        }

        findings.sort(Comparator.comparingInt(f -> f.severity().sortOrder));
        return new DropValidationReport(List.copyOf(manifests), List.copyOf(findings), hasExistingInstalled);
    }

    private static void checkArchiveIntegrity(DroppedModManifest m, DropContext ctx, List<DropFinding> out) {
        if (m.unreadableZip()) {
            out.add(new DropFinding(
                    DropFinding.Severity.ERROR,
                    m.fileName(),
                    Component.translatable("config_overhauled.mods.drop.rule.unreadable", m.fileName())
            ));
        }
    }

    private static void checkLoaderCompatibility(DroppedModManifest m, DropContext ctx, List<DropFinding> out) {
        if (m.unreadableZip() || m.hasActiveLoaderMetadata()) {
            return;
        }
        String currentLoader = ctx.inspector().activeLoader().displayName();
        if (!m.detectedLoaders().isEmpty()) {
            String foreign = LoaderKind.formatAll(m.detectedLoaders());
            out.add(new DropFinding(
                    DropFinding.Severity.ERROR,
                    m.fileName(),
                    Component.translatable("config_overhauled.mods.drop.mismatch_single", foreign, m.fileName(), currentLoader)
            ));
        } else {
            out.add(new DropFinding(
                    DropFinding.Severity.ERROR,
                    m.fileName(),
                    Component.translatable("config_overhauled.mods.drop.mismatch_unknown", m.fileName(), currentLoader)
            ));
        }
    }

    private static void checkEnvironmentSide(DroppedModManifest m, DropContext ctx, List<DropFinding> out) {
        if (m.environment() == DroppedModManifest.EnvironmentSide.SERVER) {
            out.add(new DropFinding(
                    DropFinding.Severity.WARNING,
                    m.effectiveLabel(),
                    Component.translatable("config_overhauled.mods.drop.rule.server_only", m.effectiveLabel())
            ));
        }
    }

    private static void checkMinecraftVersion(DroppedModManifest m, DropContext ctx, List<DropFinding> out) {
        if (m.requiredMinecraftRange() == null || m.requiredMinecraftRange().isBlank()) {
            return;
        }
        String runningMc = ctx.inspector().runningMinecraftVersion();
        if (runningMc.isBlank()) {
            return;
        }
        VersionMatchResult result = ctx.inspector().matchesVersionRange(runningMc, m.requiredMinecraftRange());
        if (result == VersionMatchResult.MISMATCH) {
            out.add(new DropFinding(
                    DropFinding.Severity.ERROR,
                    m.effectiveLabel(),
                    Component.translatable("config_overhauled.mods.drop.rule.mc_mismatch", m.effectiveLabel(), m.requiredMinecraftRange(), runningMc)
            ));
        } else if (result == VersionMatchResult.UNPARSEABLE) {
            out.add(new DropFinding(
                    DropFinding.Severity.INFO,
                    m.effectiveLabel(),
                    Component.translatable("config_overhauled.mods.drop.rule.unparseable_range", m.effectiveLabel(), "Minecraft", m.requiredMinecraftRange())
            ));
        }
    }

    private static void checkLoaderVersion(DroppedModManifest m, DropContext ctx, List<DropFinding> out) {
        if (m.requiredLoaderRange() == null || m.requiredLoaderRange().isBlank()) {
            return;
        }
        String runningLoader = ctx.inspector().runningLoaderVersion();
        if (runningLoader.isBlank()) {
            return;
        }
        String loaderName = ctx.inspector().activeLoader().displayName();
        VersionMatchResult result = ctx.inspector().matchesVersionRange(runningLoader, m.requiredLoaderRange());
        if (result == VersionMatchResult.MISMATCH) {
            out.add(new DropFinding(
                    DropFinding.Severity.ERROR,
                    m.effectiveLabel(),
                    Component.translatable("config_overhauled.mods.drop.rule.loader_mismatch", m.effectiveLabel(), loaderName, m.requiredLoaderRange(), runningLoader)
            ));
        } else if (result == VersionMatchResult.UNPARSEABLE) {
            out.add(new DropFinding(
                    DropFinding.Severity.INFO,
                    m.effectiveLabel(),
                    Component.translatable("config_overhauled.mods.drop.rule.unparseable_range", m.effectiveLabel(), loaderName, m.requiredLoaderRange())
            ));
        }
    }

    private static void checkJavaVersion(DroppedModManifest m, DropContext ctx, List<DropFinding> out) {
        if (m.requiredJavaRange() == null || m.requiredJavaRange().isBlank()) {
            return;
        }
        String runningJava = Integer.toString(Runtime.version().feature());
        VersionMatchResult result = ctx.inspector().matchesVersionRange(runningJava, m.requiredJavaRange());
        if (result == VersionMatchResult.MISMATCH) {
            out.add(new DropFinding(
                    DropFinding.Severity.ERROR,
                    m.effectiveLabel(),
                    Component.translatable("config_overhauled.mods.drop.rule.java_mismatch", m.effectiveLabel(), m.requiredJavaRange(), runningJava)
            ));
        } else if (result == VersionMatchResult.UNPARSEABLE) {
            out.add(new DropFinding(
                    DropFinding.Severity.INFO,
                    m.effectiveLabel(),
                    Component.translatable("config_overhauled.mods.drop.rule.unparseable_range", m.effectiveLabel(), "Java", m.requiredJavaRange())
            ));
        }
    }

    private static void checkExistingMod(DroppedModManifest m, DropContext ctx, List<DropFinding> out) {
        if (m.modId() == null || m.modId().isBlank()) {
            return;
        }
        Optional<String> installedOpt = ctx.inspector().getInstalledModVersion(m.modId());
        if (installedOpt.isEmpty()) {
            return;
        }
        String installedVer = installedOpt.get();
        String droppedVer = m.version() != null ? m.version() : "";
        VersionCompareResult cmp = ctx.inspector().compareVersions(droppedVer, installedVer);

        Component msg = switch (cmp) {
            case NEWER -> Component.translatable("config_overhauled.mods.drop.rule.existing_update", m.effectiveLabel(), installedVer, droppedVer);
            case OLDER -> Component.translatable("config_overhauled.mods.drop.rule.existing_downgrade", m.effectiveLabel(), installedVer, droppedVer);
            case SAME -> Component.translatable("config_overhauled.mods.drop.rule.existing_same", m.effectiveLabel(), installedVer);
            case UNPARSEABLE -> Component.translatable("config_overhauled.mods.drop.rule.existing_unknown", m.effectiveLabel(), installedVer, droppedVer.isBlank() ? "?" : droppedVer);
        };
        out.add(new DropFinding(DropFinding.Severity.WARNING, m.effectiveLabel(), msg));
    }

    private static void checkRequiredDependencies(DroppedModManifest m, DropContext ctx, List<DropFinding> out) {
        for (DroppedModManifest.DependencyRequirement dep : m.requiredDependencies()) {
            String depId = dep.modId();
            if (depId == null || depId.isBlank()) {
                continue;
            }
            Optional<String> installedVer = ctx.inspector().getInstalledModVersion(depId);
            if (installedVer.isEmpty()) {
                DroppedModManifest sibling = ctx.batchByModId().get(depId);
                if (sibling != null) {
                    installedVer = Optional.ofNullable(sibling.version());
                } else {
                    out.add(new DropFinding(
                            DropFinding.Severity.ERROR,
                            m.effectiveLabel(),
                            Component.translatable("config_overhauled.mods.drop.rule.missing_dep", m.effectiveLabel(), depId, dep.versionRange() != null ? dep.versionRange() : "*")
                    ));
                    continue;
                }
            }
            if (installedVer.isPresent() && dep.versionRange() != null && !dep.versionRange().isBlank()) {
                VersionMatchResult match = ctx.inspector().matchesVersionRange(installedVer.get(), dep.versionRange());
                if (match == VersionMatchResult.MISMATCH) {
                    out.add(new DropFinding(
                            DropFinding.Severity.ERROR,
                            m.effectiveLabel(),
                            Component.translatable("config_overhauled.mods.drop.rule.dep_version_mismatch", m.effectiveLabel(), depId, dep.versionRange(), installedVer.get())
                    ));
                } else if (match == VersionMatchResult.UNPARSEABLE) {
                    out.add(new DropFinding(
                            DropFinding.Severity.INFO,
                            m.effectiveLabel(),
                            Component.translatable("config_overhauled.mods.drop.rule.unparseable_range", m.effectiveLabel(), depId, dep.versionRange())
                    ));
                }
            }
        }
    }

    private static void checkIncompatibilities(DroppedModManifest m, DropContext ctx, List<DropFinding> out) {
        for (DroppedModManifest.DependencyRequirement conflict : m.incompatibilities()) {
            String conflictId = conflict.modId();
            if (conflictId == null || conflictId.isBlank()) {
                continue;
            }
            Optional<String> installedVer = ctx.inspector().getInstalledModVersion(conflictId);
            if (installedVer.isEmpty()) {
                DroppedModManifest sibling = ctx.batchByModId().get(conflictId);
                if (sibling != null) {
                    installedVer = Optional.ofNullable(sibling.version());
                }
            }
            if (installedVer.isEmpty()) {
                continue;
            }
            if (conflict.versionRange() == null || conflict.versionRange().isBlank() || "*".equals(conflict.versionRange().trim())) {
                out.add(new DropFinding(
                        DropFinding.Severity.ERROR,
                        m.effectiveLabel(),
                        Component.translatable("config_overhauled.mods.drop.rule.conflict", m.effectiveLabel(), conflictId)
                ));
            } else {
                VersionMatchResult match = ctx.inspector().matchesVersionRange(installedVer.get(), conflict.versionRange());
                if (match == VersionMatchResult.MATCH) {
                    out.add(new DropFinding(
                            DropFinding.Severity.ERROR,
                            m.effectiveLabel(),
                            Component.translatable("config_overhauled.mods.drop.rule.conflict", m.effectiveLabel(), conflictId)
                    ));
                }
            }
        }
    }

    private static void checkRecommendedDependencies(DroppedModManifest m, DropContext ctx, List<DropFinding> out) {
        for (DroppedModManifest.DependencyRequirement rec : m.recommendedDependencies()) {
            String recId = rec.modId();
            if (recId == null || recId.isBlank()) {
                continue;
            }
            if (ctx.inspector().getInstalledModVersion(recId).isEmpty() && !ctx.batchByModId().containsKey(recId)) {
                out.add(new DropFinding(
                        DropFinding.Severity.INFO,
                        m.effectiveLabel(),
                        Component.translatable("config_overhauled.mods.drop.rule.recommended_dep", m.effectiveLabel(), recId)
                ));
            }
        }
    }
}
