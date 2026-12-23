package johnsmith.configoverhauled.impl.client.mods.drop;

import java.util.List;

/**
 * Single composable validation rule in the {@link ModDropPipeline} chain of responsibility.
 */
@FunctionalInterface
public interface ModDropRule {
    void evaluate(DroppedModManifest manifest, ModDropPipeline.DropContext context, List<DropFinding> findings);
}
