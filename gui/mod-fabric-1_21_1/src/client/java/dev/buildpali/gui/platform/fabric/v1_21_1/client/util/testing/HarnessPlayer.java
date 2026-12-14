package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing;

import dev.buildpali.gui.integration.GuiEditorPackets;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessFiles.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessLight.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessUi.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld.*;

/** Editor harness helpers. Acting as the player: commands, teleports, clicks, tools in hand, key presses. */
public final class HarnessPlayer {

    private HarnessPlayer() {}

    // ------------------------------------------------ item tools (/bp tool)
    /** Puts a stick in the main hand and binds {@code /bp tool bind <tool>} to it (FIFO, as the player). */
    public static void holdStickWithTool(String tool) {
        runRaw("item replace entity @s weapon.mainhand with minecraft:stick");
        runCommand("tool bind " + tool);
    }

    /** Unbinds the stick and empties the hand again. */
    public static void dropToolStick() {
        runCommand("tool unbind");
        runRaw("item replace entity @s weapon.mainhand with minecraft:air");
    }

    /** A real left click on {@code pos}, as the client sends it (creative: START_DESTROY_BLOCK). */
    public static void leftClickBlock(BlockPos pos) {
        MC.interactionManager.attackBlock(pos, Direction.UP);
    }

    /** A real right click on {@code pos}'s top face. */
    public static void rightClickBlock(BlockPos pos) {
        MC.interactionManager.interactBlock(MC.player, Hand.MAIN_HAND,
                new BlockHitResult(Vec3d.ofCenter(pos).add(0, 0.5, 0),
                        Direction.UP, pos, false));
    }

    /** Whether the player stands within {@code dist} blocks of {@code pos} (reach for tool clicks). */
    public static boolean playerNear(BlockPos pos, double dist) {
        return MC.player != null && MC.player.getPos().distanceTo(Vec3d.ofCenter(pos)) < dist;
    }

    /** Runs a raw command (no "/bp " prefix) as the player — e.g. WorldEdit's "//copy". FIFO like runCommand. */
    public static void runRaw(String cmd) {
        MinecraftServer server = MC != null ? MC.getServer() : null;
        if (server == null) return;
        server.execute(() -> {
            try {
                ServerPlayerEntity sp = server.getPlayerManager().getPlayer(MC.player.getUuid());
                var src = sp != null ? sp.getCommandSource() : server.getCommandSource();
                server.getCommandManager().executeWithPrefix(src, cmd);
            } catch (Throwable t) {
                LOGGER.warn("[EditorTest] raw command '{}' threw {}", cmd, t.toString());
            }
        });
    }

    public static String xyz(BlockPos p) {
        return p.getX() + "," + p.getY() + "," + p.getZ();
    }

    public static void selRegion(int idx, int inset, int sizeMinusOne) {
        BlockPos a = regionMin(idx).add(inset, inset, inset);
        BlockPos b = a.add(sizeMinusOne, sizeMinusOne, sizeMinusOne);
        GuiEditorPackets.selectPos(1, a);
        GuiEditorPackets.selectPos(2, b);
    }

    /** Moves the player to {@code pos}; util edits work relative to where they stand. */
    public static void teleportTo(BlockPos pos) {
        MinecraftServer server = MC != null ? MC.getServer() : null;
        if (server == null || MC.player == null) return;
        server.execute(() -> {
            try {
                ServerPlayerEntity sp = server.getPlayerManager().getPlayer(MC.player.getUuid());
                if (sp != null) {
                    sp.teleport((ServerWorld) sp.getWorld(),
                            pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5,
                            sp.getYaw(), sp.getPitch());
                }
            } catch (Throwable t) {
                LOGGER.warn("[EditorTest] teleport failed: {}", t.toString());
            }
        });
    }

    /** Teleports the player (flying, so the view holds still) facing yaw/pitch. */
    public static void teleportLooking(BlockPos pos, float yaw, float pitch) {
        MinecraftServer server = MC != null ? MC.getServer() : null;
        if (server == null || MC.player == null) return;
        server.execute(() -> {
            try {
                ServerPlayerEntity sp = server.getPlayerManager().getPlayer(MC.player.getUuid());
                if (sp != null) {
                    sp.getAbilities().flying = true;
                    sp.sendAbilitiesUpdate();
                    sp.teleport((ServerWorld) sp.getWorld(),
                            pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, pitch);
                }
            } catch (Throwable t) {
                LOGGER.warn("[EditorTest] teleport failed: {}", t.toString());
            }
        });
    }

    /** Runs a raw /bp command as the player (for commands with no packet path). */
    public static void runCommand(String cmd) {
        MinecraftServer server = MC != null ? MC.getServer() : null;
        if (server == null || MC.player == null) return;
        server.execute(() -> {
            try {
                ServerPlayerEntity sp = server.getPlayerManager().getPlayer(MC.player.getUuid());
                var src = sp != null ? sp.getCommandSource() : server.getCommandSource();
                server.getCommandManager().executeWithPrefix(src, cmd.isEmpty() ? "/bp" : "/bp " + cmd);
            } catch (Throwable t) {
                LOGGER.warn("[EditorTest] command {} failed: {}", cmd, t.toString());
            }
        });
    }
}

