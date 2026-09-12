package dev.buildpali.core.platform.fabric.v1_21_1.command.executor;

import dev.buildpali.api.clipboard.Clipboard;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.brush.BrushTool;
import dev.buildpali.core.logic.brush.SweepPath;
import dev.buildpali.core.logic.clipboard.transform.ClipboardTransform;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockImpl;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockStates;
import dev.buildpali.core.platform.fabric.v1_21_1.world.MinecraftStateTransformer;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * FastAsyncWorldEdit's sweep brush: your clipboard swept along a curve. Each click adds a
 * point; clicking the last one again lays copies of the clipboard along a smooth curve through
 * them, each turned to face along it: the clipboard's thinner horizontal side runs with the
 * curve, centred on it, its bottom layer on the curve. {@code copies} spreads that many
 * evenly; otherwise they come every half clipboard-thickness, so bends leave no gaps. Air in
 * the clipboard is left out; block states turn with the copy to the nearest quarter turn.
 */
public final class SweepBrush implements BrushTool {

    private final int copies;
    private final List<BlockPos3i> points = new ArrayList<>();
    private int size = 1;
    private Block material = new FabricBlockImpl("minecraft:air");

    /** @param copies how many copies, or 0 or less to fill the curve */
    public SweepBrush(int copies) {
        this.copies = copies;
    }

    @Override
    public String getBrushId() {
        return "sweep";
    }

    @Override
    public String getDisplayName() {
        return "Sweep (" + (copies > 0 ? copies + " copies" : "filled") + ")";
    }

    @Override
    public void apply(BrushContext context) {
        if (!(context instanceof SessionBrushContext ctx)) return;
        BlockPos3i t = ctx.getTargetPos();
        if (points.isEmpty() || !points.get(points.size() - 1).equals(t)) {
            points.add(t);
            ctx.sendMessage("§a[Sweep] Point " + points.size() + " — click the last point again to sweep your clipboard");
            return;
        }
        if (points.size() < 2) return;
        Clipboard clipboard = BuildPaliCoreFabricMod.getPlayerClipboard(ctx.player().getUuidAsString());
        if (clipboard == null || clipboard.getBlockCount() == 0) {
            ctx.sendMessage("§cYour clipboard is empty: copy something to sweep");
            return;
        }
        sweep(ctx, clipboard);
        points.clear();
    }

    private void sweep(SessionBrushContext ctx, Clipboard clipboard) {
        int[] lo = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE};
        int[] hi = {Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
        List<BlockPos3i> offsets = new ArrayList<>();
        List<Block> blocks = new ArrayList<>();
        clipboard.streamBlocks().forEach(e -> {
            BlockPos3i p = e.position();
            Block b = e.block();
            if (p == null || b == null || Block.isAirId(b.getId())) return;
            offsets.add(p);
            blocks.add(b);
            lo[0] = Math.min(lo[0], p.getX()); lo[1] = Math.min(lo[1], p.getY()); lo[2] = Math.min(lo[2], p.getZ());
            hi[0] = Math.max(hi[0], p.getX()); hi[1] = Math.max(hi[1], p.getY()); hi[2] = Math.max(hi[2], p.getZ());
        });
        if (offsets.isEmpty()) return;
        int spanX = hi[0] - lo[0] + 1, spanZ = hi[2] - lo[2] + 1;
        boolean alongX = spanX <= spanZ;   // the thinner side runs with the curve
        int thickness = alongX ? spanX : spanZ;
        double cx = (lo[0] + hi[0]) / 2.0, cz = (lo[2] + hi[2]) / 2.0;
        Map<String, Block> turned = new HashMap<>();
        for (double[] f : SweepPath.frames(points, copies, Math.max(1, thickness) / 2.0)) {
            // turn the clipboard so its running side points the curve's way
            double angle = f[3] - (alongX ? 0 : Math.PI / 2);
            double cos = Math.cos(angle), sin = Math.sin(angle);
            int quarter = Math.floorMod((int) Math.round(Math.toDegrees(angle) / 90.0), 4) * 90;
            for (int i = 0; i < offsets.size(); i++) {
                BlockPos3i o = offsets.get(i);
                double dx = o.getX() - cx, dz = o.getZ() - cz;
                BlockPos3i pos = BlockPos3i.of(
                    (int) Math.round(f[0] + dx * cos - dz * sin),
                    (int) Math.round(f[1]) + o.getY() - lo[1],
                    (int) Math.round(f[2] + dx * sin + dz * cos));
                if (!ctx.isWithinBounds(pos)) continue;
                ctx.setBlock(pos, quarter == 0 ? blocks.get(i) : turn(blocks.get(i), quarter, turned));
            }
        }
    }

    /** {@code block} turned clockwise (from above) by {@code degrees}, a quarter-turn multiple. */
    private static Block turn(Block block, int degrees, Map<String, Block> cache) {
        if (block.getProperties() == null || block.getProperties().isEmpty()) return block;
        Identifier id = Identifier.tryParse(block.getId());
        if (id == null || !Registries.BLOCK.containsId(id)) return block;
        String state = FabricBlockStates.toStateString(
            FabricBlockStates.withProperties(Registries.BLOCK.get(id).getDefaultState(), block.getProperties()));
        return cache.computeIfAbsent(state + "@" + degrees, k -> {
            String rotated = MinecraftStateTransformer.INSTANCE.rotate(state, ClipboardTransform.Rotation.fromDegrees(degrees));
            try {
                return ShapeBlockResolver.resolveBlock(rotated);
            } catch (RuntimeException e) {
                return block;
            }
        });
    }

    /** Forgets the points clicked so far. */
    public void clearPoints() {
        points.clear();
    }

    @Override
    public int getEstimatedBlockCount() {
        return 1000;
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
        SweepBrush copy = new SweepBrush(copies);
        copy.material = material;
        copy.setMask(getMask());
        return copy;
    }
}
