package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import com.mojang.brigadier.CommandDispatcher;
import dev.buildpali.core.logic.command.alias.CommandAliasRegistry;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.DynamicRootCommandManager;
import net.minecraft.server.command.ServerCommandSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Root-level aliases dynamically mounted on the Brigadier dispatcher.
 * Sublimates external preset and custom aliases into root commands without hardcoded brand bindings.
 */
public final class RootAliasCommands {
    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-command");

    /** The owner a published alias is listed under besides its own (each preset is there twice). */
    static final String GLOBAL_OWNER = dev.buildpali.core.logic.command.alias.AliasMemoryStore.GLOBAL_OWNER;

    private RootAliasCommands() {}

    /**
     * Mounts every alias name once into {@code dispatcher} (a new one on each data pack load), then the roots mounted
     * while playing (macros, /alias mount). The registry lists a published alias under its owner and under the global
     * owner: by entry, each name was tried twice - a name another mod has counted twice, and the order (a hash map's)
     * decided which owner's command a name got.
     */
    public static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
        if (dispatcher == null) return;

        var registry = BuildPaliCoreFabricMod.getAliasRegistry();
        if (registry != null) {
            Map<String, CommandAliasRegistry.AliasWithOwner> byName = byName(registry.getAllAliasesWithOwners().values());
            int mounted = 0, taken = 0, reserved = 0;
            for (var entry : byName.values()) {
                if (DynamicRootCommandManager.isMountedIn(dispatcher, entry.aliasName)) continue;
                switch (DynamicRootCommandManager.mount(dispatcher, null, entry.aliasName, entry.command, entry.ownerId, false)) {
                    case MOUNTED -> mounted++;
                    case TAKEN -> taken++;
                    case RESERVED -> reserved++;
                    default -> { }
                }
            }
            int again = DynamicRootCommandManager.remountAll(dispatcher);
            lastMount = new int[]{byName.size(), mounted, taken, reserved, again};
            if (mounted > 0 || taken > 0 || again > 0) {
                LOGGER.info("Mounted {} of {} aliases as root commands ({} names another mod has, {} reserved){}",
                    mounted, byName.size(), taken, reserved, again > 0 ? ", " + again + " earlier roots again" : "");
            }
        }
    }

    /** The last mount's counts: distinct names, mounted, taken, reserved, earlier roots mounted again (the harness reads it). */
    public static volatile int[] lastMount = new int[0];

    /**
     * One entry per alias name (lower case, no leading slash): the global listing first (what /bp alias runs), else
     * its owner's.
     */
    static Map<String, CommandAliasRegistry.AliasWithOwner> byName(Iterable<CommandAliasRegistry.AliasWithOwner> all) {
        Map<String, CommandAliasRegistry.AliasWithOwner> out = new LinkedHashMap<>();
        for (var e : all) {
            if (e.aliasName == null) continue;
            String key = (e.aliasName.startsWith("/") ? e.aliasName.substring(1) : e.aliasName).toLowerCase(Locale.ROOT).trim();
            var had = out.get(key);
            if (had == null || (GLOBAL_OWNER.equals(e.ownerId) && !GLOBAL_OWNER.equals(had.ownerId))) out.put(key, e);
        }
        return out;
    }
}
