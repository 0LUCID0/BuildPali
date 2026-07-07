package dev.buildpali.gui.platform.fabric.v1_21_1.client.input;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ArmorItem;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 인벤토리 클릭 핸들러 - 통합 인벤토리 시스템 상호작용
 *
 * ============================================================
 * 중요: 인벤토리 + 마네킹 통합 처리
 * ============================================================
 *
 * 이 핸들러는 인벤토리와 마네킹의 모든 슬롯 클릭을 처리합니다.
 * 마네킹의 방어구 슬롯도 인벤토리의 일부이므로 동일하게 처리됩니다.
 *
 * 슬롯 매핑:
 * - 0-8: 핫바
 * - 9-35: 인벤토리
 * - 36: 발 (마네킹 표시)
 * - 37: 다리 (마네킹 표시)
 * - 38: 가슴 (마네킹 표시)
 * - 39: 머리 (마네킹 표시)
 * - 40: 왼손
 * - 41: 삭제칸 (가상 슬롯)
 *
 * 기능:
 * - handleSlotClick(): 모든 슬롯 클릭 (인벤토리 + 마네킹)
 * - handleQuickMove(): Shift+클릭 빠른 이동
 * - copyItem(), pasteItem(), cutItem(): 클립보드 기능
 * - handleCollectItems(): 더블클릭 아이템 모으기
 *
 * 데이터 소스:
 * - player.getInventory() (단일 진실 공급원)
 * - 마네킹 클릭 = 방어구 슬롯(36-39) 클릭
 * - 인벤토리 2D 그리드 = 모든 슬롯(0-40)
 */
@Environment(EnvType.CLIENT)
public class InventoryClickHandler {
    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-inventory");

    // 포커싱된 슬롯
    private static int focusedSlot = -1;
    private static ItemStack clipboard = ItemStack.EMPTY;

    public static int getFocusedSlot() {
        return focusedSlot;
    }

    public static void setFocusedSlot(int slot) {
        focusedSlot = slot;
        LOGGER.info("Focused slot: {}", slot);
    }

    public static void clearFocus() {
        focusedSlot = -1;
    }

    /**
     * 컨텍스트 메뉴 액션
     */
    public static void cutItem(PlayerEntity player, int slotIndex) {
        ItemStack slotStack = player.getInventory().getStack(slotIndex);
        if (!slotStack.isEmpty()) {
            clipboard = slotStack.copy();
            player.getInventory().setStack(slotIndex, ItemStack.EMPTY);
            LOGGER.info("Cut item: {} x{}", clipboard.getItem(), clipboard.getCount());
        }
    }

    public static void copyItem(PlayerEntity player, int slotIndex) {
        ItemStack slotStack = player.getInventory().getStack(slotIndex);
        if (!slotStack.isEmpty()) {
            clipboard = slotStack.copy();
            LOGGER.info("Copied item: {} x{}", clipboard.getItem(), clipboard.getCount());
        }
    }

