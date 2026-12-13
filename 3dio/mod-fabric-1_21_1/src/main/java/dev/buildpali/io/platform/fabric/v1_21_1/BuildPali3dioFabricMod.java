package dev.buildpali.io.platform.fabric.v1_21_1;

import dev.buildpali.api.clipboard.ClipboardFormats;
import dev.buildpali.io.platform.fabric.v1_21_1.format.LegacySchematicIO;
import dev.buildpali.io.platform.fabric.v1_21_1.format.LitematicIO;
import dev.buildpali.io.platform.fabric.v1_21_1.format.SpongeSchemIO;

import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * BuildPali 3D I/O 모드 - Fabric 1.21.1 구현.
 *
 * <p>Blueprint formats beyond core's own vanilla structure {@code .nbt}: WorldEdit's {@code .schem} (read and write),
 * MCEdit's {@code .schematic} and Litematica's {@code .litematic} (read), registered in
 * {@code api.clipboard.ClipboardFormats}; and {@code /bp schematic verify}.</p>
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

        // the formats core's blueprint library, browser and /bp schematic read (and .schem, written for WorldEdit)
        ClipboardFormats.register(new SpongeSchemIO());
        ClipboardFormats.register(new LegacySchematicIO());
        ClipboardFormats.register(new LitematicIO());

        // /bp schematic verify; core registers the rest of /bp schematic and its help
        SchematicCommands.register();

        LOGGER.debug("[BuildPali 3D I/O] Loaded successfully!");
    }

}
