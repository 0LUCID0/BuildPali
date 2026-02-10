package dev.buildpali.gui.platform.fabric.v1_21_1.client;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.Item;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ToolItem;
import net.minecraft.item.ArmorItem;
import net.minecraft.item.SwordItem;
import net.minecraft.item.BowItem;
import net.minecraft.item.CrossbowItem;
import net.minecraft.item.TridentItem;
import net.minecraft.item.ShieldItem;
import net.minecraft.item.ShearsItem;
import net.minecraft.item.FlintAndSteelItem;
import net.minecraft.item.SpawnEggItem;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import net.minecraft.client.gui.screen.Screen;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Comparator;

/**
 * 패널 콘텐츠 렌더러 - 인벤토리 및 크리에이티브 렌더링
 *
 * ============================================================
 * 인벤토리 렌더링 (인벤토리 시스템의 2D 표현)
 * ============================================================
 *
 * renderInventoryContent():
 * - player.getInventory()의 2D 그리드 표현
 * - 핫바 (슬롯 0-8)
 * - 인벤토리 (슬롯 9-35)
 * - 방어구 (슬롯 36-39) - 마네킹과 동일 데이터
 * - 왼손 (슬롯 40)
 * - 삭제칸 (슬롯 41, 가상)
 *
 * 마네킹과의 관계:
 * - 방어구 슬롯(36-39)은 마네킹에도 3D로 표시됨
 * - 같은 데이터, 다른 시각화
 * - 클릭 처리는 동일한 InventoryClickHandler 사용
 *
 * ============================================================
 * 크리에이티브 렌더링
 * ============================================================
 *
 * renderCreativeInventory():
 * - 카테고리별 아이템 목록
 * - 체크박스 필터링
 * - 스크롤 지원
 */
@Environment(EnvType.CLIENT)
public class PanelContentRenderer {
    private static final int SLOT_SIZE = 18;
    private static final int CHECKBOX_SIZE = 10;
    private static final int CATEGORIES_PER_ROW = 3;

    // 스크롤 오프셋
    private static int creativeScrollOffset = 0;
    private static int creativeMaxScroll = 0;  // 최대 스크롤 범위
    private static int creativePanelHeight = 0;  // 패널 높이

    // 검색 기능
    private static String searchQuery = "";
    private static boolean isSearching = false;
    private static List<ItemStack> cachedSearchResults = new ArrayList<>();

