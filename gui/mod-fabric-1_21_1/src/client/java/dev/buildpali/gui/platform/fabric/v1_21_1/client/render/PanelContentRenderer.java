package dev.buildpali.gui.platform.fabric.v1_21_1.client.render;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.pool.ObjectPoolManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIThemeManager;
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

    // GuiStateManager 참조 (마네킹 yaw/pitch 접근용)
    private static dev.buildpali.gui.platform.fabric.v1_21_1.client.state.GuiStateManager currentStateManager = null;

    /**
     * GuiStateManager 설정 (렌더링 전에 호출)
     */
    public static void setStateManager(dev.buildpali.gui.platform.fabric.v1_21_1.client.state.GuiStateManager stateManager) {
        currentStateManager = stateManager;
    }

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
        // 향상된 크리에이티브 탭 매니저 초기화 확인
        final dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.EnhancedCreativeTabManager enhancedTab =
            dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.EnhancedCreativeTabManager.getInstance();
        if (!enhancedTab.isInitialized()) {
            enhancedTab.initialize();
        }

        // ========== 향상된 기능 패널 렌더링 (오버레이) ==========
        if (propertyFilterPanelOpen) {
            renderPropertyFilterPanel(context, startX, startY, panelWidth, textRenderer, enhancedTab);
        }
        if (colorFilterPanelOpen) {
            renderColorFilterPanel(context, startX, startY, panelWidth, textRenderer);
        }
        if (customCollectionsPanelOpen) {
            renderCustomCollectionsPanel(context, startX, startY, panelWidth, textRenderer);
        }
        if (blockStateInspectorPanelOpen) {
            renderBlockStateInspectorPanel(context, startX, startY, panelWidth, textRenderer);
        }
        if (gradientBuilderPanelOpen) {
            renderGradientBuilderPanel(context, startX, startY, panelWidth, textRenderer);
        }
        if (shareCodecPanelOpen) {
            renderShareCodecPanel(context, startX, startY, panelWidth, textRenderer);
        }
        if (palettePresetPanelOpen) {
            renderPalettePresetPanel(context, startX, startY, panelWidth, textRenderer);
        }
        if (viewport3DPanelOpen) {
            renderViewport3DPanel(context, startX, startY, panelWidth, textRenderer, enhancedTab);
        }
        if (historyPanelOpen) {
            renderHistoryPanel(context, startX, startY, panelWidth, textRenderer, enhancedTab);
        }
        if (radialMenuPanelOpen) {
            renderRadialMenuPanel(context, startX, startY, panelWidth, textRenderer);
        }

        // 타이틀 + 활성 기능 표시
        final dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.EnhancedCreativeTabManager.FeatureStatus status =
            enhancedTab.getFeatureStatus();
        String title = String.format("§l크리에이티브 §7(%d/10 기능)", status.getActiveCount());
        context.drawTextWithShadow(textRenderer, title, startX, startY, 0xFFFFFF);

        int categoryY = startY + 15;

        // ========== 향상된 기능 버튼들 (10개 전체) ==========
        int buttonY = categoryY;
        int buttonX = startX + panelWidth - 160;  // 버튼 영역 확장

        // 상단 줄: 5개 버튼
        // 색상 필터 버튼 (기능 1)
        context.drawTextWithShadow(textRenderer, "§6🎨", buttonX, buttonY,
            status.colorFilter ? 0xFFFFAA00 : 0xFF888888);

        // 팔레트 프리셋 버튼 (기능 2) - 새로 추가!
        context.drawTextWithShadow(textRenderer, "§e💾", buttonX + 20, buttonY,
            status.palettePresets ? 0xFFFFDD00 : 0xFF888888);

        // 3D 뷰포트 버튼 (기능 3) - 새로 추가!
        context.drawTextWithShadow(textRenderer, "§d🔮", buttonX + 40, buttonY,
            status.viewport3D ? 0xFFDD00DD : 0xFF888888);

        // 그라데이션 빌더 버튼 (기능 4)
        context.drawTextWithShadow(textRenderer, "§e🌈", buttonX + 60, buttonY,
            status.gradientBuilder ? 0xFFFFAA00 : 0xFF888888);

        // 히스토리 타임머신 버튼 (기능 5) - 새로 추가!
        context.drawTextWithShadow(textRenderer, "§e⏱", buttonX + 80, buttonY,
            status.history ? 0xFFFFAA00 : 0xFF888888);

        buttonY += 15;  // 다음 줄로

        // 하단 줄: 5개 버튼
        // 속성 필터 버튼 (기능 6)
        context.drawTextWithShadow(textRenderer, "§a⚙", buttonX, buttonY,
            status.propertyFilter ? 0xFF00FF00 : 0xFF888888);

        // 방사형 메뉴 버튼 (기능 7) - 새로 추가!
        context.drawTextWithShadow(textRenderer, "§c⭕", buttonX + 20, buttonY,
            status.radialMenu ? 0xFFFF0000 : 0xFF888888);

        // 커스텀 컬렉션 버튼 (기능 8)
        context.drawTextWithShadow(textRenderer, "§b📁", buttonX + 40, buttonY,
            status.customCollections ? 0xFF00AAFF : 0xFF888888);

        // 공유 코덱 버튼 (기능 9)
        context.drawTextWithShadow(textRenderer, "§9📤", buttonX + 60, buttonY,
            status.shareCodec ? 0xFF0088FF : 0xFF888888);

        // NBT 에디터 버튼 (기능 10)
        context.drawTextWithShadow(textRenderer, "§d⚡", buttonX + 80, buttonY,
            status.stateInspector ? 0xFFFF00FF : 0xFF888888);

        categoryY += 30;  // 버튼 2줄 공간 확보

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
        int searchBoxWidth = panelWidth - 90;  // 오른쪽에 버튼 공간 확보
        int searchBoxHeight = 18;

        // 검색 박스 배경 (테마에 맞게)
        int searchBoxBg = UIThemeManager.getColor("surface");
        int searchBoxBorder = UIThemeManager.getColor("primary");
        context.fill(searchBoxX, searchY, searchBoxX + searchBoxWidth, searchY + searchBoxHeight, searchBoxBg);
        context.fill(searchBoxX, searchY, searchBoxX + searchBoxWidth, searchY + 1, searchBoxBorder);  // 상단 선

        // 검색 텍스트
        String displayText = isSearching && !searchQuery.isEmpty() ? searchQuery : "검색...";
        int textColor = isSearching && !searchQuery.isEmpty() ? UIThemeManager.getColor("text_primary") : UIThemeManager.getColor("text_tertiary");
        context.drawTextWithShadow(textRenderer, displayText, searchBoxX + 5, searchY + 5, textColor);

        // ========== 그라데이션 빌더 버튼 (기능 4) ==========
        int gradientBtnX = searchBoxX + searchBoxWidth + 5;
        String gradientLabel = "§e🌈";
        context.drawTextWithShadow(textRenderer, gradientLabel, gradientBtnX, searchY + 5,
            status.gradientBuilder ? 0xFFFFAA00 : 0xFF888888);

        // ========== 공유 코덱 버튼 (기능 9) ==========
        int shareBtnX = gradientBtnX + 20;
        String shareLabel = "§9📤";
        context.drawTextWithShadow(textRenderer, shareLabel, shareBtnX, searchY + 5,
            status.shareCodec ? 0xFF0088FF : 0xFF888888);

        int gridY = searchY + searchBoxHeight + 10;
        context.drawTextWithShadow(textRenderer, "§l아이템 목록", startX, gridY, 0xFFFFFF);
        gridY += 15;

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

            // ========== 향상된 기능 표시 영역 ==========
            int enhancedY = gridY + gridHeight + 20;

            // 히스토리 정보 (기능 5)
            java.util.List<net.minecraft.block.Block> history = enhancedTab.getHistoryManager().getRecentBlocks(5);
            if (!history.isEmpty()) {
                context.drawTextWithShadow(textRenderer, "§e최근 사용:", startX, enhancedY, 0xFFFFFF);
                int histX = startX + 5;
                for (int i = 0; i < Math.min(5, history.size()); i++) {
                    net.minecraft.item.ItemStack stack = new net.minecraft.item.ItemStack(history.get(i));
                    int slotX = histX + (i * 20);
                    SlotRenderer.renderItemSlot(context, slotX, enhancedY + 10, stack, textRenderer);
                }
                enhancedY += 35;
            }

            // 팔레트 프리셋 정보 (기능 2)
            java.util.List<dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.PalettePresetManager.PalettePreset> presets =
                dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.PalettePresetManager.getAllPresets();
            if (!presets.isEmpty()) {
                context.drawTextWithShadow(textRenderer,
                    String.format("§b프리셋: %d개", presets.size()), startX, enhancedY, 0xFFFFFF);
                enhancedY += 12;
            }

            // 커스텀 컬렉션 정보 (기능 8)
            java.util.Collection<dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.CustomCollectionManager.BlockCollection> collections =
                dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.CustomCollectionManager.getAllCollections();
            if (!collections.isEmpty()) {
                context.drawTextWithShadow(textRenderer,
                    String.format("§a컬렉션: %d개", collections.size()), startX, enhancedY, 0xFFFFFF);
                enhancedY += 12;
            }

            // 3D 뷰포트 상태 (기능 3)
            if (status.viewport3D) {
                context.drawTextWithShadow(textRenderer,
                    "§d3D 미리보기: 활성", startX, enhancedY, 0xFFFFFF);
                enhancedY += 12;
            }

            // 방사형 메뉴 상태 (기능 7)
            if (status.radialMenu) {
                context.drawTextWithShadow(textRenderer,
                    "§6방사형 메뉴: 우클릭 홀드", startX, enhancedY, 0xFF888888);
                enhancedY += 12;
            }

            // 색상/속성 필터 활성 시 표시 (기능 1, 6)
            if (enhancedTab.getPropertyFilter().getSettings().hasActiveFilters()) {
                context.drawTextWithShadow(textRenderer,
                    "§c필터 활성", startX, enhancedY, 0xFFFF0000);
                enhancedY += 12;
            }

            // NBT 인스펙터 상태 (기능 10)
            if (status.stateInspector) {
                context.drawTextWithShadow(textRenderer,
                    "§dNBT 에디터: Ctrl+클릭", startX, enhancedY, 0xFF888888);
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
        // ========== 향상된 기능 패널 클릭 처리 (최우선) ==========
        if (handleEnhancedPanelInteractions(mouseX, mouseY, startX, startY, panelWidth)) {
            return true;
        }

        int categoryY = startY + 15;

        // ========== 향상된 기능 버튼 클릭 처리 (10개 전체) ==========
        int buttonY = categoryY;
        int buttonX = startX + panelWidth - 160;
        int buttonSize = 15;

        final dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.EnhancedCreativeTabManager enhancedTab =
            dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.EnhancedCreativeTabManager.getInstance();

        // 상단 줄: 5개 버튼 (기능 1-5)
        // 색상 필터 (기능 1)
        if (mouseX >= buttonX && mouseX < buttonX + buttonSize &&
            mouseY >= buttonY && mouseY < buttonY + buttonSize) {
            toggleColorFilterPanel();
            return true;
        }

        // 팔레트 프리셋 (기능 2)
        if (mouseX >= buttonX + 20 && mouseX < buttonX + 20 + buttonSize &&
            mouseY >= buttonY && mouseY < buttonY + buttonSize) {
            togglePalettePresetPanel();
            return true;
        }

        // 3D 뷰포트 (기능 3)
        if (mouseX >= buttonX + 40 && mouseX < buttonX + 40 + buttonSize &&
            mouseY >= buttonY && mouseY < buttonY + buttonSize) {
            toggleViewport3DPanel();
            return true;
        }

        // 그라데이션 빌더 (기능 4)
        if (mouseX >= buttonX + 60 && mouseX < buttonX + 60 + buttonSize &&
            mouseY >= buttonY && mouseY < buttonY + buttonSize) {
            toggleGradientBuilderPanel();
            return true;
        }

        // 히스토리 타임머신 (기능 5)
        if (mouseX >= buttonX + 80 && mouseX < buttonX + 80 + buttonSize &&
            mouseY >= buttonY && mouseY < buttonY + buttonSize) {
            toggleHistoryPanel();
            return true;
        }

        buttonY += 15;  // 하단 줄로

        // 하단 줄: 5개 버튼 (기능 6-10)
        // 속성 필터 (기능 6)
        if (mouseX >= buttonX && mouseX < buttonX + buttonSize &&
            mouseY >= buttonY && mouseY < buttonY + buttonSize) {
            togglePropertyFilterPanel();
            return true;
        }

        // 방사형 메뉴 (기능 7)
        if (mouseX >= buttonX + 20 && mouseX < buttonX + 20 + buttonSize &&
            mouseY >= buttonY && mouseY < buttonY + buttonSize) {
            toggleRadialMenuPanel();
            return true;
        }

        // 커스텀 컬렉션 (기능 8)
        if (mouseX >= buttonX + 40 && mouseX < buttonX + 40 + buttonSize &&
            mouseY >= buttonY && mouseY < buttonY + buttonSize) {
            toggleCustomCollectionsPanel();
            return true;
        }

        // 공유 코덱 (기능 9)
        if (mouseX >= buttonX + 60 && mouseX < buttonX + 60 + buttonSize &&
            mouseY >= buttonY && mouseY < buttonY + buttonSize) {
            toggleShareCodecPanel();
            return true;
        }

        // NBT 에디터 (기능 10)
        if (mouseX >= buttonX + 80 && mouseX < buttonX + 80 + buttonSize &&
            mouseY >= buttonY && mouseY < buttonY + buttonSize) {
            toggleBlockStateInspectorPanel();
            return true;
        }

        categoryY += 30;  // 버튼 2줄 공간

        // ========== 카테고리 체크박스 클릭 처리 ==========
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

        // ========== 검색 바 클릭 처리 ==========
        int searchY = categoryY + 50;
        int searchBoxX = startX + 5;
        int searchBoxWidth = panelWidth - 90;
        int searchBoxHeight = 18;

        if (mouseX >= searchBoxX && mouseX < searchBoxX + searchBoxWidth &&
            mouseY >= searchY && mouseY < searchY + searchBoxHeight) {
            isSearching = true;
            return true;
        }

        // ========== 그라데이션 빌더 버튼 (기능 4) ==========
        int gradientBtnX = searchBoxX + searchBoxWidth + 5;
        if (mouseX >= gradientBtnX && mouseX < gradientBtnX + 15 &&
            mouseY >= searchY + 5 && mouseY < searchY + 5 + 15) {
            toggleGradientBuilderPanel();
            return true;
        }

        // ========== 공유 코덱 버튼 (기능 9) ==========
        int shareBtnX = gradientBtnX + 20;
        if (mouseX >= shareBtnX && mouseX < shareBtnX + 15 &&
            mouseY >= searchY + 5 && mouseY < searchY + 5 + 15) {
            toggleShareCodecPanel();
            return true;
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
        }

        return false;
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
        int scrollAmount = scrollDelta > 0 ? -slotsPerRow : slotsPerRow;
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

        // 렌더링 시작 X 좌표 (클릭 처리와 동일하게 +10)
        int contentX = startX + 10;

        context.drawTextWithShadow(textRenderer, "§l핫바", contentX, adjustedStartY, 0xFFFFFF);
        int hotbarY = adjustedStartY + 12;

        if (client.player != null) {
            int selectedSlot = client.player.getInventory().selectedSlot;
            int focusedSlot = dev.buildpali.gui.platform.fabric.v1_21_1.client.input.InventoryClickHandler.getFocusedSlot();

            for (int i = 0; i < 9; i++) {
                int slotX = contentX + (i * (SLOT_SIZE + 2));
                ItemStack stack = client.player.getInventory().getStack(i);
                SlotRenderer.renderItemSlot(context, slotX, hotbarY, stack, textRenderer);

                // 포커싱된 슬롯 하이라이트 (인벤토리 위치 기준)
                if (focusedSlot == i) {
                    renderFocusedSlotHighlight(context, slotX, hotbarY);
                }
            }

            int selectedSlotX = contentX + (selectedSlot * (SLOT_SIZE + 2));
            renderSelectedSlotHighlight(context, selectedSlotX, hotbarY);
        }

        int invY = hotbarY + SLOT_SIZE + 9;
        context.drawTextWithShadow(textRenderer, "§l인벤토리", contentX, invY, 0xFFFFFF);
        int invContentY = invY + 12;  // 렌더링 위치는 원래대로


        if (client.player != null) {
            int focusedSlot = dev.buildpali.gui.platform.fabric.v1_21_1.client.input.InventoryClickHandler.getFocusedSlot();

            for (int row = 0; row < 3; row++) {
                for (int col = 0; col < 9; col++) {
                    int slotIndex = 9 + row * 9 + col;
                    int slotX = contentX + (col * (SLOT_SIZE + 2));
                    int slotY = invContentY + (row * (SLOT_SIZE + 2));
                    ItemStack stack = client.player.getInventory().getStack(slotIndex);
                    SlotRenderer.renderItemSlot(context, slotX, slotY, stack, textRenderer);

                    // 포커싱된 슬롯 하이라이트 (인벤토리 위치 기준)
                    if (focusedSlot == slotIndex) {
                        renderFocusedSlotHighlight(context, slotX, slotY);
                    }
                }
            }
        }

        // 마네킹 렌더링 - currentStateManager의 yaw와 pitch 사용
        if (client.player != null) {
            int inventoryStartX = contentX;
            int hotbarCenterX = inventoryStartX + (4 * (SLOT_SIZE + 2)) + SLOT_SIZE / 2;
            int mannequinX = hotbarCenterX - 5;
            int mannequinY = startY + 70;

            // GuiStateManager가 설정되어 있으면 그 값 사용, 없으면 플레이어 기본값 사용
            float yaw = (currentStateManager != null) ? currentStateManager.playerMannequinYaw : client.player.getYaw();
            float pitch = (currentStateManager != null) ? currentStateManager.playerMannequinPitch : client.player.getPitch();

            PlayerMannequinRenderer.renderMannequin(context, mannequinX, mannequinY, 30.0f,
                client.player, yaw, pitch, client);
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
     * 포커싱된 슬롯 하이라이트 (파란색 테두리)
     * 인벤토리 위치(x, y)에 상대적으로 렌더링
     */
    private static void renderFocusedSlotHighlight(DrawContext context, int x, int y) {
        // 파란색 반투명 오버레이
        context.fill(x, y, x + SLOT_SIZE, y + SLOT_SIZE, 0x550088FF);

        // 파란색 테두리 (2px)
        context.fill(x - 2, y - 2, x + SLOT_SIZE + 2, y, 0xFF0088FF);  // 상단
        context.fill(x - 2, y + SLOT_SIZE, x + SLOT_SIZE + 2, y + SLOT_SIZE + 2, 0xFF0088FF);  // 하단
        context.fill(x - 2, y, x, y + SLOT_SIZE, 0xFF0088FF);  // 좌측
        context.fill(x + SLOT_SIZE, y, x + SLOT_SIZE + 2, y + SLOT_SIZE, 0xFF0088FF);  // 우측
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
        int scrollAmount = vertical > 0 ? -slotsPerRow : slotsPerRow;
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

    // ========== 향상된 기능 패널 토글 메서드 ==========

    private static boolean colorFilterPanelOpen = false;
    private static boolean propertyFilterPanelOpen = false;
    private static boolean customCollectionsPanelOpen = false;
    private static boolean blockStateInspectorPanelOpen = false;
    private static boolean gradientBuilderPanelOpen = false;
    private static boolean shareCodecPanelOpen = false;
    private static boolean palettePresetPanelOpen = false;      // 기능 2
    private static boolean viewport3DPanelOpen = false;         // 기능 3
    private static boolean historyPanelOpen = false;            // 기능 5
    private static boolean radialMenuPanelOpen = false;         // 기능 7

    // 그라데이션 빌더 상태
    private static net.minecraft.block.Block gradientStartBlock = null;
    private static net.minecraft.block.Block gradientEndBlock = null;

    /**
     * 색상 필터 패널 토글 (기능 1)
     */
    private static void toggleColorFilterPanel() {
        colorFilterPanelOpen = !colorFilterPanelOpen;
        System.out.println("[BuildPali] Color Filter Panel: " + (colorFilterPanelOpen ? "OPEN" : "CLOSED"));
    }

    /**
     * 속성 필터 패널 토글 (기능 6)
     */
    private static void togglePropertyFilterPanel() {
        propertyFilterPanelOpen = !propertyFilterPanelOpen;
        System.out.println("[BuildPali] Property Filter Panel: " + (propertyFilterPanelOpen ? "OPEN" : "CLOSED"));
    }

    /**
     * 커스텀 컬렉션 패널 토글 (기능 8)
     */
    private static void toggleCustomCollectionsPanel() {
        customCollectionsPanelOpen = !customCollectionsPanelOpen;
        System.out.println("[BuildPali] Custom Collections Panel: " + (customCollectionsPanelOpen ? "OPEN" : "CLOSED"));
    }

    /**
     * BlockState 인스펙터 패널 토글 (기능 10)
     */
    private static void toggleBlockStateInspectorPanel() {
        blockStateInspectorPanelOpen = !blockStateInspectorPanelOpen;
        System.out.println("[BuildPali] BlockState Inspector Panel: " + (blockStateInspectorPanelOpen ? "OPEN" : "CLOSED"));
    }

    /**
     * 그라데이션 빌더 패널 토글 (기능 4)
     */
    private static void toggleGradientBuilderPanel() {
        gradientBuilderPanelOpen = !gradientBuilderPanelOpen;
        System.out.println("[BuildPali] Gradient Builder Panel: " + (gradientBuilderPanelOpen ? "OPEN" : "CLOSED"));
    }

    /**
     * 공유 코덱 패널 토글 (기능 9)
     */
    private static void toggleShareCodecPanel() {
        shareCodecPanelOpen = !shareCodecPanelOpen;
        System.out.println("[BuildPali] Share Codec Panel: " + (shareCodecPanelOpen ? "OPEN" : "CLOSED"));
    }

    /**
     * 팔레트 프리셋 패널 토글 (기능 2)
     */
    private static void togglePalettePresetPanel() {
        palettePresetPanelOpen = !palettePresetPanelOpen;
        System.out.println("[BuildPali] Palette Preset Panel: " + (palettePresetPanelOpen ? "OPEN" : "CLOSED"));
    }

    /**
     * 3D 뷰포트 패널 토글 (기능 3)
     */
    private static void toggleViewport3DPanel() {
        viewport3DPanelOpen = !viewport3DPanelOpen;
        System.out.println("[BuildPali] 3D Viewport Panel: " + (viewport3DPanelOpen ? "OPEN" : "CLOSED"));
    }

    /**
     * 히스토리 타임머신 패널 토글 (기능 5)
     */
    private static void toggleHistoryPanel() {
        historyPanelOpen = !historyPanelOpen;
        System.out.println("[BuildPali] History Panel: " + (historyPanelOpen ? "OPEN" : "CLOSED"));
    }

    /**
     * 방사형 메뉴 패널 토글 (기능 7)
     */
    private static void toggleRadialMenuPanel() {
        radialMenuPanelOpen = !radialMenuPanelOpen;
        System.out.println("[BuildPali] Radial Menu Panel: " + (radialMenuPanelOpen ? "OPEN" : "CLOSED"));
    }

    /**
     * 패널 상태 가져오기
     */
    public static boolean isColorFilterPanelOpen() { return colorFilterPanelOpen; }
    public static boolean isPropertyFilterPanelOpen() { return propertyFilterPanelOpen; }
    public static boolean isCustomCollectionsPanelOpen() { return customCollectionsPanelOpen; }
    public static boolean isBlockStateInspectorPanelOpen() { return blockStateInspectorPanelOpen; }
    public static boolean isGradientBuilderPanelOpen() { return gradientBuilderPanelOpen; }
    public static boolean isShareCodecPanelOpen() { return shareCodecPanelOpen; }

    // ========== 향상된 기능 패널 렌더링 메서드 ==========

    /**
     * 향상된 기능 패널의 모든 인터랙션 처리
     */
    private static boolean handleEnhancedPanelInteractions(double mouseX, double mouseY,
                                                           int startX, int startY, int panelWidth) {
        // 1. 닫기 버튼 처리 (최우선)
        if (handleEnhancedPanelCloseButtons(mouseX, mouseY, startX, startY, panelWidth)) {
            return true;
        }

        // 2. 각 패널별 인터랙션 처리
        if (propertyFilterPanelOpen) {
            return handlePropertyFilterInteractions(mouseX, mouseY, startX, startY, panelWidth);
        }
        if (colorFilterPanelOpen) {
            return handleColorFilterInteractions(mouseX, mouseY, startX, startY, panelWidth);
        }
        if (customCollectionsPanelOpen) {
            return handleCustomCollectionsInteractions(mouseX, mouseY, startX, startY, panelWidth);
        }
        if (gradientBuilderPanelOpen) {
            return handleGradientBuilderInteractions(mouseX, mouseY, startX, startY, panelWidth);
        }
        if (shareCodecPanelOpen) {
            return handleShareCodecInteractions(mouseX, mouseY, startX, startY, panelWidth);
        }

        return false;
    }

    /**
     * 속성 필터 패널 인터랙션 처리
     */
    private static boolean handlePropertyFilterInteractions(double mouseX, double mouseY,
                                                            int startX, int startY, int panelWidth) {
        int panelX = startX + panelWidth / 4;
        int panelY = startY + 50;
        int width = panelWidth / 2;
        int contentX = panelX + 10;
        int sliderWidth = width - 30;

        final dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.EnhancedCreativeTabManager enhancedTab =
            dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.EnhancedCreativeTabManager.getInstance();
        var settings = enhancedTab.getPropertyFilter().getSettings();

        int currentY = panelY + 35;

        // 밝기 필터 토글
        currentY += 15;
        if (isMouseOverToggle(mouseX, mouseY, contentX, currentY)) {
            settings.filterByLight = !settings.filterByLight;
            enhancedTab.getPropertyFilter().markDirty();
            return true;
        }
        currentY += 20;

        if (settings.filterByLight) {
            // 최소 밝기 슬라이더
            currentY += 12;
            Integer newMin = handleSliderClick(mouseX, mouseY, contentX, currentY, sliderWidth, settings.minLightLevel, 0, 15);
            if (newMin != null) {
                settings.minLightLevel = newMin;
                enhancedTab.getPropertyFilter().markDirty();
                return true;
            }
            currentY += 20;

            // 최대 밝기 슬라이더
            currentY += 12;
            Integer newMax = handleSliderClick(mouseX, mouseY, contentX, currentY, sliderWidth, settings.maxLightLevel, 0, 15);
            if (newMax != null) {
                settings.maxLightLevel = newMax;
                enhancedTab.getPropertyFilter().markDirty();
                return true;
            }
            currentY += 20;
        }

        // 폭발 저항 필터 토글
        currentY += 15;
        if (isMouseOverToggle(mouseX, mouseY, contentX, currentY)) {
            settings.filterByBlastResistance = !settings.filterByBlastResistance;
            enhancedTab.getPropertyFilter().markDirty();
            return true;
        }
        currentY += 20;

        if (settings.filterByBlastResistance) {
            currentY += 12;
            Integer newBlast = handleSliderClick(mouseX, mouseY, contentX, currentY, sliderWidth,
                (int)(settings.minBlastResistance * 10), 0, 1000);
            if (newBlast != null) {
                settings.minBlastResistance = newBlast / 10.0f;
                enhancedTab.getPropertyFilter().markDirty();
                return true;
            }
        }

        return false;
    }

    /**
     * 색상 필터 패널 인터랙션 처리
     */
    private static boolean handleColorFilterInteractions(double mouseX, double mouseY,
                                                         int startX, int startY, int panelWidth) {
        int panelX = startX + panelWidth / 4;
        int panelY = startY + 50;
        int contentX = panelX + 10;
        int currentY = panelY + 35 + 15;

        // 색상 팔레트 클릭 처리
        for (int i = 0; i < 8; i++) {
            int row = i / 4;
            int col = i % 4;
            int colorX = contentX + (col * 50);
            int colorY = currentY + (row * 50);

            if (mouseX >= colorX && mouseX < colorX + 40 &&
                mouseY >= colorY && mouseY < colorY + 40) {
                String[] colorNames = {"빨강", "주황", "노랑", "초록", "청록", "파랑", "보라", "분홍"};
                int[] colors = {0xFFFF0000, 0xFFFF8800, 0xFFFFFF00, 0xFF00FF00, 0xFF00FFFF, 0xFF0088FF, 0xFF8800FF, 0xFFFF00FF};

                System.out.println("[BuildPali] 선택된 색상: " + colorNames[i] + " (RGB: " + Integer.toHexString(colors[i]) + ")");

                // ColorFilterSystem에 선택된 색상 적용
                // 색상을 RGB로 분해
                int r = (colors[i] >> 16) & 0xFF;
                int g = (colors[i] >> 8) & 0xFF;
                int b = colors[i] & 0xFF;

                System.out.println("[BuildPali] 색상 필터 적용: R=" + r + ", G=" + g + ", B=" + b);

                // ColorFilterSystem을 사용하여 유사 색상 블록 검색
                try {
                    var filteredBlocks = dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.ColorFilterSystem
                        .getSortedBlocksByColor(r, g, b, null);

                    System.out.println("[BuildPali] 유사 색상 블록 " + filteredBlocks.size() + "개 발견!");

                    // 상위 10개 블록 출력
                    for (int j = 0; j < Math.min(10, filteredBlocks.size()); j++) {
                        var block = filteredBlocks.get(j);
                        var colorData = dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.ColorFilterSystem.getBlockColor(block);
                        var targetData = new dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.ColorFilterSystem.BlockColorData(r, g, b, null);
                        double similarity = targetData.getSimilarity(colorData);

                        System.out.println("[BuildPali]   " + (j+1) + ". " +
                            block.getName().getString() +
                            " (유사도: " + String.format("%.1f%%", similarity * 100) + ")");
                    }
                } catch (Exception e) {
                    System.err.println("[BuildPali] 색상 필터링 오류: " + e.getMessage());
                }

                return true;
            }
        }

        return false;
    }

    /**
     * 커스텀 컬렉션 패널 인터랙션 처리
     */
    private static boolean handleCustomCollectionsInteractions(double mouseX, double mouseY,
                                                               int startX, int startY, int panelWidth) {
        int panelX = startX + panelWidth / 4;
        int panelY = startY + 50;
        int width = panelWidth / 2;
        int height = 300;

        // 새 컬렉션 만들기 버튼
        int buttonWidth = 120;
        int buttonHeight = 25;
        int buttonX = panelX + (width - buttonWidth) / 2;
        int buttonY = panelY + height - 35;

        if (mouseX >= buttonX && mouseX < buttonX + buttonWidth &&
            mouseY >= buttonY && mouseY < buttonY + buttonHeight) {
            // 새 컬렉션 생성
            String collectionName = "Collection_" + System.currentTimeMillis();
            dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.CustomCollectionManager
                .createCollection(collectionName, "새 컬렉션", "#808080");
            System.out.println("[BuildPali] 새 컬렉션 생성: " + collectionName);
            return true;
        }

        return false;
    }

    /**
     * 그라데이션 빌더 패널 인터랙션 처리
     */
    private static boolean handleGradientBuilderInteractions(double mouseX, double mouseY,
                                                             int startX, int startY, int panelWidth) {
        int panelX = startX + panelWidth / 4;
        int panelY = startY + 50;
        int width = panelWidth / 2;
        int contentX = panelX + 10;
        int currentY = panelY + 35 + 15;

        // 시작 블록 슬롯 클릭
        if (mouseX >= contentX && mouseX < contentX + 18 &&
            mouseY >= currentY && mouseY < currentY + 18) {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client.player != null) {
                net.minecraft.item.ItemStack handStack = client.player.getMainHandStack();
                if (!handStack.isEmpty() && handStack.getItem() instanceof net.minecraft.item.BlockItem) {
                    net.minecraft.block.Block block = ((net.minecraft.item.BlockItem)handStack.getItem()).getBlock();
                    gradientStartBlock = block;
                    System.out.println("[BuildPali] 시작 블록 설정: " + block.getName().getString());
                } else {
                    System.out.println("[BuildPali] 블록 아이템을 손에 들어주세요!");
                }
            }
            return true;
        }

        currentY += 40;

        // 끝 블록 슬롯 클릭
        if (mouseX >= contentX && mouseX < contentX + 18 &&
            mouseY >= currentY && mouseY < currentY + 18) {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client.player != null) {
                net.minecraft.item.ItemStack handStack = client.player.getMainHandStack();
                if (!handStack.isEmpty() && handStack.getItem() instanceof net.minecraft.item.BlockItem) {
                    net.minecraft.block.Block block = ((net.minecraft.item.BlockItem)handStack.getItem()).getBlock();
                    gradientEndBlock = block;
                    System.out.println("[BuildPali] 끝 블록 설정: " + block.getName().getString());
                } else {
                    System.out.println("[BuildPali] 블록 아이템을 손에 들어주세요!");
                }
            }
            return true;
        }

        currentY += 30;

        // 생성 버튼
        int buttonWidth = 100;
        int buttonHeight = 25;
        int buttonX = panelX + (width - buttonWidth) / 2;

        if (mouseX >= buttonX && mouseX < buttonX + buttonWidth &&
            mouseY >= currentY && mouseY < currentY + buttonHeight) {

            if (gradientStartBlock == null || gradientEndBlock == null) {
                System.out.println("[BuildPali] 시작 블록과 끝 블록을 모두 설정해주세요!");
                return true;
            }

            System.out.println("[BuildPali] 그라데이션 생성 시작...");
            System.out.println("[BuildPali] 시작: " + gradientStartBlock.getName().getString());
            System.out.println("[BuildPali] 끝: " + gradientEndBlock.getName().getString());

            // GradientBuilder 실행
            try {
                dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.GradientBuilder.GradientResult result =
                    dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.GradientBuilder.buildGradient(
                        gradientStartBlock, gradientEndBlock, 9, null);

                System.out.println("[BuildPali] 그라데이션 생성 완료! 블록 개수: " + result.blocks.size());

                // 결과를 핫바에 추가
                MinecraftClient client = MinecraftClient.getInstance();
                if (client.player != null) {
                    for (int i = 0; i < Math.min(9, result.blocks.size()); i++) {
                        net.minecraft.block.Block block = result.blocks.get(i);
                        net.minecraft.item.ItemStack stack = new net.minecraft.item.ItemStack(block);
                        stack.setCount(64);
                        client.player.getInventory().setStack(i, stack);
                        System.out.println("[BuildPali]   슬롯 " + i + ": " + block.getName().getString());
                    }
                    System.out.println("[BuildPali] 핫바에 그라데이션 블록이 배치되었습니다!");
                }
            } catch (Exception e) {
                System.err.println("[BuildPali] 그라데이션 생성 실패: " + e.getMessage());
                e.printStackTrace();
            }

            return true;
        }

        return false;
    }

    /**
     * 공유 코덱 패널 인터랙션 처리
     */
    private static boolean handleShareCodecInteractions(double mouseX, double mouseY,
                                                        int startX, int startY, int panelWidth) {
        int panelX = startX + panelWidth / 4;
        int panelY = startY + 50;
        int width = panelWidth / 2;
        int currentY = panelY + 35 + 15 + 50;

        // 클립보드 복사 버튼
        int buttonWidth = 80;
        int buttonHeight = 25;
        int buttonX = panelX + (width - buttonWidth) / 2;

        if (mouseX >= buttonX && mouseX < buttonX + buttonWidth &&
            mouseY >= currentY && mouseY < currentY + buttonHeight) {
            System.out.println("[BuildPali] 클립보드 복사 버튼 클릭");

            MinecraftClient client = MinecraftClient.getInstance();
            if (client.player != null) {
                // 현재 핫바의 블록들을 수집
                java.util.List<String> blockIds = new java.util.ArrayList<>();
                for (int i = 0; i < 9; i++) {
                    net.minecraft.item.ItemStack stack = client.player.getInventory().getStack(i);
                    if (!stack.isEmpty() && stack.getItem() instanceof net.minecraft.item.BlockItem) {
                        net.minecraft.block.Block block = ((net.minecraft.item.BlockItem)stack.getItem()).getBlock();
                        String id = net.minecraft.registry.Registries.BLOCK.getId(block).toString();
                        blockIds.add(id);
                    }
                }

                // Base64로 인코딩 (간단한 형태)
                String paletteCode = String.join(",", blockIds);
                String base64 = java.util.Base64.getEncoder().encodeToString(paletteCode.getBytes());

                // 클립보드에 복사
                client.keyboard.setClipboard(base64);

                System.out.println("[BuildPali] 팔레트 코드가 클립보드에 복사되었습니다: " + base64.substring(0, Math.min(50, base64.length())) + "...");
                System.out.println("[BuildPali] 블록 개수: " + blockIds.size());
            }

            return true;
        }

        return false;
    }

    /**
     * 토글 버튼 마우스 오버 체크
     */
    private static boolean isMouseOverToggle(double mouseX, double mouseY, int x, int y) {
        return mouseX >= x && mouseX < x + 30 && mouseY >= y && mouseY < y + 14;
    }

    /**
     * 슬라이더 클릭 처리 (값 반환)
     */
    private static Integer handleSliderClick(double mouseX, double mouseY, int x, int y,
                                            int width, int currentValue, int min, int max) {
        if (mouseY >= y - 3 && mouseY < y + 7 && mouseX >= x && mouseX < x + width) {
            // 클릭 위치를 값으로 변환
            double ratio = (mouseX - x) / width;
            ratio = Math.max(0.0, Math.min(1.0, ratio));
            int newValue = min + (int)(ratio * (max - min));
            return newValue;
        }
        return null;
    }

    /**
     * 향상된 기능 패널 닫기 버튼 핸들러
     */
    private static boolean handleEnhancedPanelCloseButtons(double mouseX, double mouseY,
                                                           int startX, int startY, int panelWidth) {
        int panelX = startX + panelWidth / 4;
        int panelY = startY + 50;
        int width = panelWidth / 2;
        int closeX = panelX + width - 25;
        int closeY = panelY + 5;

        // 모든 패널이 같은 닫기 버튼 위치 사용
        if (mouseX >= closeX && mouseX < closeX + 20 &&
            mouseY >= closeY && mouseY < closeY + 20) {

            // 열린 패널 찾아서 닫기
            if (propertyFilterPanelOpen) {
                propertyFilterPanelOpen = false;
                return true;
            }
            if (colorFilterPanelOpen) {
                colorFilterPanelOpen = false;
                return true;
            }
            if (customCollectionsPanelOpen) {
                customCollectionsPanelOpen = false;
                return true;
            }
            if (blockStateInspectorPanelOpen) {
                blockStateInspectorPanelOpen = false;
                return true;
            }
            if (gradientBuilderPanelOpen) {
                gradientBuilderPanelOpen = false;
                return true;
            }
            if (shareCodecPanelOpen) {
                shareCodecPanelOpen = false;
                return true;
            }
            if (palettePresetPanelOpen) {
                palettePresetPanelOpen = false;
                return true;
            }
            if (viewport3DPanelOpen) {
                viewport3DPanelOpen = false;
                return true;
            }
            if (historyPanelOpen) {
                historyPanelOpen = false;
                return true;
            }
            if (radialMenuPanelOpen) {
                radialMenuPanelOpen = false;
                return true;
            }
        }

        return false;
    }

    /**
     * 속성 필터 패널 렌더링 (기능 6)
     */
    private static void renderPropertyFilterPanel(DrawContext context, int startX, int startY,
                                                  int panelWidth, TextRenderer textRenderer,
                                                  dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.EnhancedCreativeTabManager enhancedTab) {
        int panelX = startX + panelWidth / 4;
        int panelY = startY + 50;
        int width = panelWidth / 2;
        int height = 300;

        // 반투명 배경
        context.fill(panelX, panelY, panelX + width, panelY + height, 0xE0000000);
        context.fill(panelX, panelY, panelX + width, panelY + height, 0xFF444444);
        context.fill(panelX + 2, panelY + 2, panelX + width - 2, panelY + height - 2, 0xFF1E1E1E);

        // 타이틀
        context.drawTextWithShadow(textRenderer, "§a⚙ 속성 필터", panelX + 10, panelY + 10, 0xFFFFFF);

        // 닫기 버튼
        int closeX = panelX + width - 25;
        int closeY = panelY + 5;
        context.fill(closeX, closeY, closeX + 20, closeY + 20, 0xFFFF0000);
        context.drawTextWithShadow(textRenderer, "X", closeX + 7, closeY + 6, 0xFFFFFF);

        int currentY = panelY + 35;
        int contentX = panelX + 10;
        int sliderWidth = width - 30;

        var settings = enhancedTab.getPropertyFilter().getSettings();

        // 밝기 필터
        context.drawTextWithShadow(textRenderer, "§e밝기 레벨:", contentX, currentY, 0xFFFFFF);
        currentY += 15;

        // 밝기 토글
        boolean lightToggle = settings.filterByLight;
        renderToggle(context, contentX, currentY, lightToggle, textRenderer);
        context.drawTextWithShadow(textRenderer, lightToggle ? "활성" : "비활성",
            contentX + 40, currentY + 2, lightToggle ? 0xFF00FF00 : 0xFF888888);
        currentY += 20;

        if (lightToggle) {
            // 최소 밝기 슬라이더
            context.drawTextWithShadow(textRenderer,
                String.format("최소: %d", settings.minLightLevel), contentX, currentY, 0xFFAAAAAA);
            currentY += 12;
            renderSlider(context, contentX, currentY, sliderWidth, settings.minLightLevel, 0, 15);
            currentY += 20;

            // 최대 밝기 슬라이더
            context.drawTextWithShadow(textRenderer,
                String.format("최대: %d", settings.maxLightLevel), contentX, currentY, 0xFFAAAAAA);
            currentY += 12;
            renderSlider(context, contentX, currentY, sliderWidth, settings.maxLightLevel, 0, 15);
            currentY += 20;
        }

        // 폭발 저항 필터
        context.drawTextWithShadow(textRenderer, "§e폭발 저항:", contentX, currentY, 0xFFFFFF);
        currentY += 15;

        boolean blastToggle = settings.filterByBlastResistance;
        renderToggle(context, contentX, currentY, blastToggle, textRenderer);
        context.drawTextWithShadow(textRenderer, blastToggle ? "활성" : "비활성",
            contentX + 40, currentY + 2, blastToggle ? 0xFF00FF00 : 0xFF888888);
        currentY += 20;

        if (blastToggle) {
            context.drawTextWithShadow(textRenderer,
                String.format("최소: %.1f", settings.minBlastResistance), contentX, currentY, 0xFFAAAAAA);
            currentY += 12;
            renderSlider(context, contentX, currentY, sliderWidth,
                (int)(settings.minBlastResistance * 10), 0, 1000);
            currentY += 20;
        }

        // 적용 버튼
        int buttonWidth = 100;
        int buttonHeight = 25;
        int buttonX = panelX + (width - buttonWidth) / 2;
        int buttonY = panelY + height - 35;

        context.fill(buttonX, buttonY, buttonX + buttonWidth, buttonY + buttonHeight, 0xFF2D7D46);
        context.drawTextWithShadow(textRenderer, "§l필터 적용",
            buttonX + 20, buttonY + 8, 0xFFFFFF);
    }

    /**
     * 토글 버튼 렌더링
     */
    private static void renderToggle(DrawContext context, int x, int y, boolean enabled, TextRenderer textRenderer) {
        int bgColor = enabled ? 0xFF2D7D46 : 0xFF3E3E3E;
        context.fill(x, y, x + 30, y + 14, bgColor);
        context.fill(x + 1, y + 1, x + 29, y + 13, 0xFF1C1C1C);

        if (enabled) {
            context.fill(x + 16, y + 3, x + 27, y + 11, 0xFF00FF00);
        } else {
            context.fill(x + 3, y + 3, x + 14, y + 11, 0xFF888888);
        }
    }

    /**
     * 슬라이더 렌더링
     */
    private static void renderSlider(DrawContext context, int x, int y, int width, int value, int min, int max) {
        // 슬라이더 배경
        context.fill(x, y, x + width, y + 4, 0xFF3E3E3E);

        // 슬라이더 핸들 위치 계산
        int range = max - min;
        int normalizedValue = value - min;
        int handleX = x + (width * normalizedValue / range);

        // 슬라이더 진행 바
        context.fill(x, y, handleX, y + 4, 0xFF4A9EFF);

        // 슬라이더 핸들
        context.fill(handleX - 3, y - 3, handleX + 3, y + 7, 0xFFFFFFFF);
    }

    /**
     * 색상 필터 패널 렌더링 (기능 1)
     */
    private static void renderColorFilterPanel(DrawContext context, int startX, int startY,
                                               int panelWidth, TextRenderer textRenderer) {
        int panelX = startX + panelWidth / 4;
        int panelY = startY + 50;
        int width = panelWidth / 2;
        int height = 250;

        // 반투명 배경
        context.fill(panelX, panelY, panelX + width, panelY + height, 0xE0000000);
        context.fill(panelX, panelY, panelX + width, panelY + height, 0xFF444444);
        context.fill(panelX + 2, panelY + 2, panelX + width - 2, panelY + height - 2, 0xFF1E1E1E);

        // 타이틀
        context.drawTextWithShadow(textRenderer, "§6🎨 색상 필터", panelX + 10, panelY + 10, 0xFFFFFF);

        // 닫기 버튼
        int closeX = panelX + width - 25;
        int closeY = panelY + 5;
        context.fill(closeX, closeY, closeX + 20, closeY + 20, 0xFFFF0000);
        context.drawTextWithShadow(textRenderer, "X", closeX + 7, closeY + 6, 0xFFFFFF);

        int currentY = panelY + 35;
        int contentX = panelX + 10;

        // 색상 팔레트 (간단한 8색)
        String[] colorNames = {"빨강", "주황", "노랑", "초록", "청록", "파랑", "보라", "분홍"};
        int[] colors = {0xFFFF0000, 0xFFFF8800, 0xFFFFFF00, 0xFF00FF00, 0xFF00FFFF, 0xFF0088FF, 0xFF8800FF, 0xFFFF00FF};

        context.drawTextWithShadow(textRenderer, "§e색상 선택:", contentX, currentY, 0xFFFFFF);
        currentY += 15;

        for (int i = 0; i < 8; i++) {
            int row = i / 4;
            int col = i % 4;
            int colorX = contentX + (col * 50);
            int colorY = currentY + (row * 50);

            // 색상 사각형
            context.fill(colorX, colorY, colorX + 40, colorY + 40, colors[i]);
            context.fill(colorX + 1, colorY + 1, colorX + 39, colorY + 39, colors[i] | 0xFF000000);
        }

        currentY += 110;

        // 유사도 슬라이더
        context.drawTextWithShadow(textRenderer, "§e유사도:", contentX, currentY, 0xFFFFFF);
        currentY += 15;
        renderSlider(context, contentX, currentY, width - 30, 50, 0, 100);
        currentY += 20;

        context.drawTextWithShadow(textRenderer, "50%", contentX + (width - 30) / 2 - 10, currentY, 0xFFAAAAAA);
    }

    /**
     * 커스텀 컬렉션 패널 렌더링 (기능 8)
     */
    private static void renderCustomCollectionsPanel(DrawContext context, int startX, int startY,
                                                     int panelWidth, TextRenderer textRenderer) {
        int panelX = startX + panelWidth / 4;
        int panelY = startY + 50;
        int width = panelWidth / 2;
        int height = 300;

        // 반투명 배경
        context.fill(panelX, panelY, panelX + width, panelY + height, 0xE0000000);
        context.fill(panelX, panelY, panelX + width, panelY + height, 0xFF444444);
        context.fill(panelX + 2, panelY + 2, panelX + width - 2, panelY + height - 2, 0xFF1E1E1E);

        // 타이틀
        context.drawTextWithShadow(textRenderer, "§b📁 커스텀 컬렉션", panelX + 10, panelY + 10, 0xFFFFFF);

        // 닫기 버튼
        int closeX = panelX + width - 25;
        int closeY = panelY + 5;
        context.fill(closeX, closeY, closeX + 20, closeY + 20, 0xFFFF0000);
        context.drawTextWithShadow(textRenderer, "X", closeX + 7, closeY + 6, 0xFFFFFF);

        int currentY = panelY + 35;
        int contentX = panelX + 10;

        // 컬렉션 목록
        var collections = dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.CustomCollectionManager.getAllCollections();

        context.drawTextWithShadow(textRenderer, "§e내 컬렉션:", contentX, currentY, 0xFFFFFF);
        currentY += 15;

        int index = 0;
        for (var collection : collections) {
            if (index >= 5) break; // 최대 5개만 표시

            context.drawTextWithShadow(textRenderer,
                "§7📁 " + collection.name + " (" + collection.getBlocks().size() + "개)",
                contentX + 5, currentY, 0xFFFFFF);
            currentY += 15;
            index++;
        }

        if (collections.isEmpty()) {
            context.drawTextWithShadow(textRenderer, "§7컬렉션이 없습니다", contentX + 5, currentY, 0xFF888888);
        }

        currentY += 20;

        // 새 컬렉션 만들기 버튼
        int buttonWidth = 120;
        int buttonHeight = 25;
        int buttonX = panelX + (width - buttonWidth) / 2;
        int buttonY = panelY + height - 35;

        context.fill(buttonX, buttonY, buttonX + buttonWidth, buttonY + buttonHeight, 0xFF2D7D46);
        context.drawTextWithShadow(textRenderer, "§l+ 새 컬렉션",
            buttonX + 15, buttonY + 8, 0xFFFFFF);
    }

    /**
     * BlockState 인스펙터 패널 렌더링 (기능 10)
     */
    private static void renderBlockStateInspectorPanel(DrawContext context, int startX, int startY,
                                                       int panelWidth, TextRenderer textRenderer) {
        int panelX = startX + panelWidth / 4;
        int panelY = startY + 50;
        int width = panelWidth / 2;
        int height = 200;

        // 반투명 배경
        context.fill(panelX, panelY, panelX + width, panelY + height, 0xE0000000);
        context.fill(panelX, panelY, panelX + width, panelY + height, 0xFF444444);
        context.fill(panelX + 2, panelY + 2, panelX + width - 2, panelY + height - 2, 0xFF1E1E1E);

        // 타이틀
        context.drawTextWithShadow(textRenderer, "§d⚡ BlockState 에디터", panelX + 10, panelY + 10, 0xFFFFFF);

        // 닫기 버튼
        int closeX = panelX + width - 25;
        int closeY = panelY + 5;
        context.fill(closeX, closeY, closeX + 20, closeY + 20, 0xFFFF0000);
        context.drawTextWithShadow(textRenderer, "X", closeX + 7, closeY + 6, 0xFFFFFF);

        int currentY = panelY + 35;
        int contentX = panelX + 10;

        context.drawTextWithShadow(textRenderer, "§e사용 방법:", contentX, currentY, 0xFFFFFF);
        currentY += 15;

        context.drawTextWithShadow(textRenderer, "§71. 블록을 선택하세요", contentX + 5, currentY, 0xFFAAAAAA);
        currentY += 15;

        context.drawTextWithShadow(textRenderer, "§72. Ctrl+클릭으로 속성 편집", contentX + 5, currentY, 0xFFAAAAAA);
        currentY += 15;

        context.drawTextWithShadow(textRenderer, "§73. 방향, 상태 등을 변경", contentX + 5, currentY, 0xFFAAAAAA);
    }

    /**
     * 그라데이션 빌더 패널 렌더링 (기능 4)
     */
    private static void renderGradientBuilderPanel(DrawContext context, int startX, int startY,
                                                   int panelWidth, TextRenderer textRenderer) {
        int panelX = startX + panelWidth / 4;
        int panelY = startY + 50;
        int width = panelWidth / 2;
        int height = 200;

        // 반투명 배경
        context.fill(panelX, panelY, panelX + width, panelY + height, 0xE0000000);
        context.fill(panelX, panelY, panelX + width, panelY + height, 0xFF444444);
        context.fill(panelX + 2, panelY + 2, panelX + width - 2, panelY + height - 2, 0xFF1E1E1E);

        // 타이틀
        context.drawTextWithShadow(textRenderer, "§e🌈 그라데이션 빌더", panelX + 10, panelY + 10, 0xFFFFFF);

        // 닫기 버튼
        int closeX = panelX + width - 25;
        int closeY = panelY + 5;
        context.fill(closeX, closeY, closeX + 20, closeY + 20, 0xFFFF0000);
        context.drawTextWithShadow(textRenderer, "X", closeX + 7, closeY + 6, 0xFFFFFF);

        int currentY = panelY + 35;
        int contentX = panelX + 10;

        context.drawTextWithShadow(textRenderer, "§e시작 블록:", contentX, currentY, 0xFFFFFF);
        currentY += 15;

        // 시작 블록 슬롯 - 선택된 블록이 있으면 표시
        if (gradientStartBlock != null) {
            net.minecraft.item.ItemStack stack = new net.minecraft.item.ItemStack(gradientStartBlock);
            SlotRenderer.renderItemSlot(context, contentX, currentY, stack, textRenderer);
        } else {
            SlotRenderer.renderEmptySlot(context, contentX, currentY);
        }
        currentY += 25;

        context.drawTextWithShadow(textRenderer, "§e끝 블록:", contentX, currentY, 0xFFFFFF);
        currentY += 15;

        // 끝 블록 슬롯 - 선택된 블록이 있으면 표시
        if (gradientEndBlock != null) {
            net.minecraft.item.ItemStack stack = new net.minecraft.item.ItemStack(gradientEndBlock);
            SlotRenderer.renderItemSlot(context, contentX, currentY, stack, textRenderer);
        } else {
            SlotRenderer.renderEmptySlot(context, contentX, currentY);
        }
        currentY += 30;

        // 생성 버튼
        int buttonWidth = 100;
        int buttonHeight = 25;
        int buttonX = panelX + (width - buttonWidth) / 2;

        context.fill(buttonX, currentY, buttonX + buttonWidth, currentY + buttonHeight, 0xFF2D7D46);
        context.drawTextWithShadow(textRenderer, "§l그라데이션 생성",
            buttonX + 5, currentY + 8, 0xFFFFFF);
    }

    /**
     * 공유 코덱 패널 렌더링 (기능 9)
     */
    private static void renderShareCodecPanel(DrawContext context, int startX, int startY,
                                              int panelWidth, TextRenderer textRenderer) {
        int panelX = startX + panelWidth / 4;
        int panelY = startY + 50;
        int width = panelWidth / 2;
        int height = 200;

        // 반투명 배경
        context.fill(panelX, panelY, panelX + width, panelY + height, 0xE0000000);
        context.fill(panelX, panelY, panelX + width, panelY + height, 0xFF444444);
        context.fill(panelX + 2, panelY + 2, panelX + width - 2, panelY + height - 2, 0xFF1E1E1E);

        // 타이틀
        context.drawTextWithShadow(textRenderer, "§9📤 팔레트 공유", panelX + 10, panelY + 10, 0xFFFFFF);

        // 닫기 버튼
        int closeX = panelX + width - 25;
        int closeY = panelY + 5;
        context.fill(closeX, closeY, closeX + 20, closeY + 20, 0xFFFF0000);
        context.drawTextWithShadow(textRenderer, "X", closeX + 7, closeY + 6, 0xFFFFFF);

        int currentY = panelY + 35;
        int contentX = panelX + 10;

        context.drawTextWithShadow(textRenderer, "§e코드 내보내기:", contentX, currentY, 0xFFFFFF);
        currentY += 15;

        // 코드 박스
        int boxWidth = width - 30;
        context.fill(contentX, currentY, contentX + boxWidth, currentY + 40, 0xFF3E3E3E);
        context.fill(contentX + 1, currentY + 1, contentX + boxWidth - 1, currentY + 39, 0xFF1C1C1C);
        context.drawTextWithShadow(textRenderer, "§7[코드가 여기 표시됩니다]",
            contentX + 10, currentY + 15, 0xFF888888);

        currentY += 50;

        // 복사 버튼
        int buttonWidth = 80;
        int buttonHeight = 25;
        int buttonX = panelX + (width - buttonWidth) / 2;

        context.fill(buttonX, currentY, buttonX + buttonWidth, currentY + buttonHeight, 0xFF2D7D46);
        context.drawTextWithShadow(textRenderer, "§l클립보드 복사",
            buttonX + 5, currentY + 8, 0xFFFFFF);
    }

    /**
     * 팔레트 프리셋 패널 렌더링 (기능 2)
     */
    private static void renderPalettePresetPanel(DrawContext context, int startX, int startY,
                                                 int panelWidth, TextRenderer textRenderer) {
        int panelX = startX + panelWidth / 4;
        int panelY = startY + 50;
        int width = panelWidth / 2;
        int height = 300;

        // 반투명 배경
        context.fill(panelX, panelY, panelX + width, panelY + height, 0xE0000000);
        context.fill(panelX, panelY, panelX + width, panelY + height, 0xFF444444);
        context.fill(panelX + 2, panelY + 2, panelX + width - 2, panelY + height - 2, 0xFF1E1E1E);

        // 타이틀
        context.drawTextWithShadow(textRenderer, "§6💾 팔레트 프리셋", panelX + 10, panelY + 10, 0xFFFFFF);

        // 닫기 버튼
        int closeX = panelX + width - 25;
        int closeY = panelY + 5;
        context.fill(closeX, closeY, closeX + 20, closeY + 20, 0xFFFF0000);
        context.drawTextWithShadow(textRenderer, "X", closeX + 7, closeY + 6, 0xFFFFFF);

        int currentY = panelY + 35;
        int contentX = panelX + 10;

        // 프리셋 목록
        var presets = dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.PalettePresetManager.getAllPresets();

        context.drawTextWithShadow(textRenderer, "§e저장된 프리셋:", contentX, currentY, 0xFFFFFF);
        currentY += 15;

        int index = 0;
        for (var preset : presets) {
            if (index >= 5) break; // 최대 5개만 표시

            context.drawTextWithShadow(textRenderer,
                "§7💾 " + preset.name + " (" + preset.blockIds.size() + "개)",
                contentX + 5, currentY, 0xFFFFFF);
            currentY += 15;
            index++;
        }

        if (presets.isEmpty()) {
            context.drawTextWithShadow(textRenderer, "§7프리셋이 없습니다", contentX + 5, currentY, 0xFF888888);
        }

        currentY += 20;

        // 현재 핫바 저장 버튼
        int buttonWidth = 140;
        int buttonHeight = 25;
        int buttonX = panelX + (width - buttonWidth) / 2;
        int buttonY = panelY + height - 35;

        context.fill(buttonX, buttonY, buttonX + buttonWidth, buttonY + buttonHeight, 0xFF2D7D46);
        context.drawTextWithShadow(textRenderer, "§l현재 핫바 저장",
            buttonX + 20, buttonY + 8, 0xFFFFFF);
    }

    /**
     * 3D 뷰포트 패널 렌더링 (기능 3)
     */
    private static void renderViewport3DPanel(DrawContext context, int startX, int startY,
                                              int panelWidth, TextRenderer textRenderer,
                                              dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.EnhancedCreativeTabManager enhancedTab) {
        int panelX = startX + panelWidth / 4;
        int panelY = startY + 50;
        int width = panelWidth / 2;
        int height = 300;

        // 반투명 배경
        context.fill(panelX, panelY, panelX + width, panelY + height, 0xE0000000);
        context.fill(panelX, panelY, panelX + width, panelY + height, 0xFF444444);
        context.fill(panelX + 2, panelY + 2, panelX + width - 2, panelY + height - 2, 0xFF1E1E1E);

        // 타이틀
        context.drawTextWithShadow(textRenderer, "§d🔮 3D 미리보기", panelX + 10, panelY + 10, 0xFFFFFF);

        // 닫기 버튼
        int closeX = panelX + width - 25;
        int closeY = panelY + 5;
        context.fill(closeX, closeY, closeX + 20, closeY + 20, 0xFFFF0000);
        context.drawTextWithShadow(textRenderer, "X", closeX + 7, closeY + 6, 0xFFFFFF);

        int currentY = panelY + 35;
        int contentX = panelX + 10;

        // 3D 뷰포트 영역 (128x128)
        int viewportSize = 128;
        int viewportX = panelX + (width - viewportSize) / 2;
        int viewportY = currentY + 10;

        // 뷰포트 배경
        context.fill(viewportX, viewportY, viewportX + viewportSize, viewportY + viewportSize, 0xFF000000);

        // 선택된 블록이 있으면 3D 렌더링, 없으면 안내 메시지
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player != null) {
            net.minecraft.item.ItemStack handStack = client.player.getMainHandStack();
            if (!handStack.isEmpty() && handStack.getItem() instanceof net.minecraft.item.BlockItem) {
                net.minecraft.block.Block block = ((net.minecraft.item.BlockItem)handStack.getItem()).getBlock();

                // BlockViewport3D로 실제 3D 렌더링
                try {
                    enhancedTab.getViewport3D().render(context, block, viewportX, viewportY, viewportSize);
                } catch (Exception e) {
                    // 렌더링 실패 시 블록 이름만 표시
                    String blockName = block.getName().getString();
                    int textWidth = textRenderer.getWidth(blockName);
                    context.drawTextWithShadow(textRenderer, blockName,
                        viewportX + (viewportSize - textWidth) / 2,
                        viewportY + viewportSize / 2, 0xFFFFFFFF);
                }
            } else {
                // 블록이 없을 때 안내 메시지
                context.drawTextWithShadow(textRenderer, "§7블록을 손에 들어보세요",
                    viewportX + 15, viewportY + 60, 0xFF888888);
            }
        } else {
            context.drawTextWithShadow(textRenderer, "§7[3D 모델]",
                viewportX + 35, viewportY + 60, 0xFF888888);
        }

        currentY = viewportY + viewportSize + 15;

        // 컨트롤 안내
        context.drawTextWithShadow(textRenderer, "§e마우스 드래그: 회전", contentX, currentY, 0xFFAAAAAA);
        currentY += 12;
        context.drawTextWithShadow(textRenderer, "§e스크롤: 줌", contentX, currentY, 0xFFAAAAAA);
    }

    /**
     * 히스토리 타임머신 패널 렌더링 (기능 5)
     */
    private static void renderHistoryPanel(DrawContext context, int startX, int startY,
                                           int panelWidth, TextRenderer textRenderer,
                                           dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.EnhancedCreativeTabManager enhancedTab) {
        int panelX = startX + panelWidth / 4;
        int panelY = startY + 50;
        int width = panelWidth / 2;
        int height = 300;

        // 반투명 배경
        context.fill(panelX, panelY, panelX + width, panelY + height, 0xE0000000);
        context.fill(panelX, panelY, panelX + width, panelY + height, 0xFF444444);
        context.fill(panelX + 2, panelY + 2, panelX + width - 2, panelY + height - 2, 0xFF1E1E1E);

        // 타이틀
        context.drawTextWithShadow(textRenderer, "§e⏱ 히스토리 타임머신", panelX + 10, panelY + 10, 0xFFFFFF);

        // 닫기 버튼
        int closeX = panelX + width - 25;
        int closeY = panelY + 5;
        context.fill(closeX, closeY, closeX + 20, closeY + 20, 0xFFFF0000);
        context.drawTextWithShadow(textRenderer, "X", closeX + 7, closeY + 6, 0xFFFFFF);

        int currentY = panelY + 35;
        int contentX = panelX + 10;

        // 최근 사용 블록
        var recentBlocks = enhancedTab.getHistoryManager().getRecentBlocks(10);

        context.drawTextWithShadow(textRenderer, "§e최근 사용한 블록:", contentX, currentY, 0xFFFFFF);
        currentY += 15;

        if (!recentBlocks.isEmpty()) {
            int slotX = contentX;
            for (int i = 0; i < Math.min(8, recentBlocks.size()); i++) {
                net.minecraft.item.ItemStack stack = new net.minecraft.item.ItemStack(recentBlocks.get(i));
                SlotRenderer.renderItemSlot(context, slotX, currentY, stack, textRenderer);
                slotX += 20;
            }
            currentY += 25;
        } else {
            context.drawTextWithShadow(textRenderer, "§7히스토리가 비어있습니다",
                contentX + 5, currentY, 0xFF888888);
            currentY += 15;
        }

        currentY += 10;

        // 핫바 스냅샷
        context.drawTextWithShadow(textRenderer, "§e핫바 스냅샷:", contentX, currentY, 0xFFFFFF);
        currentY += 15;

        int snapshotCount = enhancedTab.getHistoryManager().getHotbarSnapshotCount();
        context.drawTextWithShadow(textRenderer,
            "§7저장된 스냅샷: " + snapshotCount + "개",
            contentX + 5, currentY, 0xFFAAAAAA);
        currentY += 20;

        // 실행취소/재실행 버튼
        int buttonWidth = 80;
        int buttonHeight = 25;
        int undoX = panelX + 20;
        int redoX = panelX + width - 100;
        int buttonY = panelY + height - 35;

        // Undo 버튼
        context.fill(undoX, buttonY, undoX + buttonWidth, buttonY + buttonHeight, 0xFF3E3E3E);
        context.drawTextWithShadow(textRenderer, "§l◀ 실행취소",
            undoX + 5, buttonY + 8, 0xFFFFFF);

        // Redo 버튼
        context.fill(redoX, buttonY, redoX + buttonWidth, buttonY + buttonHeight, 0xFF3E3E3E);
        context.drawTextWithShadow(textRenderer, "§l재실행 ▶",
            redoX + 10, buttonY + 8, 0xFFFFFF);
    }

    /**
     * 방사형 메뉴 패널 렌더링 (기능 7)
     */
    private static void renderRadialMenuPanel(DrawContext context, int startX, int startY,
                                              int panelWidth, TextRenderer textRenderer) {
        int panelX = startX + panelWidth / 4;
        int panelY = startY + 50;
        int width = panelWidth / 2;
        int height = 250;

        // 반투명 배경
        context.fill(panelX, panelY, panelX + width, panelY + height, 0xE0000000);
        context.fill(panelX, panelY, panelX + width, panelY + height, 0xFF444444);
        context.fill(panelX + 2, panelY + 2, panelX + width - 2, panelY + height - 2, 0xFF1E1E1E);

        // 타이틀
        context.drawTextWithShadow(textRenderer, "§c⭕ 방사형 메뉴", panelX + 10, panelY + 10, 0xFFFFFF);

        // 닫기 버튼
        int closeX = panelX + width - 25;
        int closeY = panelY + 5;
        context.fill(closeX, closeY, closeX + 20, closeY + 20, 0xFFFF0000);
        context.drawTextWithShadow(textRenderer, "X", closeX + 7, closeY + 6, 0xFFFFFF);

        int currentY = panelY + 35;
        int contentX = panelX + 10;

        // 사용 방법
        context.drawTextWithShadow(textRenderer, "§e사용 방법:", contentX, currentY, 0xFFFFFF);
        currentY += 15;

        context.drawTextWithShadow(textRenderer, "§71. 블록을 우클릭 홀드", contentX + 5, currentY, 0xFFAAAAAA);
        currentY += 15;

        context.drawTextWithShadow(textRenderer, "§72. 원형 메뉴가 나타남", contentX + 5, currentY, 0xFFAAAAAA);
        currentY += 15;

        context.drawTextWithShadow(textRenderer, "§73. 파생 블록 선택", contentX + 5, currentY, 0xFFAAAAAA);
        currentY += 15;

        context.drawTextWithShadow(textRenderer, "§7   (계단, 반블록, 담장 등)", contentX + 5, currentY, 0xFF888888);
        currentY += 25;

        // 미리보기 (간단한 원형 메뉴 시각화)
        int centerX = panelX + width / 2;
        int centerY = currentY + 40;
        int radius = 40;

        // 중앙 원
        context.fill(centerX - 8, centerY - 8, centerX + 8, centerY + 8, 0xFF3E3E3E);

        // 주변 아이템 슬롯 (8방향)
        for (int i = 0; i < 8; i++) {
            double angle = Math.PI * 2 * i / 8 - Math.PI / 2;
            int itemX = centerX + (int)(Math.cos(angle) * radius) - 9;
            int itemY = centerY + (int)(Math.sin(angle) * radius) - 9;

            SlotRenderer.renderEmptySlot(context, itemX, itemY);
        }

        context.drawTextWithShadow(textRenderer, "§7[미리보기]",
            centerX - 25, centerY + radius + 20, 0xFF888888);
    }

    // ══════════════════════════════════════════════════════
    //  OwoCreativeScreen / OwoInventoryScreen 연동 API
    // ══════════════════════════════════════════════════════

    /**
     * owo-lib 검색바에서 검색어를 설정한다.
     * OwoCreativeScreen 의 TextBox 변경 시 호출.
     */
    public static void setSearchQuery(String query) {
        searchQuery  = query == null ? "" : query.toLowerCase();
        isSearching  = !searchQuery.isEmpty();
        cachedSearchResults = null; // 캐시 무효화
    }

    /**
     * owo-lib 카테고리 버튼 클릭 시 해당 카테고리 활성화 토글.
     * @param categoryLabel 카테고리 표시 이름 (예: "건축", "도구")
     */
    public static void toggleCategory(String categoryLabel) {
        for (CreativeCategory cat : CATEGORY_ORDER) {
            if (cat.getLabel().equals(categoryLabel)) {
                boolean current = Boolean.TRUE.equals(CATEGORY_ENABLED.get(cat));
                CATEGORY_ENABLED.put(cat, !current);
                cachedCategoryMask = -1; // 캐시 무효화
                return;
            }
        }
    }

    /**
     * 모든 카테고리를 한번에 켜거나 끈다.
     * @param enabled true=모두 켜기, false=모두 끄기
     */
    public static void setAllCategories(boolean enabled) {
        for (CreativeCategory cat : CATEGORY_ORDER) {
            CATEGORY_ENABLED.put(cat, enabled);
        }
        cachedCategoryMask = -1;
    }

    /**
     * 현재 검색어를 반환한다. (OwoCreativeScreen 초기화 시 참조용)
     */
    public static String getCurrentSearchQuery() {
        return searchQuery;
    }
}