    public static void pasteItem(PlayerEntity player, int slotIndex) {
        if (clipboard.isEmpty()) return;

        ItemStack clipboardCopy = clipboard.copy();
        int remainingItems = clipboardCopy.getCount();

        // 1. 대상 슬롯에 붙여넣기
        ItemStack targetStack = player.getInventory().getStack(slotIndex);
        if (targetStack.isEmpty()) {
            // 빈 슬롯: 최대한 많이 넣기
            int maxCount = clipboardCopy.getMaxCount();
            int toPlace = Math.min(remainingItems, maxCount);
            ItemStack stack = clipboard.copy();
            stack.setCount(toPlace);
            player.getInventory().setStack(slotIndex, stack);
            remainingItems -= toPlace;
            LOGGER.info("Pasted item to slot {}: {} x{}", slotIndex, clipboard.getItem(), toPlace);
        } else if (ItemStack.areItemsAndComponentsEqual(targetStack, clipboard)) {
            // 같은 아이템: 여유분만큼 추가
            int spaceLeft = targetStack.getMaxCount() - targetStack.getCount();
            int toAdd = Math.min(spaceLeft, remainingItems);
            targetStack.increment(toAdd);
            remainingItems -= toAdd;
            LOGGER.info("Added {} items to slot {}", toAdd, slotIndex);
        } else {
            // 다른 아이템이면 붙여넣기 불가
            LOGGER.info("Cannot paste: different item in slot {}", slotIndex);
            return;
        }

        // 2. 남은 아이템을 빈 슬롯이나 같은 아이템 슬롯에 배치
        for (int i = 0; i < 41 && remainingItems > 0; i++) {
            if (i == slotIndex) continue; // 이미 처리한 슬롯 스킵

            ItemStack slot = player.getInventory().getStack(i);

            if (slot.isEmpty()) {
                // 빈 슬롯: 최대한 많이 넣기
                int maxCount = clipboard.getMaxCount();
                int toPlace = Math.min(remainingItems, maxCount);
                ItemStack stack = clipboard.copy();
                stack.setCount(toPlace);
                player.getInventory().setStack(i, stack);
                remainingItems -= toPlace;
                LOGGER.info("Pasted overflow to slot {}: {} x{}", i, clipboard.getItem(), toPlace);
            } else if (ItemStack.areItemsAndComponentsEqual(slot, clipboard)) {
                // 같은 아이템 슬롯: 여유분만큼 추가
                int spaceLeft = slot.getMaxCount() - slot.getCount();
                if (spaceLeft > 0) {
                    int toAdd = Math.min(spaceLeft, remainingItems);
                    slot.increment(toAdd);
                    remainingItems -= toAdd;
                    LOGGER.info("Added {} items to slot {}", toAdd, i);
                }
            }
        }

        // 3. 남은 아이템이 있으면 버리기
        if (remainingItems > 0) {
            ItemStack dropped = clipboard.copy();
            dropped.setCount(remainingItems);
            player.dropItem(dropped, true);
            LOGGER.info("Dropped {} items (no space): {} x{}", remainingItems, clipboard.getItem(), remainingItems);
        } else {
            LOGGER.info("Successfully pasted all {} items", clipboard.getCount());
        }
    }

    public static void duplicateItem(PlayerEntity player, int slotIndex) {
        ItemStack slotStack = player.getInventory().getStack(slotIndex);
        if (slotStack.isEmpty()) return;

        // 빈 슬롯 찾아서 복제
        for (int i = 0; i < 41; i++) {
            if (i == slotIndex) continue;
            ItemStack targetSlot = player.getInventory().getStack(i);
            if (targetSlot.isEmpty()) {
                ItemStack duplicated = slotStack.copy();
                player.getInventory().setStack(i, duplicated);
                LOGGER.info("Duplicated item to slot {}: {} x{}", i, duplicated.getItem(), duplicated.getCount());
                return;
            }
        }
    }

    public static void deleteItem(PlayerEntity player, int slotIndex) {
        ItemStack slotStack = player.getInventory().getStack(slotIndex);
        if (!slotStack.isEmpty()) {
            LOGGER.info("Deleted item: {} x{}", slotStack.getItem(), slotStack.getCount());
            player.getInventory().setStack(slotIndex, ItemStack.EMPTY);
        }
    }

    public static ItemStack getClipboard() {
        return clipboard;
    }

    /**
     * 방어구 타입별 슬롯 매핑
     * 슬롯 36: 부팅 (FEET)
     * 슬롯 37: 레그 (LEGS)
     * 슬롯 38: 체스트 (CHEST)
     * 슬롯 39: 헬멧 (HEAD)
     * 슬롯 40: 왼손 (OFF_HAND)
     */
    private static int getArmorSlotForItem(ItemStack itemStack) {
        if (!(itemStack.getItem() instanceof ArmorItem)) {
            return -1;
        }

        ArmorItem armorItem = (ArmorItem) itemStack.getItem();
        switch (armorItem.getSlotType()) {
            case HEAD:
                return 39; // 헬멧
            case CHEST:
                return 38; // 체스트
            case LEGS:
                return 37; // 레그
            case FEET:
                return 36; // 부팅
            default:
                return -1;
        }
    }