    private enum CreativeCategory {
        BUILDING("건축") {
            @Override
            boolean matches(Item item) { return item instanceof BlockItem; }
        },
        REDSTONE("레드스톤") {
            @Override
            boolean matches(Item item) {
                return item == Items.REDSTONE || item == Items.REDSTONE_TORCH ||
                    item == Items.REDSTONE_LAMP || item == Items.REDSTONE_BLOCK ||
                    item == Items.REPEATER || item == Items.COMPARATOR ||
                    item == Items.DISPENSER || item == Items.DROPPER ||
                    item == Items.OBSERVER || item == Items.PISTON ||
                    item == Items.STICKY_PISTON || item == Items.LEVER;
            }
        },
        TRANSPORTATION("교통") {
            @Override
            boolean matches(Item item) {
                return item == Items.RAIL || item == Items.POWERED_RAIL ||
                    item == Items.DETECTOR_RAIL || item == Items.ACTIVATOR_RAIL ||
                    item == Items.MINECART || item == Items.CHEST_MINECART ||
                    item == Items.FURNACE_MINECART || item == Items.TNT_MINECART ||
                    item == Items.HOPPER_MINECART;
            }
        },
        TOOLS("도구") {
            @Override
            boolean matches(Item item) {
                return item instanceof ToolItem || item instanceof ShearsItem || item instanceof FlintAndSteelItem ||
                    item == Items.FISHING_ROD;
            }
        },
        COMBAT("전투") {
            @Override
            boolean matches(Item item) {
                return item instanceof SwordItem || item instanceof ArmorItem ||
                    item instanceof BowItem || item instanceof CrossbowItem ||
                    item instanceof TridentItem || item instanceof ShieldItem;
            }
        },
        FOOD("음식") {
            @Override
            boolean matches(Item item) {
                return item == Items.APPLE || item == Items.GOLDEN_APPLE ||
                    item == Items.ENCHANTED_GOLDEN_APPLE || item == Items.BREAD ||
                    item == Items.PORKCHOP || item == Items.COOKED_PORKCHOP ||
                    item == Items.BEEF || item == Items.COOKED_BEEF ||
                    item == Items.CHICKEN || item == Items.COOKED_CHICKEN ||
                    item == Items.SALMON || item == Items.COOKED_SALMON ||
                    item == Items.TROPICAL_FISH || item == Items.PUFFERFISH ||
                    item == Items.COOKIE || item == Items.MELON_SLICE ||
                    item == Items.CARROT || item == Items.POTATO ||
                    item == Items.BAKED_POTATO || item == Items.POISONOUS_POTATO;
            }
        },
        BREWING("양조") {
            @Override
            boolean matches(Item item) {
                return item == Items.BREWING_STAND || item == Items.CAULDRON ||
                    item == Items.POTION || item == Items.SPLASH_POTION ||
                    item == Items.LINGERING_POTION || item == Items.NETHER_WART ||
                    item == Items.GLOWSTONE_DUST;
            }
        },
        MISC("기타") {
            @Override
            boolean matches(Item item) {
                return item instanceof SpawnEggItem ||
                    item == Items.SADDLE || item == Items.NAME_TAG ||
                    item == Items.PAINTING || item == Items.ITEM_FRAME ||
                    item == Items.ARMOR_STAND || item == Items.LEAD;
            }
        };

        private final String label;
        CreativeCategory(String label) { this.label = label; }
        abstract boolean matches(Item item);
        String getLabel() { return label; }
    }

    private static final CreativeCategory[] CATEGORY_ORDER = CreativeCategory.values();
    private static final EnumMap<CreativeCategory, Boolean> CATEGORY_ENABLED = new EnumMap<>(CreativeCategory.class);
    private static List<ItemStack> cachedCreativeItems = List.of();
    private static long cachedCategoryMask = -1;

    static {
        for (CreativeCategory category : CATEGORY_ORDER) {
            CATEGORY_ENABLED.put(category, true);
        }
    }

