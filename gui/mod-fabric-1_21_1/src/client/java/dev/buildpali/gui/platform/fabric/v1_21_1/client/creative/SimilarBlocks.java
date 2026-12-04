package dev.buildpali.gui.platform.fabric.v1_21_1.client.creative;

import dev.buildpali.core.logic.texture.FaceFeatures;
import dev.buildpali.core.logic.texture.TextureSimilarity;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlockFaceTable;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlockTextureColors;
import net.minecraft.block.Block;
import net.minecraft.util.math.Direction;

import java.util.ArrayList;
import java.util.List;

/**
 * Blocks like a given one, from the building blocks the candidate flags leave in, by their top faces
 * ({@link TextureSimilarity}): alike in look (colour and surface), or the same surface in other colours.
 */
public final class SimilarBlocks {

    private SimilarBlocks() {}

    /** The {@code count} blocks most like {@code block} by {@code mode}, nearest first ({@code block} itself left out). */
    public static List<Block> of(Block block, TextureSimilarity.Mode mode, int count) {
        List<Block> out = new ArrayList<>();
        FaceFeatures target = block == null ? null : BlockFaceTable.face(block.getDefaultState(), Direction.UP);
        if (target == null) return out;
        List<Block> pool = new ArrayList<>();
        List<FaceFeatures> faces = new ArrayList<>();
        int self = -1;
        for (Block b : BlockTextureColors.buildingBlocks()) {
            if (b != block && BlockCandidateFilter.excluded(b, BlockCandidateFilter.EXCLUDED)) continue;
            if (b == block) self = pool.size();
            pool.add(b);
            faces.add(BlockFaceTable.face(b.getDefaultState(), Direction.UP));
        }
        for (int i : TextureSimilarity.nearest(target, faces, count, mode, self)) out.add(pool.get(i));
        return out;
    }
}
