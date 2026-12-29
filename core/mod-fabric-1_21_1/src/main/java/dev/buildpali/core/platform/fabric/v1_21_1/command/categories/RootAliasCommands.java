package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import dev.buildpali.core.platform.fabric.v1_21_1.service.macro.PresetPackService;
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
import java.util.Collections;
import java.util.TreeMap;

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
            Map<String, DynamicRootCommandManager.Mount> missed = new TreeMap<>();
            for (var entry : byName.values()) {
                if (DynamicRootCommandManager.isMountedIn(dispatcher, entry.aliasName)) continue;
                var m = DynamicRootCommandManager.mount(dispatcher, null, entry.aliasName, entry.command, entry.ownerId, false);
                switch (m) {
                    case MOUNTED -> mounted++;
                    case TAKEN -> taken++;
                    case RESERVED -> reserved++;
                    default -> { }
                }
                if (m == DynamicRootCommandManager.Mount.TAKEN || m == DynamicRootCommandManager.Mount.RESERVED) {
                    missed.put(entry.aliasName.toLowerCase(Locale.ROOT), m);
                }
            }
            notMounted = missed;
            int again = DynamicRootCommandManager.remountAll(dispatcher);
            lastMount = new int[]{byName.size(), mounted, taken, reserved, again};
            if (mounted > 0 || taken > 0 || again > 0) {
                LOGGER.info("Mounted {} of {} aliases as root commands ({} names another mod has, {} reserved){}",
                    mounted, byName.size(), taken, reserved, again > 0 ? ", " + again + " earlier roots again" : "");
            }
        }
    }

    /**
     * The packs' root commands as the packs are now: a switched-off pack's names go, a switched-on pack's come. Without
     * it {@code /set} stayed after {@code custom preset off we_compat}.
     */
    public static void refreshPacks(net.minecraft.server.MinecraftServer server) {
        if (server == null) return;
        var dispatcher = server.getCommandManager().getDispatcher();
        var registry = BuildPaliCoreFabricMod.getAliasRegistry();
        Map<String, CommandAliasRegistry.AliasWithOwner> now = registry == null ? Map.of()
            : byName(registry.getAllAliasesWithOwners().values(), registry);
        for (var root : java.util.List.copyOf(DynamicRootCommandManager.getRegisteredRoots().values())) {
            if (!PresetPackService.PACK_ALIAS_OWNER.equals(root.creatorId())) continue;
            var alias = now.get(root.name());
            if (alias == null || !alias.command.equals(root.targetCommand())) {
                DynamicRootCommandManager.unregisterRoot(dispatcher, null, root.name());
            }
        }
        register(dispatcher);
        dev.buildpali.core.platform.fabric.v1_21_1.command.CommandUtils.syncCommandTreeAll(server);
    }

    /** The alias names the last mount could not take as root commands, and why (another mod's, reserved). */
    public static volatile Map<String, DynamicRootCommandManager.Mount> notMounted = Collections.emptyMap();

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
            if (PresetPackService.PACK_BP_ONLY_ALIAS_OWNER.equals(e.ownerId)) continue;   // works only under /bp
            String key = (e.aliasName.startsWith("/") ? e.aliasName.substring(1) : e.aliasName).toLowerCase(Locale.ROOT).trim();
            var had = out.get(key);
            if (had == null || e.ownerId.equals(registry.publishedOwner(e.aliasName))) out.put(key, e);
        }
        return out;
    }
}