    /**
     * 크리에이티브 인벤토리 렌더링
     */
    public static void renderCreativeInventory(DrawContext context, int startX, int startY, int panelWidth, TextRenderer textRenderer) {
        context.drawTextWithShadow(textRenderer, "§l크리에이티브 인벤토리", startX, startY, 0xFFFFFF);

        int categoryY = startY + 15;

        // 패널 너비에 따라 카테고리 너비 동적 계산
        // CATEGORIES_PER_ROW = 3이므로 각 카테고리가 차지할 너비
        int categorySpacing = (panelWidth - 10) / CATEGORIES_PER_ROW;  // 10은 좌우 패딩

        for (int i = 0; i < CATEGORY_ORDER.length; i++) {
            CreativeCategory category = CATEGORY_ORDER[i];
            int col = i % CATEGORIES_PER_ROW;
            int row = i / CATEGORIES_PER_ROW;
            // 동적 간격 사용
            int catX = startX + 5 + (col * categorySpacing);  // 좌측 패딩 5px
            int catY = categoryY + (row * 18);
            boolean checked = Boolean.TRUE.equals(CATEGORY_ENABLED.get(category));

            renderCheckbox(context, catX, catY, checked);
            context.drawTextWithShadow(textRenderer, category.getLabel(), catX + CHECKBOX_SIZE + 6, catY + 1, 0xFFFFFF);
        }

        // 검색 바
        int searchY = categoryY + 50;
        int searchBoxX = startX + 5;
        int searchBoxWidth = panelWidth - 15;  // 패널 너비에 맞춤
        int searchBoxHeight = 18;

        // 검색 박스 배경
        context.fill(searchBoxX, searchY, searchBoxX + searchBoxWidth, searchY + searchBoxHeight, 0xFF1E1E1E);
        context.fill(searchBoxX, searchY, searchBoxX + searchBoxWidth, searchY + 1, 0xFF4A9EFF);  // 상단 선

        // 검색 텍스트
        String displayText = isSearching && !searchQuery.isEmpty() ? searchQuery : "검색...";
        int textColor = isSearching && !searchQuery.isEmpty() ? 0xFFFFFFFF : 0xFF888888;
        context.drawTextWithShadow(textRenderer, displayText, searchBoxX + 5, searchY + 5, textColor);

        int gridY = searchY + searchBoxHeight + 10;
        context.drawTextWithShadow(textRenderer, "§l아이템 목록", startX, gridY, 0xFFFFFF);
        gridY += 15;

        // ...existing code...

        int slotsPerRow = 8;
        int maxRows = 6;
        int gridHeight = maxRows * (SLOT_SIZE + 2);

        MinecraftClient client = MinecraftClient.getInstance();

        if (client.world != null) {
            List<ItemStack> items = isSearching ? cachedSearchResults : getFilteredCreativeItems();

            // 최대 스크롤 계산
            int totalItems = items.size();
            int maxItems = slotsPerRow * maxRows;
            creativeMaxScroll = Math.max(0, (totalItems - maxItems + slotsPerRow - 1) / slotsPerRow * slotsPerRow);
            creativeScrollOffset = Math.min(creativeScrollOffset, creativeMaxScroll);

            for (int index = 0; index < maxItems; index++) {
                int actualIndex = index + creativeScrollOffset;
                int itemSlotX = startX + ((index % slotsPerRow) * (SLOT_SIZE + 2));
                int itemSlotY = gridY + ((index / slotsPerRow) * (SLOT_SIZE + 2));

                if (actualIndex < items.size()) {
                    SlotRenderer.renderItemSlot(context, itemSlotX, itemSlotY, items.get(actualIndex), textRenderer);
                } else {
                    SlotRenderer.renderEmptySlot(context, itemSlotX, itemSlotY);
                }
            }

            // 스크롤 가이드
            if (creativeMaxScroll > 0) {
                context.drawTextWithShadow(textRenderer, "▼", startX + searchBoxWidth - 15, gridY + gridHeight + 5, 0xFF888888);
            }
            if (creativeScrollOffset > 0) {
                context.drawTextWithShadow(textRenderer, "▲", startX + searchBoxWidth - 15, gridY - 15, 0xFF888888);
            }
        } else {
            for (int row = 0; row < maxRows; row++) {
                for (int col = 0; col < slotsPerRow; col++) {
                    int itemSlotX = startX + (col * (SLOT_SIZE + 2));
                    int itemSlotY = gridY + (row * (SLOT_SIZE + 2));
                    SlotRenderer.renderEmptySlot(context, itemSlotX, itemSlotY);
                }
            }
        }
    }

    public static boolean handleCreativeCategoryClick(double mouseX, double mouseY, int startX, int startY, int panelWidth, TextRenderer textRenderer) {
        int categoryY = startY + 15;

        // 패널 너비에 따라 카테고리 너비 동적 계산
        int categorySpacing = (panelWidth - 10) / CATEGORIES_PER_ROW;

        for (int i = 0; i < CATEGORY_ORDER.length; i++) {
            CreativeCategory category = CATEGORY_ORDER[i];
            int col = i % CATEGORIES_PER_ROW;
            int row = i / CATEGORIES_PER_ROW;
            int catX = startX + 5 + (col * categorySpacing);  // 동적 간격
            int catY = categoryY + (row * 18);
            int labelWidth = textRenderer.getWidth(category.getLabel());

            if (mouseX >= catX && mouseX <= catX + CHECKBOX_SIZE + 6 + labelWidth &&
                mouseY >= catY && mouseY <= catY + CHECKBOX_SIZE + 4) {
                boolean current = Boolean.TRUE.equals(CATEGORY_ENABLED.get(category));
                CATEGORY_ENABLED.put(category, !current);
                creativeScrollOffset = 0; // 카테고리 변경 시 스크롤 리셋
                return true;
            }
        }
        return false;
    }

