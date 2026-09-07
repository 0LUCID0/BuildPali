package dev.buildpali.core.platform.fabric.v1_21_1.command.categories.clip;

import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.clipboard.ClipboardManager;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

import java.util.Map;

/**
 * Handles sharing clipboard content between players.
 */
public final class ShareClipboardHandler {
    private ShareClipboardHandler() {}

    /**
     * /bp clip share <target>
     * Copies the sender's active clipboard into the target player's clipboard.
     */
    public static int executeShare(CommandContext<ServerCommandSource> ctx, String targetName) {
        ServerPlayerEntity sender = ctx.getSource().getPlayer();
        if (sender == null) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.player_only"), false);
            return 0;
        }
        ClipboardManager cm = BuildPaliCoreFabricMod.getClipboardManager();
        if (cm == null || cm.isEmpty(sender.getUuidAsString())) {
            sender.sendMessage(Text.literal(
                "§c[BuildPali] §r공유할 클립보드가 비어있습니다."), false);
            return 0;
        }
        MinecraftServer server = ctx.getSource().getServer();
        if (server == null) return 0;
        ServerPlayerEntity target = server.getPlayerManager().getPlayer(targetName);
        if (target == null) {
            sender.sendMessage(Text.literal(
                "§c[BuildPali] §r플레이어 §e'" + targetName + "'§r 를 찾을 수 없습니다."), false);
            return 0;
        }
        if (target.getUuidAsString().equals(sender.getUuidAsString())) {
            sender.sendMessage(Text.literal(
                "§e[BuildPali] §r자기 자신에게는 공유할 수 없습니다."), false);
            return 0;
        }
        Map<BlockPos3i, String> data = cm.getClipboard(sender.getUuidAsString());
        BlockPos3i origin = cm.getOrigin(sender.getUuidAsString());
        if (data == null || origin == null) {
            sender.sendMessage(Text.literal(
                "§c[BuildPali] §r클립보드 읽기 실패."), false);
            return 0;
        }
        int count = cm.setClipboard(target.getUuidAsString(), data, origin);
        if (count < 0) {
            sender.sendMessage(Text.literal(
                "§c[BuildPali] §r클립보드 크기가 대상 플레이어 한도를 초과합니다."), false);
            return 0;
        }
        String senderName = sender.getName().getString();
        sender.sendMessage(Text.literal(
            "§a[BuildPali] §r§e" + targetName + "§r 에게 클립보드 공유 완료 (§b" + count + "§r 블록)."), false);
        target.sendMessage(Text.literal(
            "§a[BuildPali] §r§e" + senderName + "§r 이(가) 클립보드를 공유했습니다 (§b"
            + count + "§r 블록). §7/bp clip paste§r 로 붙여넣기."), false);
        return 1;
    }
}