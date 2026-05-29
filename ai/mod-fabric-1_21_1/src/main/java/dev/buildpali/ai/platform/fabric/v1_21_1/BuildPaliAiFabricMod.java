package dev.buildpali.ai.platform.fabric.v1_21_1;

import dev.buildpali.ai.platform.fabric.v1_21_1.ai.AiRuntime;
import dev.buildpali.ai.platform.fabric.v1_21_1.command.AiCommands;
import dev.buildpali.ai.platform.fabric.v1_21_1.network.RedBridge;
import dev.buildpali.api.platform.PermissionUtil;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;

/**
 * Fabric entrypoint for BuildPali AI module (1.21.1).
 * Registers /bp ai commands separately from core mod.
 */
public class BuildPaliAiFabricMod implements ModInitializer {

    private static final String DIR_BUILDPALI = "buildpali";
    private static final String DIR_AI = "ai";
    private static final String DIR_PROMPTS = "prompts";
    private static final int RED_BRIDGE_SYNC_TICKS = 20;

    private static AiRuntime aiRuntime;
    private static RedBridge redBridge;

    public static AiRuntime getRuntime() {
        return aiRuntime;
    }

    @Override
    public void onInitialize() {
        aiRuntime = new AiRuntime(net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir());

        // 사용자 프롬프트 오버라이드 디렉토리: <gameDir>/buildpali/ai/prompts/
        try {
            java.nio.file.Path promptsDir = net.fabricmc.loader.api.FabricLoader.getInstance()
                    .getGameDir().resolve(DIR_BUILDPALI).resolve(DIR_AI).resolve(DIR_PROMPTS);
            java.nio.file.Files.createDirectories(promptsDir);
            dev.buildpali.ai.logic.pipeline.PromptLoader.setOverrideDir(promptsDir);
        } catch (Exception ignored) {
        }

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            AiCommands.register(dispatcher);
        });

        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            redBridge = new RedBridge(server);
            redBridge.connect();
        });

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (redBridge != null && server.getTicks() % RED_BRIDGE_SYNC_TICKS == 0) { // Sync every 1 second
                redBridge.sync();
            }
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