    /**
     * Shift+클릭으로 빠른이동
     * 우선순위: 1. 방어구 입기 → 2. 빈 슬롯/병합 (슬롯 번호순)
     */
    public static void handleQuickMove(PlayerEntity player, int slotIndex) {
        ItemStack slotStack = player.getInventory().getStack(slotIndex);
        if (slotStack.isEmpty()) return;

        // 방어구는 최우선으로 입기 시도
        if (slotStack.getItem() instanceof ArmorItem) {
            if (moveToArmorSlots(player, slotIndex, slotStack)) {
                LOGGER.info("Quick moved armor to armor slot");
                return;
            }
        }

        // 방어구 입기 실패하면 다른 처리
        if (slotIndex < 9) {
            // 핫바 → 인벤토리로 이동
            if (!moveToInventoryWithMerge(player, slotIndex, slotStack)) {
                // 실패하면 왼손으로
                moveToOffhandSlot(player, slotIndex, slotStack);
            }
            LOGGER.info("Quick moved item from hotbar");
        } else if (slotIndex < 36) {
            // 인벤토리 → 핫바로 이동
            if (!moveToHotbarWithMerge(player, slotIndex, slotStack)) {
                // 실패하면 왼손으로
                moveToOffhandSlot(player, slotIndex, slotStack);
            }
            LOGGER.info("Quick moved item from inventory");
        } else {
            // 방어구 (슬롯 36-39) & 왼손 (슬롯 40) → 인벤토리로
            if (slotIndex >= 36 && slotIndex < 40) {
                // 방어구 슬롯 - 방어구만 인벤토리로 이동 가능
                if (slotStack.getItem() instanceof ArmorItem) {
                    moveToInventory(player, slotIndex, slotStack);
                    LOGGER.info("Quick moved armor to inventory");
                } else {
                    LOGGER.info("Cannot move non-armor item from armor slot {}", slotIndex);
                }
            } else if (slotIndex == 40) {
                // 왼손 슬롯 - 모든 아이템 인벤토리로 이동 가능
                moveToInventory(player, slotIndex, slotStack);
                LOGGER.info("Quick moved offhand item to inventory");
            }
        }
    }

    private static boolean moveToInventoryWithMerge(PlayerEntity player, int slotIndex, ItemStack slotStack) {
        // 우선: 같은 아이템과 병합
        int remaining = slotStack.getCount();
        for (int i = 9; i < 36 && remaining > 0; i++) {
            ItemStack invSlot = player.getInventory().getStack(i);
            if (ItemStack.areItemsAndComponentsEqual(invSlot, slotStack)) {
                int spaceLeft = invSlot.getMaxCount() - invSlot.getCount();
                if (spaceLeft > 0) {
                    int toMove = Math.min(spaceLeft, remaining);
                    invSlot.increment(toMove);
                    remaining -= toMove;
                }
            }
        }

        // 나중: 빈 슬롯에 아이템 배치
        for (int i = 9; i < 36 && remaining > 0; i++) {
            ItemStack invSlot = player.getInventory().getStack(i);
            if (invSlot.isEmpty()) {
                int toMove = Math.min(remaining, slotStack.getMaxCount());
                ItemStack moved = slotStack.copy();
                moved.setCount(toMove);
                player.getInventory().setStack(i, moved);
                remaining -= toMove;
            }
        }

        // 모두 배치되었으면 원본 슬롯 비우기
        if (remaining == 0) {
            player.getInventory().setStack(slotIndex, ItemStack.EMPTY);
            return true;
        }

        // 남은 아이템 업데이트
        slotStack.setCount(remaining);
        return false;
    }

