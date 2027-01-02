package dev.buildpali.gui.platform.fabric.v1_21_1.client.render;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.clipboard.transform.ClipboardTransform;
import dev.buildpali.core.logic.clipboard.transform.PasteStamp;
import dev.buildpali.core.platform.fabric.v1_21_1.network.SelectionCustomPayloads.GhostPacketPayload;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockImpl;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockStates;
import dev.buildpali.core.platform.fabric.v1_21_1.world.MinecraftStateTransformer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ClipboardGhostStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import net.minecraft.block.Block;
import net.minecraft.client.MinecraftClient;
import net.minecraft.registry.Registries;
import net.minecraft.util.BlockMirror;
import net.minecraft.util.math.BlockPos;

import java.lang.ref.WeakReference;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Turns the sample in the full copy's bounds and uses its complete footprint when predicting a landing. */
public record PastePreview(BlockPos aim, BlockPos anchor, PasteStamp stamp, Map<BlockPos, Integer> blocks, Set<BlockPos> air) {
    private static Sample sample;
    private static PastePreview cached;
    private static long tick;
    private static WeakReference<Object> level = new WeakReference<>(null);

    /** The packet needs only this choice and the aim. It never depends on a successful render or terrain read. */
    public static PasteStamp nextStamp(EditorState state) {
        return new PasteStamp(state.stampGround, state.stampFillGap, state.stampRandomRotate,
            state.stampRandomFlip, state.stampSeed).dab(state.stampIndex);
    }

    /** Rebuilt on receipt or a change of stamp, never for cursor motion or terrain rechecks. */
    private record Sample(GhostPacketPayload source, PasteStamp stamp, Map<BlockPos, Integer> blocks,
                          Set<BlockPos> air, PasteStamp.Floor floor) {
        static Sample prepare(GhostPacketPayload source, PasteStamp stamp) {
            var blocks = new HashMap<BlockPos, Integer>();
            var air = new HashSet<BlockPos>();
            var box = source.box();
            if (box == null) return new Sample(source, stamp, blocks, air, null);
            var layout = new PasteStamp.Layout(box, stamp);
            PasteStamp.Floor floor = null;
            if (stamp.ground()) {
                if (source.whole()) floor = new PasteStamp.Floor();
                else if (source.heights() != null) floor = layout.floor(source.heights());
            }
            var rotation = MinecraftStateTransformer.toMinecraft(stamp.rotation());
            var flip = stamp.flip();
            for (var entry : source.blocks().entrySet()) {
                var original = entry.getKey();
                var q = layout.position(original.getX(), original.getY(), original.getZ());
                var pos = new BlockPos(q.getX(), q.getY(), q.getZ());
                var state = Block.getStateFromRawId(entry.getValue());
                if (state.isAir()) {
                    air.add(pos);
                    continue;
                }
                state = state.rotate(rotation);
                if (flip != null) state = state.mirror(flip == ClipboardTransform.FlipAxis.X
                    ? BlockMirror.FRONT_BACK : BlockMirror.LEFT_RIGHT);
                blocks.put(pos, Block.STATE_IDS.getRawId(state));
                if (floor != null && source.whole()) floor.include(q.getX(), q.getY(), q.getZ());
            }
            // Only a complete dense sample can distinguish implicit air from an unsent block.
            if (source.whole() && source.implicitAir() && box.columns() <= GhostRemovals.MAX_CHECKED / box.height) {
                for (int x = 0; x < box.width; x++)
                    for (int y = 0; y < box.height; y++)
                        for (int z = 0; z < box.depth; z++) {
                            var q = layout.position(box.min.getX() + x, box.min.getY() + y, box.min.getZ() + z);
                            var pos = new BlockPos(q.getX(), q.getY(), q.getZ());
                            if (!blocks.containsKey(pos)) air.add(pos);
                        }
            }
            if (floor != null) {
                var footprint = floor;
                air.removeIf(p -> !footprint.clears(p.getX(), p.getY(), p.getZ()));
            }
            return new Sample(source, stamp, blocks, air, floor);
        }
    }

    public static PastePreview at(EditorState state, BlockPos aim) {
        if (aim == null) return null;
        var stamp = nextStamp(state);
        var source = ClipboardGhostStore.snapshot();
        if (sample == null || source != sample.source || !stamp.equals(sample.stamp)) {
            sample = Sample.prepare(source, stamp);
            cached = null;
        }
        var world = MinecraftClient.getInstance().world;
        // With no complete footprint the server still drops the stamp, but the ghost stays at the aim.
        if (sample.floor == null || world == null) return new PastePreview(aim, aim, stamp, sample.blocks, sample.air);
        if (cached != null && world == level.get() && tick == world.getTime() && aim.equals(cached.aim)) return cached;
        var landing = sample.floor.land(BlockPos3i.of(aim.getX(), aim.getY(), aim.getZ()), (x, y, z) -> {
            var s = world.getBlockState(new BlockPos(x, y, z));
            return s.isAir() ? null : new FabricBlockImpl(Registries.BLOCK.getId(s.getBlock()).toString(),
                FabricBlockStates.propertiesOf(s));
        }, world.getBottomY(), world.getTopY() - 1, stamp.fillGap());
        if (landing == null) return null;
        BlockPos anchor = new BlockPos(aim.getX(), landing.corner().getY(), aim.getZ());
        Map<BlockPos, Integer> blocks = sample.blocks;
        if (!landing.supports().isEmpty()) {
            blocks = new HashMap<>(blocks);
            // A cliff under a large partial copy can otherwise allocate millions of preview cells.
            supports: for (var support : landing.supports()) {
                int raw = Block.STATE_IDS.getRawId(world.getBlockState(anchor.add(support.x(),
                    support.from() - 1 - anchor.getY(), support.z())));
                for (int y = support.from(); y < support.until(); y++) {
                    if (blocks.size() >= GhostRemovals.MAX_CHECKED) break supports;
                    blocks.put(new BlockPos(support.x(), y - anchor.getY(), support.z()), raw);
                }
            }
        }
        tick = world.getTime();
        if (cached != null && world == level.get() && aim.equals(cached.aim)
            && anchor.equals(cached.anchor) && blocks.equals(cached.blocks)) return cached;
        level = new WeakReference<>(world);
        return cached = new PastePreview(aim, anchor, stamp, blocks, sample.air);
    }
}
