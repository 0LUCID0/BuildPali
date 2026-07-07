package dev.buildpali.gui.platform.fabric.v1_21_1.client.owo;

import dev.buildpali.gui.integration.CommandBuilder;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.PanelContentRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIThemeManager;
import io.wispforest.owo.ui.base.BaseOwoScreen;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import org.jetbrains.annotations.NotNull;
import dev.buildpali.gui.integration.CommandBuilder;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.ws;

/**
 * INVENTORY 패널 — owo-lib 하이브리드 마이그레이션.
 *
 * <h3>렌더링 레이어</h3>
 * <pre>
 *  Layer 1 — PanelContentRenderer (바닐라 DrawContext: 아이템 슬롯, 마네킹)
 *  Layer 2 — owo-lib               (헤더, 액션 버튼, 섹션 레이블)
 * </pre>
 *
 * <h3>기능</h3>
 * <ul>
 *   <li>플레이어 인벤토리 슬롯 표시 (핫바, 메인, 방어구, 왼손)</li>
 *   <li>아이템 드롭/이동 액션 버튼</li>
 *   <li>핫바 슬롯 빠른 이동 버튼</li>
 *   <li>손 바꾸기 (메인↔왼손)</li>
 * </ul>
 */
public class OwoInventoryScreen extends BaseOwoScreen<FlowLayout> {

    private static final int PANEL_W   = 260;
    private static final int SLOT_SIZE = 18;

    // 아이템 그리드가 렌더링될 바닐라 좌표 (owo-lib chrome 아래)
    private int itemGridX, itemGridY;

    private final Screen parentScreen;

    public OwoInventoryScreen(Screen parentScreen) {
        super(Text.translatable("gui.screen.inventory"));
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
        header.child(
            Components.label(Text.translatable("gui.label.inventory"))
                .sizing(Sizing.fill(), Sizing.content())
        );
        header.child(ws(
            Components.button(Text.translatable("gui.button.close"), b -> close()),
            Sizing.fixed(18), Sizing.fixed(16)
        ));
        root.child(header);

        // ── 섹션: 인벤토리 슬롯 영역 표시 안내 ──────────
        // 실제 슬롯은 render()에서 바닐라 DrawContext로 그림
        FlowLayout slotArea = Containers.verticalFlow(
                Sizing.fill(100), Sizing.fixed(240));
        slotArea.surface(Surface.BLANK); // 투명 — 바닐라가 여기에 그림
        slotArea.padding(Insets.of(6));
        root.child(slotArea);

        // ── 액션 버튼 섹션 ────────────────────────────────
        FlowLayout actions = Containers.verticalFlow(
                Sizing.fill(100), Sizing.content());
        actions.surface(Surface.flat(0xFF161616));
        actions.padding(Insets.of(6, 8, 6, 8));
        actions.gap(4);

        actions.child(sectionLabel("── 빠른 액션 ──"));

        // 손 바꾸기
        actions.child(fullBtn("🔄 메인 ↔ 왼손 바꾸기",
                b -> sendCmd("clip swaphand")));

        // 핫바 정리
        FlowLayout hotbarRow = Containers.horizontalFlow(
                Sizing.fill(100), Sizing.fixed(22));
        hotbarRow.gap(3);
        hotbarRow.child(ws(
            Components.button(Text.translatable("gui.button.sort"), b -> sendCmd("inv sort hotbar")),
            Sizing.fill(), Sizing.fixed(20)
        ));
        hotbarRow.child(ws(
            Components.button(Text.translatable("gui.button.clear"), b -> sendCmd("inv clear hotbar")),
            Sizing.fill(), Sizing.fixed(20)
        ));
        actions.child(hotbarRow);

        actions.child(fullBtn("📦 인벤토리 정리",   b -> sendCmd("inv sort all")));
        actions.child(fullBtn("🗑 인벤토리 비우기", b -> sendCmd("inv clear all")));

        actions.child(sectionLabel("── 아이템 정보 ──"));
        actions.child(fullBtn("📋 들고 있는 아이템 복사",
                b -> {
                    MinecraftClient client = MinecraftClient.getInstance();
                    if (client != null && client.player != null) {
                        ItemStack held = client.player.getMainHandStack();
                        if (!held.isEmpty()) {
                            String name = held.getName().getString();
                            client.player.sendMessage(
                                Text.literal("§e[인벤토리] §f" + name), true);
                        }
                    }
                }));

        root.child(actions);
    }

    // ══════════════════════════════════════════════════════
    //  하이브리드 렌더링 — 바닐라 아이템 슬롯 먼저, owo 크롬 나중
    // ══════════════════════════════════════════════════════

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null) {
            super.render(context, mouseX, mouseY, delta);
            return;
        }

        // 1. 바닐라: 아이템 슬롯 렌더링 (헤더 아래에서 시작)
        int slotStartX = 8;
        int slotStartY = 34; // 헤더(28) + 여백(6)
        PanelContentRenderer.renderInventoryContent(
                context, slotStartX, slotStartY, client.textRenderer);

        // 2. owo-lib: 헤더 + 버튼 크롬
        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        // 배경 없음 — 게임 세계 보임
    }

    @Override
    public boolean shouldPause() { return false; }

    @Override
    public void close() {
        if (this.client != null) this.client.setScreen(parentScreen);
    }

    // ── 헬퍼 ────────────────────────────────────────────

    private FlowLayout fullBtn(String label,
            java.util.function.Consumer<ButtonComponent> onPress) {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
        row.child(ws(Components.button(Text.literal(label), onPress::accept),                 Sizing.fill(100), Sizing.fixed(18)));
        return row;
    }

    private Component sectionLabel(String text) {
        return Components.label(Text.literal("§8" + text))
                .sizing(Sizing.fill(100), Sizing.content());
    }

    private void sendCmd(String cmd) {
        if (this.client == null || this.client.player == null
                || this.client.player.networkHandler == null) return;
        this.client.player.networkHandler.sendChatCommand(
                cmd.startsWith("bp ") ? cmd : "bp " + cmd);
    }
}



