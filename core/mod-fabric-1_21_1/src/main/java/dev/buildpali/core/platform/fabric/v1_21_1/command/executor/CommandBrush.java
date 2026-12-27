package dev.buildpali.core.platform.fabric.v1_21_1.command.executor;

import dev.buildpali.api.msg.InputException;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.brush.BrushTool;
import dev.buildpali.core.logic.command.syntax.BrushCommandText;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockImpl;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * FastAsyncWorldEdit's command and scattercommand brushes: each dab runs the brush's commands
 * ({@code ;}-separated, as the player, with the player's permissions) at the clicked block —
 * or, scattered, at {@code points} random ground blocks under the brush at least
 * {@code spacing} apart. What a command can name is in {@link BrushCommandText}.
 * Whatever the commands edit is undone as those commands are; the brush itself writes nothing.
 */
public final class CommandBrush implements BrushTool {

    private final BrushCommandText text;
    private final int points, spacing;
    private int size;
    private Block material = new FabricBlockImpl("minecraft:air");
    private final Random random = new Random();

    /**
     * @throws InputException when a command has a place that cannot be filled
     * @param points 0: run once at the clicked block; more: scattered over the ground
     */
    public CommandBrush(int radius, String commands, int points, int spacing) {
        this.size = Math.max(1, radius);
        this.text = new BrushCommandText(commands);
        this.points = Math.max(0, Math.min(64, points));
        this.spacing = Math.max(0, spacing);
    }

    @Override
    public String getBrushId() {
        return points > 0 ? "scattercommand" : "command";
    }

    @Override
    public String getDisplayName() {
        return (points > 0 ? "Scatter command (" + points + ")" : "Command") + " brush: " + String.join("; ", text.commands());
    }

    @Override
    public void apply(BrushContext context) {
        if (!(context instanceof SessionBrushContext ctx) || text.commands().isEmpty()) return;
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
            List<String> lines;
            try {
                lines = text.at(p.getX(), p.getY(), p.getZ(), size);
            } catch (InputException refused) {   // a formula with no result at this point
                player.sendMessage(BuildPaliCoreFabricMod.msg(refused.getKey(), refused.getArgs()), false);
                continue;
            }
            for (String line : lines) manager.executeWithPrefix(player.getCommandSource(), line);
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
        CommandBrush b = new CommandBrush(size, String.join(";", text.commands()), points, spacing);
        b.setMask(getMask());
        return b;
    }
}
