package dev.buildpali.ai.platform.fabric.v1_21_1.command.support;

import dev.buildpali.api.world.BlockRegistryQuery;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.SharedConstants;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Live Fabric implementation of {@link BlockRegistryQuery} querying actual runtime Minecraft
 * registries, active mods from FabricLoader, and player biome.
 */
public class FabricBlockRegistryQuery implements BlockRegistryQuery {

    private final String currentBiome;

    public FabricBlockRegistryQuery(String currentBiome) {
        this.currentBiome = currentBiome != null ? currentBiome : "minecraft:plains";
    }

    @Override
    public String getGameVersion() {
        try {
            return SharedConstants.getGameVersion().getName();
        } catch (Throwable t) {
            return "1.21.1";
        }
    }

    @Override
    public String getCurrentBiome() {
        return currentBiome;
    }

    @Override
    public List<String> getActiveMods() {
        try {
            List<String> mods = new ArrayList<>();
            for (net.fabricmc.loader.api.ModContainer modContainer : FabricLoader.getInstance().getAllMods()) {
                mods.add(modContainer.getMetadata().getId());
            }
            return mods;
        } catch (Throwable t) {
            return Collections.singletonList("minecraft");
        }
    }

    @Override
    public List<String> searchBlocks(String query, String modNamespace, String category) {
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        String ns = modNamespace == null ? "" : modNamespace.trim().toLowerCase(Locale.ROOT);
        String cat = category == null ? "" : category.trim().toLowerCase(Locale.ROOT);

        List<String> results = new ArrayList<>();
        for (Identifier id : Registries.BLOCK.getIds()) {
            if (!ns.isEmpty() && !id.getNamespace().equalsIgnoreCase(ns)) {
                continue;
            }
            String path = id.getPath().toLowerCase(Locale.ROOT);
            if (!cat.isEmpty() && !path.contains(cat)) {
                continue;
            }
            if (!q.isEmpty() && !path.contains(q) && !id.toString().contains(q)) {
                continue;
            }

            results.add(id.toString());
            if (results.size() >= 50) {
                break;
            }
        }
        return results;
    }
}
