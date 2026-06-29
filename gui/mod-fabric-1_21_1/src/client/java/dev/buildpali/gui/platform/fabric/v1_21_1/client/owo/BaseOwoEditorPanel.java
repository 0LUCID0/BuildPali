package dev.buildpali.gui.platform.fabric.v1_21_1.client.owo;

import io.wispforest.owo.ui.base.BaseOwoScreen;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.*;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.jetbrains.annotations.NotNull;

/**
 * owo-lib 기반 에디터 패널의 추상 기반 클래스.
 *
 * <p>각 World Editor 패널 타입의 owo-lib 마이그레이션 베이스.
 * Axiom 스타일 다크 패널 크롬을 제공하며, 서브클래스는
 * {@code buildContent(FlowLayout)} 만 구현하면 됩니다.</p>
 */
public abstract class BaseOwoEditorPanel extends BaseOwoScreen<FlowLayout> {

    /** 패널 너비 (도킹 패널 기준) */
    protected static final int PANEL_WIDTH = 260;

    // ── 색상 상수 (Axiom 스타일 다크 테마) ──────────────
    protected static final int COL_BG      = 0xFF1A1A1A;
    protected static final int COL_SURFACE = 0xFF242424;
    protected static final int COL_SECTION = 0xFF2C2C2C;
    protected static final int COL_ACCENT  = 0xFF4A9EFF;
    protected static final int COL_TEXT    = 0xFFEEEEEE;
    protected static final int COL_MUTED   = 0xFF888888;
    protected static final int COL_BORDER  = 0xFF3A3A3A;

    private final Screen parentScreen;

    /**
     * 임베딩 모드에서 콘텐츠 리프레시 콜백.
     * 독 내에 임베드된 경우 {@code this.client.setScreen()} 대신 이것을 호출한다.
     */
    private Runnable embeddedRefresh = null;

    protected BaseOwoEditorPanel(Text panelTitle, Screen parentScreen) {
        super(panelTitle);
        this.parentScreen = parentScreen;
    }

    // ── owo-lib 어댑터 ──────────────────────────────────

    @Override
    protected @NotNull OwoUIAdapter<FlowLayout> createAdapter() {
        return OwoUIAdapter.create(this, Containers::verticalFlow);
    }

    @Override
    protected void build(FlowLayout root) {
        root.padding(Insets.of(0)).gap(0);

        // 타이틀바
        FlowLayout titleBar = Containers.horizontalFlow(
                Sizing.fill(100), Sizing.fixed(26));
        titleBar.surface(Surface.flat(COL_SURFACE))
                .padding(Insets.of(5, 8, 5, 8));

        titleBar.child(
            Components.label(super.getTitle())
                .color(Color.ofArgb(COL_ACCENT))
        );

        // 오른쪽 여백 확보용 spacer
        titleBar.child(
            Components.label(Text.empty())
                .sizing(Sizing.fill(), Sizing.content())
        );

        titleBar.child(
            Components.button(Text.literal("✕"), btn -> close())
                .sizing(Sizing.fixed(18), Sizing.fixed(16))
        );

        root.child(titleBar);

        // 구분선
        root.child(separator());

        // 콘텐츠 영역 (스크롤 없이 단순 verticalFlow — 스크롤은 마우스 휠로)
        FlowLayout contentArea = Containers.verticalFlow(
                Sizing.fill(100), Sizing.content());
        contentArea.padding(Insets.of(8)).gap(4);
        buildContent(contentArea);
        root.child(contentArea);
    }

    /** 서브클래스에서 구현 — 실제 UI 내용 */
    protected abstract void buildContent(FlowLayout content);

    @Override
    public void close() {
        if (this.client != null) this.client.setScreen(parentScreen);
    }

    @Override
    public boolean shouldPause() { return false; }

    // ── 임베딩 API ──────────────────────────────────────