    public static boolean handleCreativeItemClick(double mouseX, double mouseY, int startX, int startY, int button) {
        int categoryY = startY + 15;
        int gridY = categoryY + 50 + 15;
        int slotsPerRow = 8;
        int maxRows = 6;

        // 아이템 그리드 범위 확인
        if (mouseX < startX || mouseX >= startX + (slotsPerRow * (SLOT_SIZE + 2)) ||
            mouseY < gridY || mouseY >= gridY + (maxRows * (SLOT_SIZE + 2))) {
            return false;
        }

        int relativeX = (int)(mouseX - startX) / (SLOT_SIZE + 2);
        int relativeY = (int)(mouseY - gridY) / (SLOT_SIZE + 2);
        int gridIndex = relativeY * slotsPerRow + relativeX;
        int actualIndex = gridIndex + creativeScrollOffset;

        // 검색 결과 또는 필터된 아이템 사용
        List<ItemStack> items = isSearching ? cachedSearchResults : getFilteredCreativeItems();
        if (actualIndex >= items.size()) {
            return false;
        }

        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return false;

        ItemStack clickedItem = items.get(actualIndex).copy();
        clickedItem.setCount(clickedItem.getMaxCount());

        if (button == 0) {
            // 좌클릭: 최대 개수를 손에 들기
            clickedItem.setCount(clickedItem.getMaxCount());
            client.player.currentScreenHandler.setCursorStack(clickedItem);
            return true;
        } else if (button == 1) {
            // 우클릭: 1개만 손에 들기
            clickedItem.setCount(1);
            ItemStack cursorStack = client.player.currentScreenHandler.getCursorStack();
            if (cursorStack.isEmpty()) {
                client.player.currentScreenHandler.setCursorStack(clickedItem);
            } else if (ItemStack.areItemsAndComponentsEqual(cursorStack, clickedItem)) {
                if (cursorStack.getCount() < cursorStack.getMaxCount()) {
                    cursorStack.increment(1);
                }
            } else {
                // 다른 아이템이면 교환
                client.player.currentScreenHandler.setCursorStack(clickedItem);
            }
            return true;
        } else if (button == 2) {
            // 휠클릭: 바로 인벤토리에 추가
            for (int i = 0; i < 36; i++) {
                ItemStack slot = client.player.getInventory().getStack(i);
                if (slot.isEmpty()) {
                    ItemStack toAdd = clickedItem.copy();
                    toAdd.setCount(toAdd.getMaxCount());
                    client.player.getInventory().setStack(i, toAdd);
                    return true;
                } else if (ItemStack.areItemsAndComponentsEqual(slot, clickedItem)) {
                    int spaceLeft = slot.getMaxCount() - slot.getCount();
                    if (spaceLeft > 0) {
                        int toAdd = Math.min(spaceLeft, clickedItem.getMaxCount());
                        slot.increment(toAdd);
                        return true;
                    }
                }
            }
            return false;
        }        // 좌클릭 또는 우클릭: 커서에 들기
        ItemStack cursorStack = client.player.currentScreenHandler.getCursorStack();

        if (button == 0) {
            // 좌클릭: 최대 개수
            if (cursorStack.isEmpty()) {
                client.player.currentScreenHandler.setCursorStack(clickedItem);
            } else if (ItemStack.areItemsAndComponentsEqual(cursorStack, clickedItem)) {
                int canAdd = Math.min(clickedItem.getMaxCount(), cursorStack.getMaxCount() - cursorStack.getCount());
                cursorStack.increment(canAdd);
            } else {
                // 다른 아이템이면 교환
                ItemStack temp = cursorStack.copy();
                client.player.currentScreenHandler.setCursorStack(clickedItem);
                // 반환 처리는 마우스 릴리즈에서
            }
        } else if (button == 1) {
            // 우클릭: 1개
            clickedItem.setCount(1);
            if (cursorStack.isEmpty()) {
                client.player.currentScreenHandler.setCursorStack(clickedItem);
            } else if (ItemStack.areItemsAndComponentsEqual(cursorStack, clickedItem)) {
                if (cursorStack.getCount() < cursorStack.getMaxCount()) {
                    cursorStack.increment(1);
                }
            } else {
                // 다른 아이템이면 교환
                client.player.currentScreenHandler.setCursorStack(clickedItem);
            }
        }

        return true;
    }