    private static boolean moveToHotbarWithMerge(PlayerEntity player, int slotIndex, ItemStack slotStack) {
        // 우선: 같은 아이템과 병합
        int remaining = slotStack.getCount();
        for (int i = 0; i < 9 && remaining > 0; i++) {
            ItemStack hotbarSlot = player.getInventory().getStack(i);
            if (ItemStack.areItemsAndComponentsEqual(hotbarSlot, slotStack)) {
                int spaceLeft = hotbarSlot.getMaxCount() - hotbarSlot.getCount();
                if (spaceLeft > 0) {
                    int toMove = Math.min(spaceLeft, remaining);
                    hotbarSlot.increment(toMove);
                    remaining -= toMove;
                }
            }
        }

        // 나중: 빈 슬롯에 아이템 배치
        for (int i = 0; i < 9 && remaining > 0; i++) {
            ItemStack hotbarSlot = player.getInventory().getStack(i);
            if (hotbarSlot.isEmpty()) {
                int toMove = Math.min(remaining, slotStack.getMaxCount());
                ItemStack moved = slotStack.copy();
                moved.setCount(toMove);
                player.getInventory().setStack(i, moved);
                remaining -= toMove;
            }
        }

        // 모두 배치되었으면 원본 슬롯 비우기
        if (remaining == 0) {
            player.getInventory().setStack(slotIndex, ItemStack.EMPTY);
            return true;
        }

        // 남은 아이템 업데이트
        slotStack.setCount(remaining);
        return false;
    }

    private static boolean moveToArmorSlots(PlayerEntity player, int slotIndex, ItemStack slotStack) {
        // 방어구 타입 확인
        if (!(slotStack.getItem() instanceof ArmorItem)) {
            return false;
        }

        int armorSlot = getArmorSlotForItem(slotStack);
        if (armorSlot == -1) {
            return false;
        }

        // 해당 방어구 슬롯 확인
        ItemStack targetSlot = player.getInventory().getStack(armorSlot);

        // 같은 방어구가 이미 입혀있으면 벗어내기
        if (!targetSlot.isEmpty() && ItemStack.areItemsAndComponentsEqual(targetSlot, slotStack)) {
            // 현재 슬롯에 빈 공간이 있으면 교환
            if (slotStack.getCount() < slotStack.getMaxCount()) {
                ItemStack temp = targetSlot.copy();
                player.getInventory().setStack(armorSlot, slotStack.copy());
                player.getInventory().setStack(slotIndex, temp);
                LOGGER.info("Swapped {} in armor slot {}", slotStack.getItem(), armorSlot);
                return true;
            } else {
                // 현재 슬롯이 풀차있으면 인벤토리로 이동 시도
                moveToInventory(player, armorSlot, targetSlot);
                player.getInventory().setStack(armorSlot, slotStack.copy());
                player.getInventory().setStack(slotIndex, ItemStack.EMPTY);
                LOGGER.info("Unequipped {} from armor slot {}", targetSlot.getItem(), armorSlot);
                return true;
            }
        }

        // 슬롯이 비어있으면 입기
        if (targetSlot.isEmpty()) {
            player.getInventory().setStack(armorSlot, slotStack.copy());
            player.getInventory().setStack(slotIndex, ItemStack.EMPTY);
            LOGGER.info("Equipped {} to armor slot {}", slotStack.getItem(), armorSlot);
            return true;
        } else {
            // 다른 종류의 방어구가 입혀있으면 교환
            ItemStack temp = targetSlot.copy();
            player.getInventory().setStack(armorSlot, slotStack.copy());
            player.getInventory().setStack(slotIndex, temp);
            LOGGER.info("Swapped {} in armor slot {}", slotStack.getItem(), armorSlot);
            return true;
        }
    }

    private static void moveToOffhandSlot(PlayerEntity player, int slotIndex, ItemStack slotStack) {
        ItemStack offhandSlot = player.getInventory().getStack(40);
        if (offhandSlot.isEmpty()) {
            player.getInventory().setStack(40, slotStack.copy());
            player.getInventory().setStack(slotIndex, ItemStack.EMPTY);
            LOGGER.info("Moved {} to offhand slot", slotStack.getItem());
        } else if (ItemStack.areItemsAndComponentsEqual(offhandSlot, slotStack)) {
            int spaceLeft = offhandSlot.getMaxCount() - offhandSlot.getCount();
            if (spaceLeft > 0) {
                int toMove = Math.min(spaceLeft, slotStack.getCount());
                offhandSlot.increment(toMove);
                slotStack.decrement(toMove);
                if (slotStack.isEmpty()) {
                    player.getInventory().setStack(slotIndex, ItemStack.EMPTY);
                }
                LOGGER.info("Merged {} to offhand slot", slotStack.getItem());
            }
        }
    }

