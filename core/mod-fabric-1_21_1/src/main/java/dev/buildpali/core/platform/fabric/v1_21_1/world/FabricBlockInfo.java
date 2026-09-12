package dev.buildpali.core.platform.fabric.v1_21_1.world;

import dev.buildpali.core.logic.edit.PlatformBlockInfo;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The game's answers for mask and pattern syntax: registered blocks and block tags
 * (##wool), tag contents, which blocks stop movement (#solid), every state of a block
 * (*oak_log) and registered biomes ($plains, which needs the running server).
 */
public final class FabricBlockInfo implements PlatformBlockInfo {

    private static volatile MinecraftServer server;

    /** Set when the server starts (biomes are per-server); null when it stops. */
    public static void setServer(MinecraftServer s) {
        server = s;
    }

    private static Identifier id(String s) {
        return s == null ? null : Identifier.tryParse(PlatformBlockInfo.namespaced(s));
    }

    private static Block block(String blockId) {
        Identifier id = id(blockId);
        return id != null && Registries.BLOCK.containsId(id) ? Registries.BLOCK.get(id) : null;
    }

    private static TagKey<Block> tag(String tagId) {
        Identifier id = id(tagId);
        return id == null ? null : TagKey.of(RegistryKeys.BLOCK, id);
    }

    @Override
    public boolean blockExists(String blockId) {
        return block(blockId) != null;
    }

    @Override
    public boolean tagExists(String tagId) {
        TagKey<Block> t = tag(tagId);
        return t != null && Registries.BLOCK.getEntryList(t).isPresent();
    }

    @Override
    public boolean inTag(String blockId, String tagId) {
        Block b = block(blockId);
        TagKey<Block> t = tag(tagId);
        return b != null && t != null && b.getDefaultState().isIn(t);
    }

    @Override
    public List<String> tagBlocks(String tagId) {
        TagKey<Block> t = tag(tagId);
        List<String> out = new ArrayList<>();
        if (t == null) return out;
        Registries.BLOCK.getEntryList(t).ifPresent(list ->
            list.forEach(e -> out.add(Registries.BLOCK.getId(e.value()).toString())));
        return out;
    }

    @Override
    public boolean isSolid(String blockId) {
        Block b = block(blockId);
        return b != null && b.getDefaultState().blocksMovement();
    }

    @Override
    public List<Map<String, String>> allStates(String blockId) {
        Block b = block(blockId);
        List<Map<String, String>> out = new ArrayList<>();
        if (b == null) return out;
        for (BlockState st : b.getStateManager().getStates()) {
            out.add(FabricBlockStates.propertiesOf(st));
        }
        return out;
    }

    @Override
    public boolean biomeExists(String biomeId) {
        MinecraftServer s = server;
        Identifier id = id(biomeId);
        if (id == null) return false;
        if (s == null) return true;   // no server yet: can't tell, don't refuse
        return s.getRegistryManager().get(RegistryKeys.BIOME).containsId(id);
    }
}
