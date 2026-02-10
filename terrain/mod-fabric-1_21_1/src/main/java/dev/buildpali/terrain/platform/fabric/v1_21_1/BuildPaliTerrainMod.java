package dev.buildpali.terrain.platform.fabric.v1_21_1;

import dev.buildpali.api.spi.BuildPaliExtension;
import dev.buildpali.api.spi.CoreServices;
import dev.buildpali.terrain.logic.brush.ErodeBrush;
import dev.buildpali.terrain.logic.brush.LowerBrush;
import dev.buildpali.terrain.logic.brush.RaiseBrush;
import dev.buildpali.terrain.logic.brush.SmoothBrush;
import dev.buildpali.terrain.logic.brush.TerrainBrushAdapter;
import dev.buildpali.api.command.model.CommandMeta;
import dev.buildpali.api.command.model.CommandSpec;
import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Collections;

/**
 * BuildPali Terrain 모듈 - Fabric 1.21.1 구현.
 */
public class BuildPaliTerrainMod implements ModInitializer, BuildPaliExtension {

    public static final String MOD_ID = "buildpali-terrain";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        LOGGER.info("BuildPali Terrain initializing...");
        LOGGER.info("BuildPali Terrain initialized - waiting for Core to load extension");
    }

    @Override
    public String getModuleId() {
        return "terrain";
    }

    @Override
    public String getDisplayName() {
        return "BuildPali Terrain";
    }

    @Override
    public String getVersion() {
        return "0.1.0";
    }

    @Override
    public void onEnable(CoreServices services) {
        LOGGER.info("BuildPali Terrain extension enabled!");

        registerBrushes(services);
        registerCommands(services);
    }

    @Override
    public void onDisable() {
        LOGGER.info("BuildPali Terrain extension disabled");
    }

    private void registerBrushes(CoreServices services) {
        // Wrap terrain brushes with TerrainBrushAdapter to satisfy API Brush SPI
        services.getBrushRegistry().register("smooth", new TerrainBrushAdapter(new SmoothBrush()));
        services.getBrushRegistry().register("erode", new TerrainBrushAdapter(new ErodeBrush()));
        services.getBrushRegistry().register("raise", new TerrainBrushAdapter(new RaiseBrush()));
        services.getBrushRegistry().register("lower", new TerrainBrushAdapter(new LowerBrush()));
        LOGGER.info("Terrain brushes registered successfully");
    }

    private void registerCommands(CoreServices services) {
        // Build and register CommandSpec objects per API
        CommandMeta smoothMeta = new CommandMeta("bp terrain smooth", Collections.emptyList(), "Smooth terrain", "", "/bp terrain smooth");
        CommandSpec smoothSpec = new CommandSpec(smoothMeta, Collections.emptyList(), Collections.emptyList());
        services.getCommandRegistry().register(smoothSpec, (dev.buildpali.api.command.model.CommandContext ctx) -> {
            // placeholder: call terrain smoothing directly or delegate to services
            return 1;
        });

        CommandMeta biomeMeta = new CommandMeta("bp biome set", Collections.emptyList(), "Set biome", "", "/bp biome set <biome>");
        CommandSpec biomeSpec = new CommandSpec(biomeMeta, Collections.emptyList(), Collections.emptyList());
        services.getCommandRegistry().register(biomeSpec, (dev.buildpali.api.command.model.CommandContext ctx) -> {
            // placeholder for setting biome - actual runtime platform should provide full implementation
            return 1;
        });

        CommandMeta treeMeta = new CommandMeta("bp gen tree", Collections.emptyList(), "Generate tree", "", "/bp gen tree");
        CommandSpec treeSpec = new CommandSpec(treeMeta, Collections.emptyList(), Collections.emptyList());
        services.getCommandRegistry().register(treeSpec, (dev.buildpali.api.command.model.CommandContext ctx) -> {
            // placeholder for tree generation
            return 1;
        });

        LOGGER.info("Terrain commands registered successfully");
    }
}
