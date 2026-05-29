package dev.buildpali.gui.platform.fabric.v1_21_1.client.render;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.pool.ObjectPoolManager;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.player.PlayerEntity;

/**
 * 플레이어 정보 렌더링
 * 책임: 플레이어 위치, 회전, 핫바 정보 표시
 */
public class PlayerInfoRenderer {

    /**
     * 핫바 슬롯 정보 렌더링
     */
    public static void renderHotbarInfo(DrawContext context, TextRenderer textRenderer,
                                       PlayerEntity player, int centerX, int infoY) {
        if (player == null) return;

        int hotbarSlot = player.getInventory().selectedSlot;
        context.drawTextWithShadow(textRenderer, "Hotbar: " + (hotbarSlot + 1),
                                  centerX + 10, infoY - 12, 0xFFFFFF);
    }

    /**
     * 플레이어 위치 렌더링
     */
    public static void renderPosition(DrawContext context, TextRenderer textRenderer,
                                     PlayerEntity player, int centerX, int infoY) {
        if (player == null) return;

        StringBuilder posBuilder = ObjectPoolManager.acquireStringBuilder();
        posBuilder.append("X:");
        appendOneDecimal(posBuilder, (float) player.getX());
        posBuilder.append(" Y:");
        appendOneDecimal(posBuilder, (float) player.getY());
        posBuilder.append(" Z:");
        appendOneDecimal(posBuilder, (float) player.getZ());
        String posText = posBuilder.toString();
        ObjectPoolManager.releaseStringBuilder(posBuilder);
        context.drawTextWithShadow(textRenderer, posText, centerX + 120, infoY, 0xFFFFFF);
    }

    /**
     * 플레이어 회전 정보 렌더링
     */
    public static void renderRotation(DrawContext context, TextRenderer textRenderer,
                                     PlayerEntity player, int centerX, int infoY) {
        if (player == null) return;

        StringBuilder rotBuilder = ObjectPoolManager.acquireStringBuilder();
        float yawValue = player.getYaw();
        // yaw를 -180~180 범위로 정규화
        yawValue = ((yawValue % 360) + 360) % 360;
        if (yawValue > 180) {
            yawValue -= 360;
        }
        rotBuilder.append("Yaw:");
        appendOneDecimal(rotBuilder, yawValue);
        rotBuilder.append("° Pitch:");
        appendOneDecimal(rotBuilder, player.getPitch());
        String rotText = rotBuilder.toString();
        ObjectPoolManager.releaseStringBuilder(rotBuilder);
        context.drawTextWithShadow(textRenderer, rotText, centerX + 320, infoY, 0xFFFFFF);
    }

    private static void appendOneDecimal(StringBuilder sb, float value) {
        int whole = (int) value;
        int frac = Math.abs((int) (value * 10) % 10);
        sb.append(whole).append('.').append(frac);
    }
}
