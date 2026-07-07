package dev.buildpali.gui.platform.fabric.v1_21_1.client.owo;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.PanelContentRenderer;
import io.wispforest.owo.ui.base.BaseOwoScreen;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.jetbrains.annotations.NotNull;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.ws;

/**
 * CREATIVE 패널 — owo-lib 하이브리드 마이그레이션.
 *
 * <h3>렌더링 레이어</h3>
 * <pre>
 *  Layer 1 — PanelContentRenderer.renderCreativeInventory() (아이템 그리드)
 *  Layer 2 — owo-lib (검색바, 카테고리 버튼, 헤더, 기능 버튼)
 * </pre>
 *
 * <h3>기능</h3>
 * <ul>
 *   <li>owo-lib 검색바 — TextBox 컴포넌트</li>
 *   <li>카테고리 필터 버튼 그리드</li>
 *   <li>아이템 그리드 (바닐라 렌더링 through)</li>
 *   <li>빠른 블록 선택 → 현재 선택 영역에 fill</li>
 * </ul>
 */
public class OwoCreativeScreen extends BaseOwoScreen<FlowLayout> {

    private static final int PANEL_W = 360;

    private static final String[] CAT_LABELS = {
        "건축", "레드스톤", "교통", "도구", "전투", "음식", "양조", "기타"
    };

    private String searchQuery = "";
    private final Screen parentScreen;

    public OwoCreativeScreen(Screen parentScreen) {
        super(Text.translatable("gui.screen.creative"));
        this.parentScreen = parentScreen;
    }

    @Override
    protected @NotNull OwoUIAdapter<FlowLayout> createAdapter() {
        return OwoUIAdapter.create(this, Containers::verticalFlow);
    }

