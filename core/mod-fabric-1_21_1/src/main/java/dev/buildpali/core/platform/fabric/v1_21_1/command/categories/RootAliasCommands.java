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

    private RootAliasCommands() {}

    /**
     * Mounts every alias name once into {@code dispatcher} (a new one on each data pack load), then the roots mounted
     * while playing (macros, /alias mount). Two players may have an alias of the same name: the published one is the
     * root command.
     */
    public static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
        if (dispatcher == null) return;

        var registry = BuildPaliCoreFabricMod.getAliasRegistry();
        if (registry != null) {
            Map<String, CommandAliasRegistry.AliasWithOwner> byName = byName(registry.getAllAliasesWithOwners().values(), registry);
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
     * One entry per alias name (lower case, no leading slash): the published one first (what everyone runs), else the
     * first found.
     */
    static Map<String, CommandAliasRegistry.AliasWithOwner> byName(Iterable<CommandAliasRegistry.AliasWithOwner> all,
                                                                   CommandAliasRegistry registry) {
        Map<String, CommandAliasRegistry.AliasWithOwner> out = new LinkedHashMap<>();
        for (var e : all) {
            if (e.aliasName == null) continue;
            String key = (e.aliasName.startsWith("/") ? e.aliasName.substring(1) : e.aliasName).toLowerCase(Locale.ROOT).trim();
            var had = out.get(key);
            if (had == null || e.ownerId.equals(registry.publishedOwner(e.aliasName))) out.put(key, e);
        }
        return out;
    }
}
