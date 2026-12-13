package dev.buildpali.terrain.platform.fabric.v1_21_1;

import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * BuildPali Terrain 모드 - Fabric 1.21.1 구현.
 *
 * <p>지형 편집 브러시와 노이즈 생성기를 제공한다.</p>
 *
 * @author BuildPali
 * @since 0.2.0
 */
public class BuildPaliTerrainFabricMod implements ModInitializer {

    public static final String MOD_ID = "buildpali-terrain";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        LOGGER.debug("[BuildPali Terrain] Initializing...");

        // Register commands
        TerrainCommands.register();

        // Register help dynamically via reflection (no compile-time dependency on core:mod-fabric)
        registerHelpCategory();

        LOGGER.debug("[BuildPali Terrain] Loaded successfully!");
    }

    private void registerHelpCategory() {
        try {
            Class<?> hrClass = Class.forName("dev.buildpali.core.platform.fabric.v1_21_1.command.categories.HelpRegistry");
            Class<?> chClass = Class.forName("dev.buildpali.core.platform.fabric.v1_21_1.command.categories.HelpRegistry$CategoryHelp");
            Class<?> chBuilderClass = Class.forName("dev.buildpali.core.platform.fabric.v1_21_1.command.categories.HelpRegistry$CategoryHelp$Builder");

            // CategoryHelp.builder()
            Object catBuilder = chClass.getMethod("builder").invoke(null);
            chBuilderClass.getMethod("desc", String.class).invoke(catBuilder, "help.category.terrain.desc");
            chBuilderClass.getMethod("example", String[].class).invoke(catBuilder, (Object) new String[]{"/bp terrain brush smooth 5 0.5", "/bp terrain generate perlin 32"});

            // Add commands via .cmd(String name, String desc)
            String[][] cmds = {
                {"brush <type> [radius] [strength]", "help.cmd.terrain.brush"},
                {"generate <type> [radius] [seed] [at=x,y,z]", "help.cmd.terrain.generate"},
                {"apply [at=x,y,z]", "help.cmd.terrain.apply"},
            };
            var cmdMethod = chBuilderClass.getMethod("cmd", String.class, String.class);
            for (String[] cmd : cmds) {
                cmdMethod.invoke(catBuilder, cmd[0], cmd[1]);
            }

            Object categoryHelp = chBuilderClass.getMethod("build").invoke(catBuilder);

            hrClass.getMethod("registerCategory", String.class, chClass, boolean.class)
                .invoke(null, "terrain", categoryHelp, true);
            Object terrainFlow = hrClass.getMethod("flow", String.class).invoke(null, "terrain");
            terrainFlow.getClass().getMethod("related", String[].class)
                .invoke(terrainFlow, (Object) new String[]{"tool brush", "generate"});

            LOGGER.debug("[BuildPali Terrain] Help category registered.");
        } catch (Throwable t) {
            LOGGER.debug("[BuildPali Terrain] Help registration skipped (core not available): {}", t.toString());
        }
    }
}
