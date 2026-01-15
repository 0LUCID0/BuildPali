package dev.buildpali.ai.platform.fabric.v1_21_1;

import com.mojang.brigadier.CommandDispatcher;
import dev.buildpali.ai.platform.fabric.v1_21_1.ai.AiRuntime;
import dev.buildpali.ai.platform.fabric.v1_21_1.command.AiCommands;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.server.command.ServerCommandSource;

/**
 * Fabric entrypoint for BuildPali AI module (1.21.1).
 * Registers /bp ai commands separately from core mod.
 */
public class BuildPaliAiFabricMod implements ModInitializer {

    private static AiRuntime aiRuntime;

    public static AiRuntime getRuntime() {
        return aiRuntime;
    }

    @Override
    public void onInitialize() {
        aiRuntime = new AiRuntime(net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir());

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            AiCommands.register(dispatcher);
        });
    }
}
