package dev.buildpali.core.platform.fabric.v1_21_1.command;

import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.LiteralCommandNode;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.service.system.PermissionService;
import net.minecraft.server.command.ServerCommandSource;

/**
 * Says why a {@code /bp} line is refused in survival mode; the command tree hides it there, so the game would only
 * call it unknown.
 */
public final class ModeRefusal {

    private ModeRefusal() {}

    /** Whether {@code line} (without its slash) names a command the player's game mode hides; the player is told. */
    public static boolean refused(ServerCommandSource source, String line) {
        if (!line.startsWith("bp ") || PermissionService.modeAllowsTools(source)) return false;
        CommandNode<ServerCommandSource> node = source.getServer().getCommandManager().getDispatcher().getRoot().getChild("bp");
        if (node == null) return false;
        for (String word : line.substring(3).trim().split("\\s+")) {
            node = node.getChild(word);
            if (!(node instanceof LiteralCommandNode)) return false;
            if (!node.canUse(source)) {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.permission.survival", "node",
                    PermissionService.serverNode(PermissionService.SURVIVAL_NODE)));
                return true;
            }
        }
        return false;
    }
}
