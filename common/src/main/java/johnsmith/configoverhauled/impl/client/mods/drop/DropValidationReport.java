package johnsmith.configoverhauled.impl.client.mods.drop;

import java.util.List;

/**
 * Aggregated result of running {@link ModDropPipeline} across a batch of dropped {@code .jar} files.
 */
public record DropValidationReport(
        List<DroppedModManifest> manifests,
        List<DropFinding> findings,
        boolean hasExistingInstalledMod
) {
    public boolean hasErrors() {
        return findings.stream().anyMatch(f -> f.severity() == DropFinding.Severity.ERROR);
    }

    public boolean hasWarnings() {
        return findings.stream().anyMatch(f -> f.severity() == DropFinding.Severity.WARNING);
    }
}
