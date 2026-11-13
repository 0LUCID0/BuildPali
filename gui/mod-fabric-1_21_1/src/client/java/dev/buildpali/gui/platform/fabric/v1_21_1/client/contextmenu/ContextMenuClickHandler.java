package dev.buildpali.gui.platform.fabric.v1_21_1.client.contextmenu;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.InventoryClickHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.contextmenu.ContextMenuRenderer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;
import dev.buildpali.api.object.VoxelObject;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.object.VoxelObjectExtractor;
import java.util.Collections;

/**
 * GUI 컨텍스트 메뉴 클릭 핸들러
 * 책임: 우클릭 컨텍스트 메뉴 클릭 처리
 */
public class ContextMenuClickHandler {

    /**
     * 컨텍스트 메뉴 클릭 처리
     *
     * @param mouseX 마우스 X 좌표
     * @param mouseY 마우스 Y 좌표
     * @param client 마인크래프트 클라이언트
     * @param onOpenProperties 속성 탭 열기 콜백
     * @return 클릭이 처리되었는지 여부
     */
    public static boolean handleContextMenuClick(double mouseX, double mouseY,
                                                 MinecraftClient client,
                                                 ItemStackSlotConsumer onOpenProperties) {
        if (!ContextMenuRenderer.isVisible()) {
            return false;
        }

        int menuItem = ContextMenuRenderer.getClickedMenuItem(mouseX, mouseY);
        if (menuItem != -1 && client != null && client.player != null) {
            int targetSlot = ContextMenuRenderer.getTargetSlot();
            switch (menuItem) {
                case 0: InventoryClickHandler.cutItem(client.player, targetSlot); break;
                case 1: InventoryClickHandler.copyItem(client.player, targetSlot); break;
                case 2: InventoryClickHandler.pasteItem(client.player, targetSlot); break;
                case 3: InventoryClickHandler.duplicateItem(client.player, targetSlot); break;
                case 4:
                    // 버리기 - 플레이어가 아이템을 땅에 버림
                    ItemStack itemToDrop = client.player.getInventory().getStack(targetSlot);
                    if (!itemToDrop.isEmpty()) {
                        // 슬롯을 비우고
                        client.player.getInventory().setStack(targetSlot, ItemStack.EMPTY);
                        // 아이템을 땅에 버림 (서버와 동기화됨)
                        client.player.dropStack(itemToDrop);
                    }
                    break;
                case 5:
                    // 제거 - 아이템을 인벤토리에서 삭제 (사라짐)
                    InventoryClickHandler.deleteItem(client.player, targetSlot);
                    break;
                case 6:
                    // 속성 - 속성 패널 열기
                    ItemStack itemToShow = client.player.getInventory().getStack(targetSlot);
                    if (onOpenProperties != null) {
                        onOpenProperties.accept(itemToShow, targetSlot);
                    }
                    break;

                case 7:
                    // VoxelObject로 추출 (선택 영역이 있을 때)
                    EditorState f = EditorState.get();
                    if (f.hasSelection && f.selectionPos1 != null && f.selectionPos2 != null) {
                        BlockPos3i p1 = new BlockPos3i(f.selectionPos1.getX(), f.selectionPos1.getY(), f.selectionPos1.getZ());
                        BlockPos3i p2 = new BlockPos3i(f.selectionPos2.getX(), f.selectionPos2.getY(), f.selectionPos2.getZ());
                        VoxelObject obj = VoxelObjectExtractor.extract("SelectionObject", Collections.emptyMap(), p1, p2);
                        f.setActiveVoxelObject(obj);
                    }
                    break;
            }
            ContextMenuRenderer.hide();
            return true;
        }
        ContextMenuRenderer.hide();
        return true;
    }

    @FunctionalInterface
    public interface ItemStackSlotConsumer {
        void accept(ItemStack stack, int slot);
    }
}