    private static void moveToInventory(PlayerEntity player, int slotIndex, ItemStack slotStack) {
        for (int i = 9; i < 36; i++) {
            ItemStack invSlot = player.getInventory().getStack(i);
            if (invSlot.isEmpty()) {
                player.getInventory().setStack(i, slotStack.copy());
                player.getInventory().setStack(slotIndex, ItemStack.EMPTY);
                return;
            }
        }
    }

    /**
     * 더블클릭으로 같은 아이템 모으기
     * 바닐라 마인크래프트 정확한 메커니즘:
     * sourceStack에 남은 공간이 있을 때만 다른 슬롯에서 모음
     * 차이가 나면 그 슬롯은 건너뛰고 계속 순회
     */
    public static void handleCollectItems(PlayerEntity player, int slotIndex) {
        ItemStack sourceStack = player.getInventory().getStack(slotIndex);
        if (sourceStack.isEmpty()) return;

        int maxCount = sourceStack.getMaxCount();

        // 전체 인벤토리에서 같은 아이템 찾기
        for (int i = 0; i < 41; i++) {
            if (i == slotIndex) continue;

            // 매번 최신 sourceStack을 다시 가져오기 (참조 갱신)
            sourceStack = player.getInventory().getStack(slotIndex);

            // 소스 스택이 이미 가득 찼으면 종료
            if (sourceStack.getCount() >= maxCount) {
                break;
            }

            ItemStack otherStack = player.getInventory().getStack(i);
            if (otherStack.isEmpty()) {
                // 빈 슬롯은 스킵
                continue;
            }

            if (!ItemStack.areItemsAndComponentsEqual(otherStack, sourceStack)) {
                // 다른 아이템이면 스킵
                continue;
            }

            // 같은 아이템이고 비어있지 않음
            // 소스에 남은 공간
            int spaceLeft = maxCount - sourceStack.getCount();
            if (spaceLeft <= 0) {
                // 더 이상 공간 없음, 루프 종료
                break;
            }

            // 다른 슬롯에서 옮길 수 있는 개수 (남은 공간만큼만)
            int toMove = Math.min(spaceLeft, otherStack.getCount());
            if (toMove > 0) {
                // 소스에 추가
                sourceStack.increment(toMove);

                // 다른 슬롯에서 제거
                otherStack.decrement(toMove);

                // 변경사항을 인벤토리에 반영
                player.getInventory().setStack(slotIndex, sourceStack);

                // otherStack도 반드시 setStack으로 저장해야 함
                if (otherStack.isEmpty()) {
                    player.getInventory().setStack(i, ItemStack.EMPTY);
                } else {
                    player.getInventory().setStack(i, otherStack);
                }

                // 중요: 이 슬롯에서 모았으면 계속 다음 슬롯 탐색
                // (spaceLeft가 남아있으면 계속, 없으면 위의 break로 종료)
            }
        }
    }

