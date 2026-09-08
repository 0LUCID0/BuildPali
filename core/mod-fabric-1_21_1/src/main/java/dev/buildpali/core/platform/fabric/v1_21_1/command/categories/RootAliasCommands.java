package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import com.mojang.brigadier.CommandDispatcher;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.DynamicRootCommandManager;
import net.minecraft.server.command.ServerCommandSource;
import java.util.logging.Logger;

/**
 * Root-level aliases dynamically mounted on the Brigadier dispatcher.
 * Sublimates external preset and custom aliases into root commands without hardcoded brand bindings.
 */
public final class RootAliasCommands {
    private static final Logger LOGGER = Logger.getLogger(RootAliasCommands.class.getName());

    private RootAliasCommands() {}

    public static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
        if (dispatcher == null) return;

        var registry = BuildPaliCoreFabricMod.getAliasRegistry();
        if (registry != null) {
            var allAliases = registry.getAllAliasesWithOwners();
            int count = 0;
            for (var entry : allAliases.values()) {
                if (!DynamicRootCommandManager.isRootRegistered(entry.aliasName)) {
                    DynamicRootCommandManager.registerRoot(
                        dispatcher, null, entry.aliasName, entry.command, entry.ownerId, false);
                    count++;
                }
            }
            if (count > 0) {
                LOGGER.info("[BuildPali] Mounted " + count + " preset/custom aliases to root dispatcher.");
            }
        }
    }
}