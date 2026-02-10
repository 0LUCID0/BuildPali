package dev.buildpali.ai.platform.fabric.v1_21_1;

import com.mojang.brigadier.CommandDispatcher;
import dev.buildpali.ai.platform.fabric.v1_21_1.ai.AiRuntime;
import dev.buildpali.ai.platform.fabric.v1_21_1.command.AiCommands;
import dev.buildpali.api.platform.PermissionUtil;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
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

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            var player = handler.getPlayer();
            var source = player.getCommandSource();
            if (!PermissionUtil.hasPermission(source, "buildpali.ai", 2)) {
                return;
            }
            String playerId = player.getUuidAsString();
            if (!aiRuntime.markJoinGuideShown(playerId)) {
                return;
            }
            server.execute(() -> AiCommands.sendJoinGuide(source));
        });
    }
}