    public static void handleCreativeScroll(double scrollDelta, int startX, int startY, int panelWidth, int panelHeight) {
        int categoryY = startY + 15;
        int gridY = categoryY + 50 + 15;  // 카테고리 영역 + 검색 박스
        int maxRows = 6;
        int slotsPerRow = 8;

        // 스크롤 영역 확인
        if (!(startX <= 0 && gridY <= panelHeight)) {
            return;
        }

        // 검색 결과 또는 필터된 아이템 사용
        List<ItemStack> items = isSearching ? cachedSearchResults : getFilteredCreativeItems();
        int totalRows = (items.size() + slotsPerRow - 1) / slotsPerRow;
        int maxScroll = Math.max(0, (totalRows - maxRows) * slotsPerRow);

        // 동적 maxScroll 업데이트
        creativeMaxScroll = maxScroll;

        // 한 번에 1줄씩 스크롤
        int scrollAmount = (int)(scrollDelta > 0 ? -slotsPerRow : slotsPerRow);
        creativeScrollOffset += scrollAmount;
        creativeScrollOffset = Math.max(0, Math.min(creativeScrollOffset, maxScroll));
    }

    private static void renderCheckbox(DrawContext context, int x, int y, boolean checked) {
        int borderColor = 0xFF000000;
        int fillColor = checked ? 0xFF2D7D46 : 0xFF3E3E3E;
        context.fill(x, y, x + CHECKBOX_SIZE, y + CHECKBOX_SIZE, borderColor);
        context.fill(x + 1, y + 1, x + CHECKBOX_SIZE - 1, y + CHECKBOX_SIZE - 1, fillColor);
        if (checked) {
            context.fill(x + 3, y + 5, x + 5, y + 7, 0xFFFFFFFF);
            context.fill(x + 5, y + 7, x + 9, y + 3, 0xFFFFFFFF);
        }
    }

    private static List<ItemStack> getFilteredCreativeItems() {
        long mask = computeCategoryMask();
        if (mask == cachedCategoryMask && !cachedCreativeItems.isEmpty()) {
            return cachedCreativeItems;
        }

        // 풀에서 임시 리스트 획득
        java.util.ArrayList<Identifier> ids = ObjectPoolManager.acquireArrayList();
        java.util.ArrayList<ItemStack> items = ObjectPoolManager.acquireArrayList();

        try {
            ids.addAll(Registries.ITEM.getIds());
            ids.sort(Comparator.comparing(Identifier::toString));

            for (Identifier id : ids) {
                Item item = Registries.ITEM.get(id);
                if (item == Items.AIR) continue;
                if (matchesSelectedCategory(item)) {
                    items.add(new ItemStack(item));
                }
            }

            // 결과를 새 리스트로 복사 (캐시용)
            cachedCreativeItems = new ArrayList<>(items);
            cachedCategoryMask = mask;
            return cachedCreativeItems;
        } finally {
            // 풀에 반환
            ObjectPoolManager.releaseArrayList(ids);
            ObjectPoolManager.releaseArrayList(items);
        }
    }