    /**
     * 커서의 아이템과 동일한 아이템들을 모으기 (더블클릭)
     *
     * 마인크래프트의 정확한 더블클릭 모으기 로직:
     * 1. 커서에 아이템이 있어야 함 (필수 조건)
     * 2. NBT 데이터가 완벽히 일치하는 아이템만 모음
     * 3. 최대 스택 한계까지만 모음
     * 4. 슬롯 ID 순서로 스캔 (0-40)
     */
    /**
     * 더블클릭 아이템 모으기 (커서 기준, 특정 슬롯 제외)
     * 마인크래프트 표준: 커서에 든 아이템과 같은 것을 인벤토리에서 모으기
     *
     * @param excludeSlot 제외할 슬롯 (더블클릭한 슬롯은 이미 커서로 옮겼으므로 제외)
     */
    public static void handleCollectItemsFromCursorExcept(PlayerEntity player, ItemStack cursorItem, int excludeSlot) {
        if (cursorItem.isEmpty()) {
            return; // 커서에 아이템이 없으면 작동 안 함
        }

        int maxCount = cursorItem.getMaxCount();

        // 슬롯 0부터 40까지 순서대로 스캔 (excludeSlot 제외)
        for (int i = 0; i < 41; i++) {
            // 더블클릭한 슬롯은 건너뜀 (이미 커서로 옮김)
            if (i == excludeSlot) {
                continue;
            }

            // 커서가 이미 가득 찼으면 종료
            if (cursorItem.getCount() >= maxCount) {
                break;
            }

            ItemStack slotStack = player.getInventory().getStack(i);
            if (slotStack.isEmpty()) {
                // 빈 슬롯은 스킵
                continue;
            }

            // NBT 데이터를 포함한 완벽한 일치 검사
            if (!ItemStack.areItemsAndComponentsEqual(slotStack, cursorItem)) {
                // 다른 아이템이면 스킵
                continue;
            }

            // 같은 아이템이고 비어있지 않음
            // 커서에 남은 공간
            int spaceLeft = maxCount - cursorItem.getCount();
            if (spaceLeft <= 0) {
                // 더 이상 공간 없음, 루프 종료
                break;
            }

            // 슬롯에서 옮길 수 있는 개수
            int toMove = Math.min(spaceLeft, slotStack.getCount());
            if (toMove > 0) {
                // 커서에 추가
                cursorItem.increment(toMove);

                // 슬롯에서 제거
                slotStack.decrement(toMove);

                // 변경사항을 인벤토리에 반영
                if (slotStack.isEmpty()) {
                    player.getInventory().setStack(i, ItemStack.EMPTY);
                } else {
                    player.getInventory().setStack(i, slotStack);
                }
            }
        }
    }

    /**
     * 같은 아이템을 가진 슬롯들을 병합 (모으기 완성)
     *
     * 예: [10, 64, 2, 2, 2, 2] 더블클릭 슬롯 0 → [64, 36, 비움, 비움, 비움, 비움]
     *
     * @param referenceItem 모을 아이템 (타입 확인용)
     * @param prioritySlot 우선적으로 채울 슬롯 (더블클릭한 슬롯)
     */
    public static void consolidateSameItems(PlayerEntity player, ItemStack referenceItem, int prioritySlot) {
        if (referenceItem.isEmpty()) return;

        int maxCount = referenceItem.getMaxCount();

        // 1단계: 우선 슬롯을 먼저 최대로 채우기
        if (prioritySlot >= 0 && prioritySlot < 41) {
            ItemStack priorityStack = player.getInventory().getStack(prioritySlot);

            if (!priorityStack.isEmpty() &&
                ItemStack.areItemsAndComponentsEqual(priorityStack, referenceItem) &&
                priorityStack.getCount() < maxCount) {

                // 우선 슬롯에 공간이 있으면 다른 슬롯에서 가져와서 채우기
                for (int sourceSlot = 0; sourceSlot < 41; sourceSlot++) {
                    if (sourceSlot == prioritySlot) continue;
                    if (priorityStack.getCount() >= maxCount) break;

                    ItemStack sourceStack = player.getInventory().getStack(sourceSlot);
                    if (sourceStack.isEmpty() ||
                        !ItemStack.areItemsAndComponentsEqual(sourceStack, referenceItem)) {
                        continue;
                    }

                    int spaceLeft = maxCount - priorityStack.getCount();
                    int toMove = Math.min(spaceLeft, sourceStack.getCount());

                    if (toMove > 0) {
                        priorityStack.increment(toMove);
                        sourceStack.decrement(toMove);

                        player.getInventory().setStack(prioritySlot, priorityStack);
                        if (sourceStack.isEmpty()) {
                            player.getInventory().setStack(sourceSlot, ItemStack.EMPTY);
                        } else {
                            player.getInventory().setStack(sourceSlot, sourceStack);
                        }
                    }
                }
            }
        }

        // 2단계: 나머지 슬롯들도 순서대로 병합 (우선 슬롯 제외)
        for (int targetSlot = 0; targetSlot < 41; targetSlot++) {
            if (targetSlot == prioritySlot) continue; // 우선 슬롯은 이미 처리됨

            ItemStack targetStack = player.getInventory().getStack(targetSlot);

            // 빈 슬롯이거나 다른 아이템이면 스킵
            if (targetStack.isEmpty() ||
                !ItemStack.areItemsAndComponentsEqual(targetStack, referenceItem)) {
                continue;
            }

            // 이미 가득 찬 슬롯은 스킵
            if (targetStack.getCount() >= maxCount) {
                continue;
            }

            // 이 슬롯에 공간이 있음 - 다른 슬롯에서 같은 아이템을 찾아서 병합
            for (int sourceSlot = targetSlot + 1; sourceSlot < 41; sourceSlot++) {
                if (sourceSlot == prioritySlot) continue; // 우선 슬롯은 건드리지 않음

                ItemStack sourceStack = player.getInventory().getStack(sourceSlot);

                // 같은 아이템인지 확인
                if (sourceStack.isEmpty() ||
                    !ItemStack.areItemsAndComponentsEqual(sourceStack, referenceItem)) {
                    continue;
                }

                // 병합 가능한 개수 계산
                int spaceLeft = maxCount - targetStack.getCount();
                if (spaceLeft <= 0) {
                    break; // 타겟 슬롯이 가득 참
                }

                int toMove = Math.min(spaceLeft, sourceStack.getCount());
                if (toMove > 0) {
                    // 타겟에 추가
                    targetStack.increment(toMove);

                    // 소스에서 제거
                    sourceStack.decrement(toMove);

                    // 변경사항 반영
                    player.getInventory().setStack(targetSlot, targetStack);
                    if (sourceStack.isEmpty()) {
                        player.getInventory().setStack(sourceSlot, ItemStack.EMPTY);
                    } else {
                        player.getInventory().setStack(sourceSlot, sourceStack);
                    }
                }
            }
        }

        LOGGER.info("Consolidated same items with priority slot {}: {}", prioritySlot, referenceItem.getItem());
    }

