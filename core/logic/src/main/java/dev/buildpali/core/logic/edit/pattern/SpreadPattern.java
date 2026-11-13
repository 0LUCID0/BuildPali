package dev.buildpali.core.logic.edit.pattern;

import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.edit.pattern.PatternContext;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.PlatformBlockInfo;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;

/**
 * FastAsyncWorldEdit's spread patterns: another pattern taken from a random place nearby.
 * <ul>
 *   <li>{@code #spread[pattern][d]} / {@code #spread[pattern][dx][dy][dz]} (also #randomoffset): up
 *       to that far each way ({@code #spread[#existing][1]} jumbles what is there);</li>
 *   <li>{@code #solidspread[..]}: the same, but only a solid block is taken — else the pattern here;</li>
 *   <li>{@code #surfacespread[pattern][moves]}: that many random steps along the surface first.</li>
 * </ul>
 */
public class SpreadPattern implements Pattern {

    public enum Mode { RANDOM, SOLID, SURFACE }

    private static final int[][] FACES = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};

    private final Pattern inner;
    private final Mode mode;
    private final int dx;
    private final int dy;
    private final int dz;

    /** For SURFACE, {@code dx} is the number of steps. */
    public SpreadPattern(Pattern inner, Mode mode, int dx, int dy, int dz) {
        this.inner = inner;
        this.mode = mode;
        this.dx = Math.max(0, dx);
        this.dy = Math.max(0, dy);
        this.dz = Math.max(0, dz);
    }

    @Override
    public String getId() {
        return "spread";
    }

    private Block innerAt(PatternContext ctx, BlockPos3i at) {
        Block seen = inner.readsCurrentBlock() && ctx != null && ctx.getWorld() != null ? ctx.getWorld().getBlock(at) : null;
        return inner.apply(ctx, at, seen);
    }

    private static boolean solid(String id) {
        return id != null && PlatformBlockInfo.get().isSolid(PlatformBlockInfo.namespaced(id));
    }

    private static boolean solidAt(WorldAccess w, BlockPos3i p) {
        Block b = w.getBlock(p);
        return b != null && solid(b.getId());
    }

    private static boolean surface(WorldAccess w, BlockPos3i p) {
        if (!solidAt(w, p)) return false;
        for (int[] f : FACES) {
            if (!solidAt(w, BlockPos3i.of(p.getX() + f[0], p.getY() + f[1], p.getZ() + f[2]))) return true;
        }
        return false;
    }

    @Override
    public Block apply(PatternContext ctx, BlockPos3i pos, Block currentBlock) {
        Random r = ctx != null && ctx.getRandom() != null ? ctx.getRandom() : ThreadLocalRandom.current();
        if (mode == Mode.SURFACE) {
            WorldAccess w = ctx == null ? null : ctx.getWorld();
            BlockPos3i cur = pos;
            List<BlockPos3i> next = new ArrayList<BlockPos3i>(6);
            for (int i = 0; w != null && i < dx; i++) {
                next.clear();
                for (int[] f : FACES) {
                    BlockPos3i n = BlockPos3i.of(cur.getX() + f[0], cur.getY() + f[1], cur.getZ() + f[2]);
                    if (surface(w, n)) next.add(n);
                }
                if (next.isEmpty()) break;
                cur = next.get(r.nextInt(next.size()));
            }
            return innerAt(ctx, cur);
        }
        BlockPos3i at = BlockPos3i.of(pos.getX() + r.nextInt(2 * dx + 1) - dx,
            pos.getY() + r.nextInt(2 * dy + 1) - dy, pos.getZ() + r.nextInt(2 * dz + 1) - dz);
        Block b = innerAt(ctx, at);
        if (mode == Mode.SOLID && (b == null || !solid(b.getId()))) return innerAt(ctx, pos);
        return b;
    }

    @Override
    public String toString() {
        return "#" + mode.name().toLowerCase(Locale.ROOT) + "spread[" + inner + "][" + dx + "][" + dy + "][" + dz + "]";
    }
}
