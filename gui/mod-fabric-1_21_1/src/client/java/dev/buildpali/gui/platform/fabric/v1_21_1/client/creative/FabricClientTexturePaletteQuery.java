package dev.buildpali.gui.platform.fabric.v1_21_1.client.creative;

import dev.buildpali.api.world.TexturePaletteQuery;
import dev.buildpali.core.logic.texture.TextureSimilarity;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Fabric client implementation of {@link TexturePaletteQuery} connecting the agent directly
 * to the GUI module's live resource pack texture and gradient search system ({@link SimilarBlocks}, {@link GradientBuilder}).
 */
public class FabricClientTexturePaletteQuery implements TexturePaletteQuery {

    @Override
    public List<String> findSimilarBlocks(String blockId, String mode, int limit) {
        if (blockId == null || blockId.trim().isEmpty() || limit <= 0) {
            return Collections.emptyList();
        }

        Identifier id = Identifier.tryParse(blockId);
        if (id == null) {
            return Collections.emptyList();
        }

        Block block = Registries.BLOCK.get(id);
        if (block == null || block == Blocks.AIR) {
            return Collections.emptyList();
        }

        TextureSimilarity.Mode simMode = "texture".equalsIgnoreCase(mode)
                ? TextureSimilarity.Mode.TEXTURE
                : TextureSimilarity.Mode.LOOK;

        List<Block> similar = SimilarBlocks.of(block, simMode, limit);
        List<String> result = new ArrayList<>(similar.size());
        for (Block b : similar) {
            result.add(Registries.BLOCK.getId(b).toString());
        }
        return result;
    }

    @Override
    public List<String> generateGradient(String fromBlock, String toBlock, int steps) {
        if (fromBlock == null || toBlock == null) {
            return Collections.emptyList();
        }

        Identifier id1 = Identifier.tryParse(fromBlock);
        Identifier id2 = Identifier.tryParse(toBlock);
        if (id1 == null || id2 == null) {
            return Collections.emptyList();
        }

        Block b1 = Registries.BLOCK.get(id1);
        Block b2 = Registries.BLOCK.get(id2);
        if (b1 == null || b2 == null || b1 == Blocks.AIR || b2 == Blocks.AIR) {
            return Collections.emptyList();
        }

        GradientBuilder.GradientResult gradient = GradientBuilder.buildGradient(
                b1, b2, steps, null, GradientBuilder.Surface.WALL);

        List<String> result = new ArrayList<>(gradient.blocks.size());
        for (Block b : gradient.blocks) {
            result.add(Registries.BLOCK.getId(b).toString());
        }
        return result;
    }
}