    /**
     * 더블클릭 아이템 모으기 (커서 기준)
     * @deprecated 대신 handleCollectItemsFromCursorExcept 사용 권장
     */
    @Deprecated
    public static void handleCollectItemsFromCursor(PlayerEntity player, ItemStack cursorItem) {
        if (cursorItem.isEmpty()) {
            return; // 커서에 아이템이 없으면 작동 안 함
        }

        int maxCount = cursorItem.getMaxCount();

        // 슬롯 0부터 40까지 순서대로 스캔
        for (int i = 0; i < 41; i++) {
            // 커서가 이미 가득 찼으면 종료
            if (cursorItem.getCount() >= maxCount) {
                break;
            }

            ItemStack slotStack = player.getInventory().getStack(i);
            if (slotStack.isEmpty()) {
                // 빈 슬롯은 스킵
                continue;
            }

            // NBT 데이터를 포함한 완벽한 일치 검사
            if (!ItemStack.areItemsAndComponentsEqual(slotStack, cursorItem)) {
                // 다른 아이템이면 스킵
                continue;
            }

            // 같은 아이템이고 비어있지 않음
            // 커서에 남은 공간
            int spaceLeft = maxCount - cursorItem.getCount();
            if (spaceLeft <= 0) {
                // 더 이상 공간 없음, 루프 종료
                break;
            }

            // 슬롯에서 옮길 수 있는 개수
            int toMove = Math.min(spaceLeft, slotStack.getCount());
            if (toMove > 0) {
                // 커서에 추가
                cursorItem.increment(toMove);

                // 슬롯에서 제거
                slotStack.decrement(toMove);

                // 변경사항을 인벤토리에 반영
                if (slotStack.isEmpty()) {
                    player.getInventory().setStack(i, ItemStack.EMPTY);
                }
            }
        }
    }

