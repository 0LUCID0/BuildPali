package dev.buildpali.core.platform.fabric.v1_21_1.command.executor;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.brush.BrushTool;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockImpl;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * FastAsyncWorldEdit's command and scattercommand brushes: each dab runs the brush's commands
 * ({@code ;}-separated, as the player, with the player's permissions) at the clicked block —
 * or, scattered, at {@code points} random ground blocks under the brush at least
 * {@code spacing} apart. {x} {y} {z} and {size} in a command are the point and the radius.
 * Whatever the commands edit is undone as those commands are; the brush itself writes nothing.
 */
public final class CommandBrush implements BrushTool {

    private final List<String> commands = new ArrayList<>();
    private final int points, spacing;
    private int size;
    private Block material = new FabricBlockImpl("minecraft:air");
    private final Random random = new Random();

    /** @param points 0: run once at the clicked block; more: scattered over the ground */
    public CommandBrush(int radius, String commands, int points, int spacing) {
        this.size = Math.max(1, radius);
        for (String c : commands.split(";")) {
            String t = c.trim();
            if (t.startsWith("/")) t = t.substring(1);
            if (!t.isEmpty()) this.commands.add(t);
        }
        this.points = Math.max(0, Math.min(64, points));
        this.spacing = Math.max(0, spacing);
    }

    @Override
    public String getBrushId() {
        return points > 0 ? "scattercommand" : "command";
    }

    @Override
    public String getDisplayName() {
        return (points > 0 ? "Scatter command (" + points + ")" : "Command") + " brush: " + String.join("; ", commands);
    }

    @Override
    public void apply(BrushContext context) {
        if (!(context instanceof SessionBrushContext ctx) || commands.isEmpty()) return;
        ServerPlayerEntity player = ctx.player();
        if (player == null) return;
        List<BlockPos3i> at = new ArrayList<>();
        BlockPos3i c = ctx.getTargetPos();
        if (points == 0) {
            at.add(c);
        } else {
            for (int tries = 0; tries < points * 20 && at.size() < points; tries++) {
                int dx = random.nextInt(2 * size + 1) - size, dz = random.nextInt(2 * size + 1) - size;
                if (dx * dx + dz * dz > size * size) continue;
                BlockPos3i ground = ground(ctx, c.getX() + dx, c.getY(), c.getZ() + dz);
                if (ground == null) continue;
                boolean near = false;
                for (BlockPos3i p : at) {
                    long ddx = p.getX() - ground.getX(), ddz = p.getZ() - ground.getZ();
                    if (ddx * ddx + ddz * ddz < (long) spacing * spacing) { near = true; break; }
                }
                if (!near) at.add(ground);
            }
        }
        var manager = player.getServer().getCommandManager();
        for (BlockPos3i p : at) {
            for (String cmd : commands) {
                String line = cmd.replace("{x}", String.valueOf(p.getX())).replace("{y}", String.valueOf(p.getY()))
                    .replace("{z}", String.valueOf(p.getZ())).replace("{size}", String.valueOf(size));
                manager.executeWithPrefix(player.getCommandSource(), line);
            }
        }
    }

    /** The highest solid block of column (x, z) within the brush's height, or null. */
    private BlockPos3i ground(SessionBrushContext ctx, int x, int cy, int z) {
        for (int y = cy + size; y >= cy - size; y--) {
            BlockPos3i p = BlockPos3i.of(x, y, z);
            Block b = ctx.getBlock(p);
            Block above = ctx.getBlock(BlockPos3i.of(x, y + 1, z));
            if (b != null && !b.getId().endsWith("air") && (above == null || above.getId().endsWith("air"))) return p;
        }
        return null;
    }

    @Override
    public int getEstimatedBlockCount() {
        return 0;
    }

    @Override
    public int getSize() {
        return size;
    }

    @Override
    public void setSize(int size) {
        this.size = Math.max(1, size);
    }

    @Override
    public Block getMaterial() {
        return material;
    }

    @Override
    public void setMaterial(Block block) {
        if (block != null) material = block;
    }

    @Override
    public BrushTool copy() {
        CommandBrush b = new CommandBrush(size, String.join(";", commands), points, spacing);
        b.setMask(getMask());
        return b;
    }
}