    private static long computeCategoryMask() {
        long mask = 0;
        for (int i = 0; i < CATEGORY_ORDER.length; i++) {
            if (Boolean.TRUE.equals(CATEGORY_ENABLED.get(CATEGORY_ORDER[i]))) {
                mask |= (1L << i);
            }
        }
        return mask;
    }

    private static boolean matchesSelectedCategory(Item item) {
        boolean anyEnabled = false;
        for (CreativeCategory category : CATEGORY_ORDER) {
            if (Boolean.TRUE.equals(CATEGORY_ENABLED.get(category))) {
                anyEnabled = true;
                if (category.matches(item)) {
                    return true;
                }
            }
        }
        return !anyEnabled;
    }

    /**
     * 인벤토리 컨텐츠 렌더링
     */
    public static void renderInventoryContent(DrawContext context, int startX, int startY, TextRenderer textRenderer) {
        MinecraftClient client = MinecraftClient.getInstance();

        int adjustedStartY = startY + 98;

        context.drawTextWithShadow(textRenderer, "§l핫바", startX, adjustedStartY, 0xFFFFFF);
        int hotbarY = adjustedStartY + 12;
        if (client.player != null) {
            int selectedSlot = client.player.getInventory().selectedSlot;

            for (int i = 0; i < 9; i++) {
                int slotX = startX + (i * (SLOT_SIZE + 4));
                ItemStack stack = client.player.getInventory().getStack(i);
                SlotRenderer.renderItemSlot(context, slotX, hotbarY, stack, textRenderer);
            }

            int selectedSlotX = startX + (selectedSlot * (SLOT_SIZE + 4));
            renderSelectedSlotHighlight(context, selectedSlotX, hotbarY);
        }

        int invY = hotbarY + SLOT_SIZE + 9;
        context.drawTextWithShadow(textRenderer, "§l인벤토리", startX, invY, 0xFFFFFF);
        int invContentY = invY + 12;

        if (client.player != null) {
            for (int row = 0; row < 3; row++) {
                for (int col = 0; col < 9; col++) {
                    int slotIndex = 9 + row * 9 + col;
                    int slotX = startX + (col * (SLOT_SIZE + 4));
                    int slotY = invContentY + (row * (SLOT_SIZE + 4));
                    ItemStack stack = client.player.getInventory().getStack(slotIndex);
                    SlotRenderer.renderItemSlot(context, slotX, slotY, stack, textRenderer);
                }
            }
        }
    }

    /**
     * 손 바꾸기 버튼 렌더링 (왼손 슬롯 바로 아래)
     */
    public static void renderHandSwapButton(DrawContext context, int offhandSlotX, int offhandSlotY) {
        // 왼손 슬롯 바로 아래에 손 바꾸기 버튼
        int buttonX = offhandSlotX + 2;
        int buttonY = offhandSlotY + SLOT_SIZE + 4;
        int buttonWidth = SLOT_SIZE - 4;
        int buttonHeight = 16;

        // 버튼 배경
        context.fill(buttonX, buttonY, buttonX + buttonWidth, buttonY + buttonHeight, 0xFF3E3E3E);
        context.fill(buttonX + 1, buttonY + 1, buttonX + buttonWidth - 1, buttonY + buttonHeight - 1, 0xFF1C1C1C);

        // 버튼 텍스트 (손 바꾸기 기호)
        context.drawTextWithShadow(net.minecraft.client.MinecraftClient.getInstance().textRenderer, "⇄",
            buttonX + buttonWidth / 2 - 3, buttonY + 4, 0xFFFFFF);
    }

