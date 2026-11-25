package dev.buildpali.gui.platform.fabric.v1_21_1.client.render;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.entity.EntityRenderDispatcher;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.InventoryClickHandler;

/**
 * 플레이어 마네킹 렌더러 - 인벤토리 시스템의 3D 시각화
 *
 * ============================================================
 * 중요: 마네킹은 인벤토리의 일부입니다!
 * ============================================================
 *
 * 마네킹과 인벤토리는 같은 데이터(player.getInventory())를 사용하는
 * 하나의 시스템입니다:
 *
 * - 데이터 소스: player.getInventory() (단일 진실 공급원)
 * - 마네킹: 방어구 슬롯(36-39)의 3D 렌더링 표현
 * - 인벤토리: 모든 슬롯(0-40)의 2D 그리드 표현
 * - 클릭 처리: 동일한 InventoryClickHandler 사용
 *
 * 슬롯 매핑:
 * - 슬롯 36 (발) → 마네킹 발 부분
 * - 슬롯 37 (다리) → 마네킹 다리 부분
 * - 슬롯 38 (가슴) → 마네킹 가슴 부분
 * - 슬롯 39 (머리) → 마네킹 머리 부분
 *
 * 상호작용:
 * - 마네킹 클릭 = 해당 슬롯 클릭
 * - 마네킹 드래그 = Yaw/Pitch 조절 (시각적 효과)
 * - 아이템 변경 = 즉시 마네킹에 반영
 */
@Environment(EnvType.CLIENT)
public class PlayerMannequinRenderer {
    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-gui-mannequin");
    private static final int SLOT_SIZE = 18;

    /**
     * 패널 내부에서 플레이어 마네킹 렌더링
     */
    public static void renderMannequin(DrawContext context, int x, int y, float scale,
                                      PlayerEntity player, float yaw, float pitch, MinecraftClient client) {
        if (client == null || client.getEntityRenderDispatcher() == null) {
            return;
        }

        try {
            // 현재 플레이어의 원래 값들 저장
            float originalYaw = player.getYaw();
            float originalPrevYaw = player.prevYaw;
            float originalBodyYaw = player.bodyYaw;
            float originalPitch = player.getPitch();
            float originalPrevPitch = player.prevPitch;

            // 행렬 저장
            context.getMatrices().push();

            // 렌더링 위치로 이동
            context.getMatrices().translate(x, y, 100);

            // GUI y축 반전 (마인크래프트 GUI 좌표계)
            context.getMatrices().scale(1.0f, -1.0f, 1.0f);

            // 스케일 적용
            context.getMatrices().scale(scale, scale, scale);

            // 엔티티 렌더러 가져오기
            EntityRenderDispatcher dispatcher = client.getEntityRenderDispatcher();

            // 마네킹 전용: yaw와 pitch 설정
            player.setYaw(yaw);
            player.prevYaw = yaw;
            player.bodyYaw = yaw;
            player.setHeadYaw(yaw); // 머리도 같은 방향으로 회전
            player.prevHeadYaw = yaw; // 이전 머리 회전 상태도 설정
            player.setPitch(pitch); // 고개 위아래 움직임 적용
            player.prevPitch = pitch;

            // 엔티티 렌더링 (밝은 조명으로 설정)
            int brightness = 15728880; // 최대 밝기
            dispatcher.render(player, 0, 0, 0, yaw, 1.0f, context.getMatrices(),
                client.getBufferBuilders().getEntityVertexConsumers(),
                brightness);

            // 원래 값들 복원
            player.setYaw(originalYaw);
            player.prevYaw = originalPrevYaw;
            player.bodyYaw = originalBodyYaw;
            player.setPitch(originalPitch);
            player.prevPitch = originalPrevPitch;

            // 행렬 복원
            context.getMatrices().pop();

            // 마네킹 근처에 방어구칸과 왼손칸, 삭제칸 렌더링
            renderArmorSlots(context, x, y, player, client.textRenderer);
        } catch (Exception e) {
            LOGGER.error("Failed to render player mannequin in panel", e);
        }
    }

    /**
     * 마네킹 근처에 방어구칸 렌더링
     */
    private static void renderArmorSlots(DrawContext context, int x, int y,
                                        PlayerEntity player, TextRenderer textRenderer) {
        // 오른쪽 방어구 4개 (세로 배치)
        int rightArmorX = x + 45;
        int armorStartY = y - 55;
        int focusedSlot = InventoryClickHandler.getFocusedSlot();

        for (int i = 0; i < 4; i++) {
            int slotIndex = 39 - i; // 39=헬멧, 38=가슴, 37=다리, 36=부츠
            int slotY = armorStartY + (i * (SLOT_SIZE + 3));
            ItemStack stack = player.getInventory().getStack(slotIndex);
            SlotRenderer.renderItemSlot(context, rightArmorX, slotY, stack, textRenderer);

            // 포커싱된 슬롯 하이라이트
            if (focusedSlot == slotIndex) {
                renderFocusedSlotHighlight(context, rightArmorX, slotY);
            }
        }

        // 왼쪽 왼손칸 (바지 위치)
        int leftOffhandX = x - 63;
        int offhandY = y - 25;
        ItemStack offhandStack = player.getInventory().getStack(40);
        SlotRenderer.renderItemSlot(context, leftOffhandX, offhandY, offhandStack, textRenderer);

        // 왼손 슬롯 포커싱 하이라이트
        if (focusedSlot == 40) {
            renderFocusedSlotHighlight(context, leftOffhandX, offhandY);
        }

        // 삭제칸 (마네킹 기준 아래 중앙)
        int deleteX = x - (SLOT_SIZE / 2);
        int deleteY = y + 15;
        SlotRenderer.renderDeleteSlot(context, deleteX, deleteY);
    }

    /**
     * 포커싱된 슬롯 하이라이트 (파란색 테두리)
     */
    private static void renderFocusedSlotHighlight(DrawContext context, int x, int y) {
        int accent = EditorStyle.get(EditorStyle.Token.ACCENT);
        context.fill(x, y, x + SLOT_SIZE, y + SLOT_SIZE, EditorStyle.withAlpha(accent, 0x55));

        context.fill(x - 2, y - 2, x + SLOT_SIZE + 2, y, accent);  // 상단
        context.fill(x - 2, y + SLOT_SIZE, x + SLOT_SIZE + 2, y + SLOT_SIZE + 2, accent);  // 하단
        context.fill(x - 2, y, x, y + SLOT_SIZE, accent);  // 좌측
        context.fill(x + SLOT_SIZE, y, x + SLOT_SIZE + 2, y + SLOT_SIZE, accent);  // 우측
    }
}
