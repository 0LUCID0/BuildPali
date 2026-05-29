package dev.buildpali.gui.fabric;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;
import dev.buildpali.gui.GuiManager;

/**
 * Fabric event handler for BuildPali GUI.
 * Registers key bindings and handles client tick events.
 */
@Environment(EnvType.CLIENT)
public class GuiEventHandler {

    private static KeyBinding openGuiBinding;

    /**
     * Initialize key bindings and event handlers.
     */
    public static void initialize() {
        // Register key binding
        openGuiBinding = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.buildpali.open_gui",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_B,
                "key.categories.misc"
        ));

        // Register tick event
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            handleClientTick();
        });
    }

    private static void handleClientTick() {
        if (openGuiBinding.wasPressed()) {
            GuiManager.getInstance().toggleGui();
        }
    }
}

