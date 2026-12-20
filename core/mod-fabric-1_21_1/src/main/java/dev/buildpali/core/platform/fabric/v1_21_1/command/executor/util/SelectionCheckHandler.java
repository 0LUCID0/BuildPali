package dev.buildpali.core.platform.fabric.v1_21_1.command.executor.util;

import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.command.syntax.CommandOptions;
import dev.buildpali.core.logic.physics.GravityCheck;
import dev.buildpali.core.logic.physics.PhysicsGrid;
import dev.buildpali.core.logic.physics.PhysicsGrid.CellFacts;
import dev.buildpali.core.logic.physics.WalkCheck;
import dev.buildpali.core.logic.physics.WaterCheck;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandUtils;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.OptionsArgument;
import dev.buildpali.core.platform.fabric.v1_21_1.service.selection.SelectionService;
import net.minecraft.block.AbstractSignBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.DoorBlock;
import net.minecraft.block.FallingBlock;
import net.minecraft.block.FluidFillable;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.EmptyBlockView;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Runs the build physics checks (/bp selection check) on the box around the player's selection and reports them.
 *
 * <p>This is the platform half of the checks: it turns block states into the facts PhysicsGrid holds (collision
 * tops from the collision shape, vanilla's rules for falling blocks and for where flowing water may go) and words
 * the results; the rules themselves live in core logic.
 */
public final class SelectionCheckHandler {

    /** Largest box the checks read at once; they run on the server thread. */
    static final int MAX_VOLUME = 1_000_000;

    private SelectionCheckHandler() {}

    /** {@code /bp selection check}: walk, closed water from the box centre, and gravity in one summary. */
    public static int executeAll(CommandContext<ServerCommandSource> ctx) {
        PhysicsGrid grid = read(ctx.getSource());
        if (grid == null) return 0;
        reportWalk(ctx.getSource(), WalkCheck.run(grid));
        reportWater(ctx.getSource(), WaterCheck.closed(grid, centre(grid)), centre(grid), null);
        reportGravity(ctx.getSource(), GravityCheck.run(grid));
        return 1;
    }

    public static int executeWalk(CommandContext<ServerCommandSource> ctx) {
        PhysicsGrid grid = read(ctx.getSource());
        if (grid == null) return 0;
        reportWalk(ctx.getSource(), WalkCheck.run(grid));
        return 1;
    }

    /** {@code water [at=<point>] [level=<y>]}: closed check, or a bowl check filled up to {@code level}. */
    public static int executeWater(CommandContext<ServerCommandSource> ctx, CommandOptions options) {
        ServerCommandSource source = ctx.getSource();
        int[] at = OptionsArgument.at(ctx, options);
        if (at == OptionsArgument.INVALID_POS) return 0;
        Integer level = null;
        String rawLevel = options.value("level", null);
        if (rawLevel != null) {
            try {
                level = Integer.parseInt(rawLevel.trim());
            } catch (NumberFormatException e) {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.check.water.bad_level", "word", rawLevel));
                return 0;
            }
        }
        PhysicsGrid grid = read(source);
        if (grid == null) return 0;
        int[] start = at != null ? at : centre(grid);
        WaterCheck.Result r = level == null ? WaterCheck.closed(grid, start) : WaterCheck.bowl(grid, start, level);
        reportWater(source, r, start, level);
        return 1;
    }

    public static int executeGravity(CommandContext<ServerCommandSource> ctx) {
        PhysicsGrid grid = read(ctx.getSource());
        if (grid == null) return 0;
        reportGravity(ctx.getSource(), GravityCheck.run(grid));
        return 1;
    }

    // ---- reading the world -----------------------------------------------------------------------------------

    private static PhysicsGrid read(ServerCommandSource source) {
        String playerId = CommandUtils.getPlayerId(source);
        if (playerId == null) return null;
        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (!CommandUtils.requireCompleteSelection(source, sel)) return null;
        BlockPos3i p1 = sel.getPos1(), p2 = sel.getPos2();
        int minX = Math.min(p1.getX(), p2.getX()), maxX = Math.max(p1.getX(), p2.getX());
        int minY = Math.min(p1.getY(), p2.getY()), maxY = Math.max(p1.getY(), p2.getY());
        int minZ = Math.min(p1.getZ(), p2.getZ()), maxZ = Math.max(p1.getZ(), p2.getZ());
        long volume = (long) (maxX - minX + 1) * (maxY - minY + 1) * (maxZ - minZ + 1);
        if (volume > MAX_VOLUME) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.check.too_big",
                "volume", String.valueOf(volume), "limit", String.valueOf(MAX_VOLUME)));
            return null;
        }
        ServerWorld world = source.getWorld();
        PhysicsGrid grid = new PhysicsGrid(minX, minY, minZ, maxX, maxY, maxZ);
        Map<BlockState, CellFacts> cache = new IdentityHashMap<>();
        BlockPos.Mutable pos = new BlockPos.Mutable();
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                grid.setBelow(x, z, facts(world.getBlockState(pos.set(x, minY - 1, z)), cache));
                for (int y = minY; y <= maxY; y++) {
                    grid.set(x, y, z, facts(world.getBlockState(pos.set(x, y, z)), cache));
                }
            }
        }
        return grid;
    }

    private static CellFacts facts(BlockState state, Map<BlockState, CellFacts> cache) {
        CellFacts known = cache.get(state);
        if (known != null) return known;
        CellFacts f = state.isAir() ? CellFacts.AIR : new CellFacts(top(state, -1), sideTops(state),
            waterOpen(state), FallingBlock.canFallThrough(state), state.getBlock() instanceof FallingBlock);
        cache.put(state, f);
        return f;
    }

    private static double[] sideTops(BlockState state) {
        double[] tops = new double[4];
        for (int s = 0; s < 4; s++) tops[s] = top(state, s);
        return tops;
    }

    /**
     * The highest collision point of the block, over the whole block ({@code side} -1) or over the half facing
     * {@code PhysicsGrid.SIDES[side]}; 0 when it has no collision there.
     */
    private static double top(BlockState state, int side) {
        VoxelShape shape = state.getCollisionShape(EmptyBlockView.INSTANCE, BlockPos.ORIGIN);
        if (shape.isEmpty()) return 0;
        double top = 0;
        for (Box b : shape.getBoundingBoxes()) {
            boolean inHalf = switch (side) {
                case 0 -> b.maxX > 0.5;   // +X half
                case 1 -> b.minX < 0.5;   // -X half
                case 2 -> b.maxZ > 0.5;   // +Z half
                case 3 -> b.minZ < 0.5;   // -Z half
                default -> true;
            };
            if (inHalf) top = Math.max(top, b.maxY);
        }
        return top;
    }

    /** Vanilla's rule for a cell flowing water may fill (flowing water never fills a waterloggable block). */
    private static boolean waterOpen(BlockState state) {
        Block block = state.getBlock();
        if (block instanceof FluidFillable) return false;
        if (block instanceof DoorBlock || block instanceof AbstractSignBlock || state.isOf(Blocks.LADDER)
            || state.isOf(Blocks.SUGAR_CANE) || state.isOf(Blocks.BUBBLE_COLUMN) || state.isOf(Blocks.NETHER_PORTAL)
            || state.isOf(Blocks.END_PORTAL) || state.isOf(Blocks.END_GATEWAY) || state.isOf(Blocks.STRUCTURE_VOID)) {
            return false;
        }
        return !state.blocksMovement();
    }

    private static int[] centre(PhysicsGrid g) {
        return new int[]{Math.floorDiv(g.minX() + g.maxX(), 2), Math.floorDiv(g.minY() + g.maxY(), 2),
            Math.floorDiv(g.minZ() + g.maxZ(), 2)};
    }

    // ---- reporting -------------------------------------------------------------------------------------------

    private static void reportWalk(ServerCommandSource source, WalkCheck.Result r) {
        if (r.total() == 0) {
            send(source, BuildPaliCoreFabricMod.msg("msg.check.walk.none"));
            return;
        }
        send(source, BuildPaliCoreFabricMod.msg("msg.check.walk",
            "walk", percent(r.fraction(WalkCheck.Kind.WALK)), "jump", percent(r.fraction(WalkCheck.Kind.JUMP)),
            "blocked", percent(r.fraction(WalkCheck.Kind.BLOCKED)), "steps", String.valueOf(r.total())));
        if (r.jump() > 0) {
            WalkCheck.Step s = r.jumpSamples().get(0);
            send(source, BuildPaliCoreFabricMod.msg("msg.check.walk.jumps", "min", String.valueOf(r.jumpRange()[0]),
                "max", String.valueOf(r.jumpRange()[1]), "pos", pos(s.x(), s.y(), s.z())));
        }
        if (r.blocked() > 0) {
            WalkCheck.Step s = r.blockedSamples().get(0);
            send(source, BuildPaliCoreFabricMod.msg("msg.check.walk.blocked", "min", String.valueOf(r.blockedRange()[0]),
                "max", String.valueOf(r.blockedRange()[1]), "pos", pos(s.x(), s.y(), s.z())));
        }
    }

    private static void reportWater(ServerCommandSource source, WaterCheck.Result r, int[] start, Integer level) {
        String startPos = pos(start[0], start[1], start[2]);
        switch (r.status()) {
            case START_BLOCKED -> send(source, BuildPaliCoreFabricMod.msg("msg.check.water.start_blocked", "pos", startPos));
            case START_OUTSIDE -> send(source, BuildPaliCoreFabricMod.msg("msg.check.water.start_outside", "pos", startPos));
            case START_ABOVE_LEVEL -> send(source, BuildPaliCoreFabricMod.msg("msg.check.water.start_above",
                "pos", startPos, "level", String.valueOf(level)));
            case CHECKED -> {
                String prefix = level == null ? "msg.check.water." : "msg.check.water.bowl.";
                if (!r.leaks()) {
                    send(source, BuildPaliCoreFabricMod.msg(prefix + "holds", "filled", String.valueOf(r.filled()),
                        "level", String.valueOf(level)));
                } else {
                    List<int[]> o = r.openingSamples();
                    int[] at = o.isEmpty() ? r.exit() : o.get(0);
                    send(source, BuildPaliCoreFabricMod.msg(prefix + "leaks", "openings", String.valueOf(r.openings()),
                        "pos", pos(at[0], at[1], at[2]), "level", String.valueOf(level)));
                }
            }
        }
    }

    private static void reportGravity(ServerCommandSource source, GravityCheck.Result r) {
        if (r.total() == 0) {
            send(source, BuildPaliCoreFabricMod.msg("msg.check.gravity.none"));
            return;
        }
        int[] s = r.samples().get(0);
        send(source, BuildPaliCoreFabricMod.msg("msg.check.gravity", "direct", String.valueOf(r.direct()),
            "following", String.valueOf(r.following()), "pos", pos(s[0], s[1], s[2])));
    }

    private static void send(ServerCommandSource source, Text text) {
        source.sendFeedback(() -> text, false);
    }

    private static String percent(double fraction) {
        return String.valueOf(Math.round(fraction * 100));
    }

    private static String pos(int x, int y, int z) {
        return x + " " + y + " " + z;
    }
}
