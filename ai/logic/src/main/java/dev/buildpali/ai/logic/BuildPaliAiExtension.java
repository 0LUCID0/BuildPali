package dev.buildpali.ai.logic;

import dev.buildpali.api.spi.BuildPaliExtension;
import dev.buildpali.api.spi.CoreServices;

/**
 * Minimal AI logic extension placeholder.
 * Platform modules register actual commands; logic layer keeps metadata only.
 */
public class BuildPaliAiExtension implements BuildPaliExtension {

    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("buildpali-ai");

    private static final String MODULE_ID = "ai";
    private static final String DISPLAY_NAME = "BuildPali AI";
    private static final String VERSION = "0.2.0";

    @Override
    public String getModuleId() {
        return MODULE_ID;
    }

    @Override
    public String getDisplayName() {
        return DISPLAY_NAME;
    }

    @Override
    public String getVersion() {
        return VERSION;
    }

    @Override
    public void onEnable(CoreServices services) {
        // No-op: platform mods handle /bp ai registration.
        LOG.debug("AI logic extension enabled (no-op)");
    }

    @Override
    public void onDisable() {
        LOG.debug("AI logic extension disabled");
    }
}