    /**
     * 인벤토리 슬롯 클릭 처리
     */
    public static void handleSlotClick(PlayerEntity player, int slotIndex, boolean isRightClick,
                                      ItemStack draggedStack, DraggedItemState dragState) {
        // 삭제 칸 클릭 (슬롯 인덱스 41)
        if (slotIndex == 41) {
            if (!dragState.isEmpty()) {
                ItemStack itemToDelete = dragState.getStack();
                LOGGER.info("Deleted dragged item: {} x{}", itemToDelete.getItem(), itemToDelete.getCount());
                dragState.clear();
            }
            return;
        }

        ItemStack slotStack = player.getInventory().getStack(slotIndex);

        if (isRightClick) {
            handleRightClick(player, slotIndex, slotStack, draggedStack, dragState);
        } else {
            handleLeftClick(player, slotIndex, slotStack, draggedStack, dragState);
        }
    }

    private static void handleRightClick(PlayerEntity player, int slotIndex, ItemStack slotStack,
                                        ItemStack draggedStack, DraggedItemState dragState) {
        if (draggedStack.isEmpty()) {
            // 드래그 중이 아니면 절반 집기
            if (!slotStack.isEmpty()) {
                int count = slotStack.getCount();
                int halfCount = (count + 1) / 2;
                dragState.set(slotStack.split(halfCount));
                LOGGER.info("Picked up half stack: {} x{}", draggedStack.getItem(), draggedStack.getCount());
            }
        } else {
            // 드래그 중이면 하나씩 놓기
            if (slotStack.isEmpty() || ItemStack.areItemsAndComponentsEqual(slotStack, draggedStack)) {
                if (slotStack.isEmpty()) {
                    player.getInventory().setStack(slotIndex, draggedStack.split(1));
                } else if (slotStack.getCount() < slotStack.getMaxCount()) {
                    slotStack.increment(1);
                    draggedStack.decrement(1);
                }
                if (draggedStack.isEmpty()) {
                    dragState.clear();
                    LOGGER.info("Finished placing items one by one");
                }
            }
        }
    }

    private static void handleLeftClick(PlayerEntity player, int slotIndex, ItemStack slotStack,
                                       ItemStack draggedStack, DraggedItemState dragState) {
        if (draggedStack.isEmpty()) {
            // 드래그 중이 아니면 슬롯 아이템 집기
            if (!slotStack.isEmpty()) {
                dragState.set(slotStack.copy());
                player.getInventory().setStack(slotIndex, ItemStack.EMPTY);
                LOGGER.info("Picked up item: {} x{}", draggedStack.getItem(), draggedStack.getCount());
            }
        } else {
            // 드래그 중이면 슬롯에 놓기
            if (slotStack.isEmpty()) {
                // 빈 슬롯에 놓기
                player.getInventory().setStack(slotIndex, draggedStack.copy());
                dragState.clear();
                LOGGER.info("Placed item in empty slot");
            } else if (ItemStack.areItemsAndComponentsEqual(slotStack, draggedStack)) {
                // 같은 아이템이면 스택 합치기
                int spaceLeft = slotStack.getMaxCount() - slotStack.getCount();
                int toMove = Math.min(spaceLeft, draggedStack.getCount());
                slotStack.increment(toMove);
                draggedStack.decrement(toMove);
                if (draggedStack.isEmpty()) {
                    dragState.clear();
                }
                LOGGER.info("Combined stacks, {} remaining", draggedStack.getCount());
            } else {
                // 다른 아이템이면 교환
                ItemStack temp = slotStack.copy();
                player.getInventory().setStack(slotIndex, draggedStack.copy());
                dragState.set(temp);
                LOGGER.info("Swapped items");
            }
        }
    }

    /**
     * 드래그된 아이템 상태를 관리하는 헬퍼 클래스
     */
    public static class DraggedItemState {
        private ItemStack stack = ItemStack.EMPTY;

        public ItemStack getStack() {
            return stack;
        }

        public void set(ItemStack newStack) {
            this.stack = newStack;
        }

        public void clear() {
            this.stack = ItemStack.EMPTY;
        }

        public boolean isEmpty() {
            return stack.isEmpty();
        }
    }
}

