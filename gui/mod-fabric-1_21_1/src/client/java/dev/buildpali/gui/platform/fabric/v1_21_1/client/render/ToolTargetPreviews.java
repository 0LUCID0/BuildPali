package dev.buildpali.gui.platform.fabric.v1_21_1.client.render;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.ConnectedSelector;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ViewportRaycastManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.block.Block;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.registry.Registries;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.List;
import java.util.Objects;

/**
 * What the click tools take before the click, where they showed nothing:
 * <ul>
 *   <li>magic select: the blocks it would select (the same search the server runs, from the block aimed at), as one
 *       see-through body in the selection's colour;</li>
 *   <li>click replace: the blocks in the selection of the kind aimed at (all of them become the material), in the
 *       ghost colour;</li>
 *   <li>feature: the block it grows on (a feature comes out different each time, so no more than where).</li>
 * </ul>
 */
final class ToolTargetPreviews {

    /** Blocks a magic select preview follows at most (the select itself may take more). */
    static final int MAGIC_MAX = 20_000;
    /** Blocks of a selection click replace looks through at most. */
    static final int REPLACE_SCAN_MAX = 300_000;

    private static final GhostMesh REPLACE = GhostMesh.outlines();
    private static final GhostMesh FEATURE = GhostMesh.outlines();
    private static Object magicKey, replaceKey;
    private static dev.buildpali.api.region.Region magicRegion;
    private static final Object FEATURE_KEY = new Object();
    private static BlockPos replaceMin;

    private ToolTargetPreviews() {}

    static void render(MatrixStack matrices, Vec3d cam, EditorState st) {
        String tool = st.activeTool;
        if (!"magic_select".equals(tool) && !"click_replace".equals(tool) && !"feature_place".equals(tool)
            && !"structure_place".equals(tool) && !"object_scan".equals(tool)) return;
        BlockHitResult hit = ViewportRaycastManager.getCurrentHit();
        ClientWorld world = MinecraftClient.getInstance().world;
        if (hit == null || hit.getType() == HitResult.Type.MISS || world == null) return;
        BlockPos at = hit.getBlockPos();
        switch (tool) {
            case "magic_select" -> magic(matrices, cam, st, world, at);
            case "click_replace" -> replace(matrices, cam, st, world, at);
            case "structure_place" -> structure(matrices, cam, st, at.offset(hit.getSide()));
            case "object_scan" -> scan(matrices, cam, st, at);
            default -> {
                if (!FEATURE.builtFor(FEATURE_KEY))
                    FEATURE.buildOutlines(FEATURE_KEY, new BlockPos[]{ BlockPos.ORIGIN },
                        PreviewPalette.ghostR(), PreviewPalette.ghostG(), PreviewPalette.ghostB(), PreviewPalette.A_OUTLINE);
                FEATURE.draw(matrices, cam, at.offset(hit.getSide()));
            }
        }
    }

    private static int argb(float r, float g, float b, int alpha) {
        return (alpha << 24) | (Math.round(r * 255) << 16) | (Math.round(g * 255) << 8) | Math.round(b * 255);
    }

    private static final GhostMesh STRUCTURE = GhostMesh.outlines();
    private static Object structureKey;
    private static String structureAsked;

    /**
     * The structure tool (placing one, not painting): a box its size, centred on the face clicked and standing in the
     * block clicked, as the server sets one. The size comes from the server ("structure_size:id", once per structure);
     * a village or other jigsaw structure differs each time, so the box is the size of one like it.
     */
    private static void structure(MatrixStack matrices, Vec3d cam, EditorState st, BlockPos face) {
        String id = st.structureId;
        if (id == null || id.isBlank() || "left_brush".equals(st.activeTool)) return;
        String kind = "structure_size:" + id;
        if (!dev.buildpali.gui.platform.fabric.v1_21_1.client.state.RegistryIdStore.has(kind)) {
            if (!kind.equals(structureAsked)) {
                structureAsked = kind;
                dev.buildpali.gui.platform.fabric.v1_21_1.client.state.RegistryIdStore.request(kind);
            }
            return;
        }
        List<String> got = dev.buildpali.gui.platform.fabric.v1_21_1.client.state.RegistryIdStore.get(kind);
        if (got.isEmpty()) return;
        String[] s = got.get(0).trim().split(" ");
        if (s.length != 3) return;
        int w, h, d;
        try {
            w = Integer.parseInt(s[0]);
            h = Integer.parseInt(s[1]);
            d = Integer.parseInt(s[2]);
        } catch (NumberFormatException e) {
            return;
        }
        Object k = List.of(id, w, h, d);
        if (!Objects.equals(k, structureKey) || !STRUCTURE.builtFor(structureKey)) {
            structureKey = k;
            STRUCTURE.buildBox(structureKey, w, h, d, PreviewPalette.ghostR(), PreviewPalette.ghostG(), PreviewPalette.ghostB(),
                PreviewPalette.A_OUTLINE);
        }
        STRUCTURE.draw(matrices, cam, new BlockPos(face.getX() - w / 2, face.getY() - 1, face.getZ() - d / 2));
    }

