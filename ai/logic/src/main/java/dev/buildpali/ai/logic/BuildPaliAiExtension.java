package dev.buildpali.ai.logic;

import dev.buildpali.api.spi.BuildPaliExtension;
import dev.buildpali.api.spi.CoreServices;

/**
 * Minimal AI logic extension placeholder.
 * Platform modules register actual commands; logic layer keeps metadata only.
 */
public class BuildPaliAiExtension implements BuildPaliExtension {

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
        System.out.println("[BuildPali AI] Logic extension enabled (no-op).");
    }

    @Override
    public void onDisable() {
        System.out.println("[BuildPali AI] Logic extension disabled.");
    }
}
