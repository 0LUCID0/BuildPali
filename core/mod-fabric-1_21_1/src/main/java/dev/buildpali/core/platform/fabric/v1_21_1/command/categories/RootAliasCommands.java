package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import com.mojang.brigadier.CommandDispatcher;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.DynamicRootCommandManager;
import net.minecraft.server.command.ServerCommandSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Root-level aliases dynamically mounted on the Brigadier dispatcher.
 * Sublimates external preset and custom aliases into root commands without hardcoded brand bindings.
 */
public final class RootAliasCommands {
    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-command");

    private RootAliasCommands() {}

    public static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
        if (dispatcher == null) return;

        var registry = BuildPaliCoreFabricMod.getAliasRegistry();
        if (registry != null) {
            var allAliases = registry.getAllAliasesWithOwners();
            int count = 0, taken = 0;
            for (var entry : allAliases.values()) {
                if (!DynamicRootCommandManager.isRootRegistered(entry.aliasName)) {
                    if (DynamicRootCommandManager.registerRoot(
                            dispatcher, null, entry.aliasName, entry.command, entry.ownerId, false)) count++;
                    else taken++;
                }
            }
            if (count > 0 || taken > 0) {
                LOGGER.info("Mounted {} aliases as root commands ({} names taken or reserved)", count, taken);
            }
        }
    }
}