    /**
     * 손 바꾸기 버튼 클릭 처리
     * @return 성공 여부
     */
    public static boolean handleHandSwapButtonClick(double mouseX, double mouseY, int offhandSlotX, int offhandSlotY) {
        // 손 바꾸기 버튼 위치
        int buttonX = offhandSlotX + 2;
        int buttonY = offhandSlotY + SLOT_SIZE + 4;
        int buttonWidth = SLOT_SIZE - 4;
        int buttonHeight = 16;

        // 버튼 범위 확인
        if (mouseX >= buttonX && mouseX < buttonX + buttonWidth &&
            mouseY >= buttonY && mouseY < buttonY + buttonHeight) {

            MinecraftClient client = MinecraftClient.getInstance();
            if (client.player != null) {
                // 손 바꾸기
                ItemStack mainHand = client.player.getMainHandStack();
                ItemStack offHand = client.player.getOffHandStack();

                client.player.setStackInHand(net.minecraft.util.Hand.MAIN_HAND, offHand.copy());
                client.player.setStackInHand(net.minecraft.util.Hand.OFF_HAND, mainHand.copy());

                return true;
            }
        }

        return false;
    }

    /**
     * 선택된 슬롯 강조 표시
     */
    private static void renderSelectedSlotHighlight(DrawContext context, int x, int y) {
        context.fill(x - 2, y - 3, x + SLOT_SIZE + 2, y - 1, 0xFFFFAA00);
        context.fill(x - 2, y + SLOT_SIZE + 1, x + SLOT_SIZE + 2, y + SLOT_SIZE + 3, 0xFFFFAA00);
        context.fill(x - 3, y - 1, x - 1, y + SLOT_SIZE + 1, 0xFFFFAA00);
        context.fill(x + SLOT_SIZE + 1, y - 1, x + SLOT_SIZE + 3, y + SLOT_SIZE + 1, 0xFFFFAA00);
    }

    /**
     * 검색 박스 클릭 처리
     */
    public static boolean handleCreativeSearchBoxClick(double mouseX, double mouseY, int startX, int categoryY, int panelWidth) {
        int searchY = categoryY + 50;
        int searchBoxX = startX + 5;
        int searchBoxWidth = panelWidth - 15;  // 패널 너비에 맞춤
        int searchBoxHeight = 18;

        if (mouseX >= searchBoxX && mouseX < searchBoxX + searchBoxWidth &&
            mouseY >= searchY && mouseY < searchY + searchBoxHeight) {
            isSearching = true;
            return true;
        }
        return false;
    }

    /**
     * 검색 입력 처리
     */
    public static void handleCreativeSearchInput(String character) {
        if (!isSearching) return;

        if (character.equals("\b")) {  // 백스페이스
            if (!searchQuery.isEmpty()) {
                searchQuery = searchQuery.substring(0, searchQuery.length() - 1);
            }
        } else if (character.length() == 1 && Character.isLetterOrDigit(character.charAt(0))) {
            searchQuery += character.toLowerCase();
        }

        // 검색 결과 업데이트
        updateSearchResults();
        creativeScrollOffset = 0;  // 검색 시 스크롤 리셋
    }

    /**
     * 검색 결과 업데이트
     */
    private static void updateSearchResults() {
        List<ItemStack> allItems = getFilteredCreativeItems();
        cachedSearchResults.clear();

        if (searchQuery.isEmpty()) {
            isSearching = false;
            return;
        }

        for (ItemStack item : allItems) {
            String itemName = item.getName().getString().toLowerCase();
            if (itemName.contains(searchQuery)) {
                cachedSearchResults.add(item.copy());
            }
        }
    }

    /**
     * 크리에이티브 스크롤 처리 (향상된 버전)
     */
    public static void handleCreativeScrollWithSearch(double vertical, int startX, int startY, int panelWidth, int panelHeight) {
        int slotsPerRow = 8;

        // 한 번에 1줄씩 스크롤 (8 = 1줄)
        int scrollAmount = (int)(vertical > 0 ? -slotsPerRow : slotsPerRow);
        creativeScrollOffset += scrollAmount;
        creativeScrollOffset = Math.max(0, Math.min(creativeMaxScroll, creativeScrollOffset));
    }

    /**
     * 검색 초기화
     */
    public static void clearCreativeSearch() {
        searchQuery = "";
        isSearching = false;
        cachedSearchResults.clear();
        creativeScrollOffset = 0;
    }
}

