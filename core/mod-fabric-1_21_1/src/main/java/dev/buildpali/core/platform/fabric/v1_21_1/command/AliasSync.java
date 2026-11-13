package dev.buildpali.core.platform.fabric.v1_21_1.command;

import dev.buildpali.core.logic.command.alias.AliasArgs;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.network.SelectionCustomPayloads;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The aliases a player can run, sent to their editor (the command palette lists them with their usage): on join and
 * whenever the aliases are saved (every change saves them). Rows are "name TAB usage TAB owner".
 */
public final class AliasSync {

    private static final Logger LOG = LoggerFactory.getLogger("buildpali-command");

    private AliasSync() {}

    public static void sendTo(ServerPlayerEntity player) {
        var registry = BuildPaliCoreFabricMod.getAliasRegistry();
        if (registry == null || player == null || !ServerPlayNetworking.canSend(player, SelectionCustomPayloads.ALIAS_LIST_ID)) return;
        String pid = player.getUuidAsString();
        boolean admin = BuildPaliCoreFabricMod.hasPermission(player.getCommandSource(), "buildpali.alias.admin", 2);
        List<String> rows = new ArrayList<>();
        // own, shared with them, published: the ones lookup finds without admin reach
        for (var e : new TreeMap<>(registry.getVisibleAliases(pid, false)).entrySet()) {
            var a = e.getValue();
            rows.add(a.aliasName + "\t" + AliasArgs.usage("/bp " + a.aliasName, a.command) + "\t" + registry.getOwnerName(a.ownerId));
        }
        try {
            ServerPlayNetworking.send(player, new SelectionCustomPayloads.AliasListPayload(rows));
        } catch (Exception e) {
            LOG.debug("Could not send the alias list to {}", player.getName().getString(), e);
        }
    }

    public static void sendAll(MinecraftServer server) {
        if (server == null) return;
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) sendTo(p);
    }
}