    /**
     * 독 내부 콘텐츠 영역에 이 패널의 내용을 직접 임베딩한다.
     *
     * <p>전체 화면 크롬(헤더, 닫기 버튼) 없이 콘텐츠만 빌드.
     * {@code this.client.setScreen()} 호출은 {@code refreshCallback.run()} 으로 대체된다.</p>
     *
     * @param container    내용을 추가할 owo FlowLayout
     * @param refreshCallback 상태 변경 시 독 탭을 리빌드하는 콜백 (null 가능)
     */
    public void buildContentEmbedded(FlowLayout container, Runnable refreshCallback) {
        this.embeddedRefresh = refreshCallback;
        if (this.client == null) {
            this.client = net.minecraft.client.MinecraftClient.getInstance();
        }
        buildContent(container);
    }

    /**
     * 임베딩 모드에서 화면 이동 대신 독 리프레시를 트리거한다.
     * 서브클래스에서 {@code this.client.setScreen(new OwoXxx(null))} 를
     * 이 메서드로 교체하면 임베딩 모드에서도 상태가 갱신된다.
     */
    protected void refreshOrReopen(net.minecraft.client.gui.screen.Screen screen) {
        if (embeddedRefresh != null) {
            embeddedRefresh.run();
        } else if (this.client != null) {
            this.client.setScreen(screen);
        }
    }

    // ── 공통 헬퍼 ────────────────────────────────────────

    /** 섹션 헤더 */
    protected FlowLayout sectionHeader(String label) {
        FlowLayout row = Containers.horizontalFlow(
                Sizing.fill(100), Sizing.fixed(18));
        row.surface(Surface.flat(COL_SECTION))
           .padding(Insets.of(3, 6, 3, 6));
        row.child(
            Components.label(Text.literal(label))
                .color(Color.ofArgb(COL_ACCENT))
        );
        return row;
    }

    /** 가로 구분선 */
    protected FlowLayout separator() {
        FlowLayout line = Containers.horizontalFlow(
                Sizing.fill(100), Sizing.fixed(1));
        line.surface(Surface.flat(COL_BORDER));
        return line;
    }

    /** 전체 너비 버튼 */
    protected FlowLayout fullWidthBtn(String label,
            java.util.function.Consumer<ButtonComponent> onPress) {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(22));
        row.padding(Insets.of(0, 0, 2, 0));
        row.child(
            Components.button(Text.literal(label), onPress::accept)
                .sizing(Sizing.fill(100), Sizing.fixed(20))
        );
        return row;
    }

    /** 두 버튼 반반 가로 배치 */
    protected FlowLayout halfBtnRow(
            String lbl1, java.util.function.Consumer<ButtonComponent> p1,
            String lbl2, java.util.function.Consumer<ButtonComponent> p2) {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(22));
        row.gap(4).padding(Insets.of(0, 0, 2, 0));
        int half = (PANEL_WIDTH - 20) / 2;
        row.child(Components.button(Text.literal(lbl1), p1::accept)
                .sizing(Sizing.fixed(half), Sizing.fixed(20)));
        row.child(Components.button(Text.literal(lbl2), p2::accept)
                .sizing(Sizing.fixed(half), Sizing.fixed(20)));
        return row;
    }

    /** 정보 라벨 */
    protected FlowLayout infoLabel(String text) {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        row.padding(Insets.of(1, 0, 3, 2));
        row.child(
            Components.label(Text.literal(text))
                .color(Color.ofArgb(COL_MUTED))
        );
        return row;
    }

    /** 라벨 + 오른쪽 버튼 행 */
    protected FlowLayout labelBtnRow(String labelText, String btnText,
            java.util.function.Consumer<ButtonComponent> onPress) {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(22));
        row.gap(4).padding(Insets.of(0, 0, 2, 0));
        row.child(
            Components.label(Text.literal(labelText))
                .color(Color.ofArgb(COL_MUTED))
                .sizing(Sizing.fill(), Sizing.content())
        );
        row.child(
            Components.button(Text.literal(btnText), onPress::accept)
                .sizing(Sizing.fixed(70), Sizing.fixed(18))
        );
        return row;
    }
}