    @Override
    protected void build(FlowLayout root) {
        root.surface(Surface.flat(0xFF1A1A1A));
        root.sizing(Sizing.fixed(PANEL_W), Sizing.fill(100));
        root.padding(Insets.of(0));

        // ── 헤더 ─────────────────────────────────────────
        FlowLayout header = Containers.horizontalFlow(
                Sizing.fill(100), Sizing.fixed(28));
        header.surface(Surface.flat(0xFF121212))
              .padding(Insets.of(5, 8, 5, 8));
        header.child(Components.label(Text.translatable("gui.label.creative")).sizing(Sizing.fill(), Sizing.content()));
        header.child(ws(Components.button(Text.translatable("gui.button.close"), b -> close()),
                Sizing.fixed(18), Sizing.fixed(16)));
        root.child(header);

        // ── 검색바 (owo-lib TextBox) ──────────────────────
        FlowLayout searchRow = Containers.horizontalFlow(
                Sizing.fill(100), Sizing.fixed(24));
        searchRow.surface(Surface.flat(0xFF111111));
        searchRow.padding(Insets.of(3, 6, 3, 6));
        searchRow.gap(4);

        TextBoxComponent searchBox = Components.textBox(Sizing.fill(), searchQuery);
        searchBox.setPlaceholder(Text.translatable("gui.label.search_placeholder"));
        searchBox.onChanged().subscribe(v -> {
            searchQuery = v;
            PanelContentRenderer.setSearchQuery(v);
        });
        searchRow.child(w(searchBox));

        searchRow.child(ws(
            Components.button(Text.translatable("gui.button.close"), b -> {
                searchQuery = "";
                PanelContentRenderer.setSearchQuery("");
                // 검색박스 초기화를 위해 화면 재빌드
                if (this.client != null)
                    this.client.setScreen(new OwoCreativeScreen(parentScreen));
            }), Sizing.fixed(18), Sizing.fixed(16)
        ));
        root.child(searchRow);

        // ── 카테고리 버튼 그리드 ──────────────────────────
        FlowLayout catSection = Containers.verticalFlow(
                Sizing.fill(100), Sizing.content());
        catSection.surface(Surface.flat(0xFF161616));
        catSection.padding(Insets.of(4, 6, 4, 6));
        catSection.gap(3);

        catSection.child(Components.label(Text.translatable("gui.label.category")).sizing(Sizing.fill(100), Sizing.content()));

        // 4열 카테고리 버튼
        int cols = 4;
        int catBtnW = (PANEL_W - 24) / cols;
        for (int r = 0; r < 2; r++) {
            FlowLayout catRow = Containers.horizontalFlow(
                    Sizing.fill(100), Sizing.fixed(18));
            catRow.gap(3);
            for (int c = 0; c < cols; c++) {
                int idx = r * cols + c;
                if (idx >= CAT_LABELS.length) break;
                final String cat = CAT_LABELS[idx];
                catRow.child(
                    ws(Components.button(Text.literal(cat), b ->
                            PanelContentRenderer.toggleCategory(cat)),
                        Sizing.fixed(catBtnW), Sizing.fixed(16))
                );
            }
            catSection.child(catRow);
        }

        // 전체 켜기/끄기
        FlowLayout ctrlRow = Containers.horizontalFlow(
                Sizing.fill(100), Sizing.fixed(18));
        ctrlRow.gap(4);
        ctrlRow.child(ws(Components.button(Text.translatable("gui.button.all_on"),
                b -> PanelContentRenderer.setAllCategories(true)),
                Sizing.fill(), Sizing.fixed(16)));
        ctrlRow.child(ws(Components.button(Text.translatable("gui.button.all_off"),
                b -> PanelContentRenderer.setAllCategories(false)),
                Sizing.fill(), Sizing.fixed(16)));
        catSection.child(ctrlRow);
        root.child(catSection);

        // ── 아이템 그리드 영역 (투명 — 바닐라 렌더링 통과) ─
        FlowLayout itemArea = Containers.verticalFlow(
                Sizing.fill(100), Sizing.fill(100));
        itemArea.surface(Surface.BLANK);
        root.child(itemArea);

        // ── 하단 빠른 액션 ────────────────────────────────
        FlowLayout footer = Containers.horizontalFlow(
                Sizing.fill(100), Sizing.fixed(24));
        footer.surface(Surface.flat(0xFF121212));
        footer.padding(Insets.of(3, 6, 3, 6));
        footer.gap(4);
        footer.child(Components.label(Text.translatable("gui.label.holding")).sizing(Sizing.fixed(90), Sizing.content()));
        footer.child(ws(Components.button(Text.translatable("gui.button.fill"),
                b -> sendCmd("edit fill {hand}")),
                Sizing.fixed(40), Sizing.fixed(16)));
        footer.child(ws(Components.button(Text.translatable("gui.button.set"),
                b -> sendCmd("edit set {hand}")),
                Sizing.fixed(40), Sizing.fixed(16)));
        footer.child(ws(Components.button(Text.translatable("gui.button.brush"),
                b -> sendCmd("brush sphere {hand} 5")),
                Sizing.fixed(45), Sizing.fixed(16)));
        root.child(footer);
    }

    // ══════════════════════════════════════════════════════
    //  하이브리드 렌더링
    // ══════════════════════════════════════════════════════

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        MinecraftClient client = MinecraftClient.getInstance();

        // 1. 바닐라: 크리에이티브 아이템 그리드
        if (client != null && client.textRenderer != null) {
            // 헤더(28) + 검색(24) + 카테고리(약60) 아래부터 그리드 시작
            int gridX = 6;
            int gridY = 116;
            int gridW = PANEL_W - 12;
            PanelContentRenderer.renderCreativeInventory(
                    context, gridX, gridY, gridW, client.textRenderer);
        }

        // 2. owo-lib: 검색바, 카테고리, 헤더, 푸터
        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        // 배경 없음
    }

    @Override
    public boolean shouldPause() { return false; }

    @Override
    public void close() {
        if (this.client != null) this.client.setScreen(parentScreen);
    }

    private void sendCmd(String cmd) {
        if (this.client == null || this.client.player == null
                || this.client.player.networkHandler == null) return;
        // {hand} = 현재 손에 든 아이템 ID
        String blockId = "stone";
        MinecraftClient mc = this.client;
        if (mc.player != null) {
            var held = mc.player.getMainHandStack();
            if (!held.isEmpty()) {
                blockId = net.minecraft.registry.Registries.ITEM
                        .getId(held.getItem()).toString();
            }
        }
        String resolved = cmd.replace("{hand}", blockId);
        this.client.player.networkHandler.sendChatCommand(
                resolved.startsWith("bp ") ? resolved : "bp " + resolved);
    }
}

