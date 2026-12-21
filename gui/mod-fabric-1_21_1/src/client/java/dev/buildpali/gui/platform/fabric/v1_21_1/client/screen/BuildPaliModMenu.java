package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

/**
 * Gives BuildPali's Mod Menu entry a config button that opens the editor's settings, in or out of a world.
 */
public final class BuildPaliModMenu implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return BuildPaliSettingsScreen::new;
    }
}
