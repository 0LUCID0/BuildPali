package dev.buildpali.io.platform.fabric.v1_21_1;

import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * BuildPali 3D I/O 모드 - Fabric 1.21.1 구현.
 *
 * <p>Schematic 파일 저장/로드 기능을 제공한다.</p>
 *
 * @author BuildPali
 * @since 0.2.0
 */
public class BuildPali3dioFabricMod implements ModInitializer {

    public static final String MOD_ID = "buildpali-3dio";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        LOGGER.debug("[BuildPali 3D I/O] Initializing...");

        // Register commands
        SchematicCommands.register();

        // Register help dynamically via reflection (no compile-time dependency on core:mod-fabric)
        registerHelpCategory();

        LOGGER.debug("[BuildPali 3D I/O] Loaded successfully!");
    }

    private void registerHelpCategory() {
        try {
            Class<?> hrClass = Class.forName("dev.buildpali.core.platform.fabric.v1_21_1.command.categories.HelpRegistry");
            Class<?> chClass = Class.forName("dev.buildpali.core.platform.fabric.v1_21_1.command.categories.HelpRegistry$CategoryHelp");
            Class<?> chBuilderClass = Class.forName("dev.buildpali.core.platform.fabric.v1_21_1.command.categories.HelpRegistry$CategoryHelp$Builder");

            // CategoryHelp.builder()
            Object catBuilder = chClass.getMethod("builder").invoke(null);
            // .desc()
            chBuilderClass.getMethod("desc", String.class).invoke(catBuilder, "help.category.schem.desc");
            // .example()
            chBuilderClass.getMethod("example", String[].class).invoke(catBuilder, (Object) new String[]{"/bp schem load <name>", "/bp schem save <name>"});

            // Add commands via .cmd(String name, String desc)
            String[][] cmds = {
                {"load <name>", "help.cmd.schem.load"},
                {"save <name>", "help.cmd.schem.save"},
                {"list", "help.cmd.schem.list"},
                {"delete <name>", "help.cmd.schem.delete"},
                {"verify start <file> [x y z]", "help.cmd.schem.verify.start"},
                {"verify stop", "help.cmd.schem.verify.stop"},
                {"verify status", "help.cmd.schem.verify.status"},
            };
            var cmdMethod = chBuilderClass.getMethod("cmd", String.class, String.class);
            for (String[] cmd : cmds) {
                cmdMethod.invoke(catBuilder, cmd[0], cmd[1]);
            }

            // .build()
            Object categoryHelp = chBuilderClass.getMethod("build").invoke(catBuilder);

            // HelpRegistry.registerCategory("schem", categoryHelp, true)
            hrClass.getMethod("registerCategory", String.class, chClass, boolean.class)
                .invoke(null, "schem", categoryHelp, true);

            LOGGER.debug("[BuildPali 3D I/O] Help category registered.");
        } catch (Throwable t) {
            LOGGER.debug("[BuildPali 3D I/O] Help registration skipped (core not available): {}", t.toString());
        }
    }
}
