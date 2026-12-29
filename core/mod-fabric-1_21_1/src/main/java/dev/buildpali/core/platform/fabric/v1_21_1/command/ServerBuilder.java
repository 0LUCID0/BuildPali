package dev.buildpali.core.platform.fabric.v1_21_1.command;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.tree.LiteralCommandNode;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.command.ServerCommandSource;

import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.UUID;

/**
 * Who builds when no player does: a command block, a function or the console gets a stand-in, which has a selection, a
 * clipboard and an undo of its own (one for the whole server). It stands where the command runs and may do what the
 * command's source may.
 */
public final class ServerBuilder {

    private static final GameProfile PROFILE =
        new GameProfile(UUID.nameUUIDFromBytes("buildpali:server".getBytes(StandardCharsets.UTF_8)), "[BuildPali]");

    /** The categories that build. The others keep what they do without a player (variables of the server, settings). */
    private static final Set<String> BUILDING =
        Set.of("selection", "edit", "generate", "clipboard", "schematic", "history", "near", "entity", "run");

    private static final Set<String> NAMES_ENTITIES = Set.of("entity", "run");

    private ServerBuilder() {}

    public static boolean is(PlayerEntity player) {
        return player != null && PROFILE.getId().equals(player.getUuid());
    }

    /** {@code source}, with the stand-in when {@code command} builds and no player gives it. A command that may name the
     * giver ({@code @s} of an entity) stays with that entity. */
    public static ServerCommandSource forCommand(ServerCommandSource source, CommandContext<?> command) {
        if (source.getPlayer() != null || !builds(command)) return source;
        if (source.getEntity() != null && command.getNodes().stream().anyMatch(n -> NAMES_ENTITIES.contains(n.getNode().getName()))) return source;
        FakePlayer player = FakePlayer.get(source.getWorld(), PROFILE);
        var at = source.getPosition();
        var turned = source.getRotation();
        player.refreshPositionAndAngles(at.x, at.y, at.z, turned.y, turned.x);
        return source.withEntity(player);
    }

    /** Whether {@code command} is {@code /bp} or a {@code /name} of an alias or macro. */
    public static boolean isOurs(CommandContext<?> command) {
        var nodes = command.getNodes();
        if (nodes.isEmpty()) return false;
        String root = nodes.get(0).getNode().getName();
        return root.equals("bp") || DynamicRootCommandManager.isRootRegistered(root);
    }

    private static boolean builds(CommandContext<?> command) {
        var nodes = command.getNodes();
        if (!isOurs(command)) return false;
        if (!nodes.get(0).getNode().getName().equals("bp")) return true;
        if (nodes.size() < 2) return false;
        if (!(nodes.get(1).getNode() instanceof LiteralCommandNode<?> category)) return true;   // an alias
        String name = category.getLiteral();
        return BUILDING.contains(name) || name.equals("custom") && nodes.size() > 2 && nodes.get(2).getNode().getName().equals("macro");
    }
}