    private static final GhostMesh SCAN = GhostMesh.outlines();
    private static Object scanKey;

    /** The object scan: the cube it looks in, round the block under the cursor (the radius each way). */
    private static void scan(MatrixStack matrices, Vec3d cam, EditorState st, BlockPos at) {
        int r = Math.clamp(st.objectScanRadius, 5, 50), side = 2 * r + 1;
        Object k = side;
        if (!Objects.equals(k, scanKey) || !SCAN.builtFor(scanKey)) {
            scanKey = k;
            SCAN.buildBox(scanKey, side, side, side, PreviewPalette.ghostR(), PreviewPalette.ghostG(), PreviewPalette.ghostB(),
                PreviewPalette.A_OUTLINE);
        }
        SCAN.draw(matrices, cam, at.add(-r, -r, -r));
    }

    private static void magic(MatrixStack matrices, Vec3d cam, EditorState st, ClientWorld world, BlockPos at) {
        Block seed = world.getBlockState(at).getBlock();
        int limit = Math.min(MAGIC_MAX, Math.clamp(st.magicLimitK, 1, 500) * 1000);
        String op = dev.buildpali.gui.platform.fabric.v1_21_1.client.input.SelectionModeResolver.resolveForCurrentInput(st);
        String words = st.magicWords();
        Object k = List.of(at, world.getBlockState(at), words, limit, op, String.valueOf(dev.buildpali.gui.platform.fabric.v1_21_1.client.state.SelectionShapeStore.regionKey()));
        if (!Objects.equals(k, magicKey)) {
            magicKey = k;
            BlockPos.Mutable m = new BlockPos.Mutable();
            // the same options, read the same way, as the server's (ConnectedSelector.parse): the preview is the selection
            ConnectedSelector.Options o = ConnectedSelector.parse(words, new ConnectedSelector.Options());
            o.maxBlocks = limit;
            o.id = p -> Registries.BLOCK.getId(world.getBlockState(m.set(p.getX(), p.getY(), p.getZ())).getBlock()).toString();
            o.state = p -> world.getBlockState(m.set(p.getX(), p.getY(), p.getZ())).toString();
            o.solid = p -> {
                BlockPos bp = new BlockPos(p.getX(), p.getY(), p.getZ());
                return !world.getBlockState(bp).getCollisionShape(world, bp).isEmpty();
            };
            ConnectedSelector.Result r = ConnectedSelector.select(BlockPos3i.of(at.getX(), at.getY(), at.getZ()), o);
            // what the click makes of the selection in the set mode on, by the server's rule, drawn as selections are
            magicRegion = r.positions.isEmpty() ? null : dev.buildpali.gui.platform.fabric.v1_21_1.client.state.SelectionShapeStore.combined(
                new dev.buildpali.api.region.BlockSetRegion(r.positions), op);
        }
        if (magicRegion == null) return;
        int argb = argb(PreviewPalette.selectionR(), PreviewPalette.selectionG(), PreviewPalette.selectionB(), 0x55);
        SelectionSkin.TOOL.draw(matrices, cam, magicRegion, magicKey, argb);
    }

    private static void replace(MatrixStack matrices, Vec3d cam, EditorState st, ClientWorld world, BlockPos at) {
        if (!st.hasSelection || st.selectionPos1 == null || st.selectionPos2 == null) return;
        BlockPos min = BlockPos.min(st.selectionPos1, st.selectionPos2), max = BlockPos.max(st.selectionPos1, st.selectionPos2);
        Block kind = world.getBlockState(at).getBlock();
        Object k = List.of(min, max, kind);
        if (!Objects.equals(k, replaceKey) || !REPLACE.builtFor(replaceKey)) {
            replaceKey = k;
            replaceMin = min;
            LongOpenHashSet cells = new LongOpenHashSet();
            long volume = (long) (max.getX() - min.getX() + 1) * (max.getY() - min.getY() + 1) * (max.getZ() - min.getZ() + 1);
            if (volume <= REPLACE_SCAN_MAX) {
                BlockPos.Mutable m = new BlockPos.Mutable();
                for (int x = min.getX(); x <= max.getX(); x++)
                    for (int y = min.getY(); y <= max.getY(); y++)
                        for (int z = min.getZ(); z <= max.getZ(); z++)
                            if (world.getBlockState(m.set(x, y, z)).isOf(kind)) cells.add(BlockPos.asLong(x - min.getX(), y - min.getY(), z - min.getZ()));
            }
            REPLACE.buildHull(replaceKey, cells, argb(PreviewPalette.ghostR(), PreviewPalette.ghostG(), PreviewPalette.ghostB(), 0x50));
        }
        REPLACE.draw(matrices, cam, replaceMin);
    }
}
