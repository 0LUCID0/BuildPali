package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliSettingsModal;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorFixedColors.Semantic;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.*;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;

import java.util.function.BiConsumer;
import java.util.function.Consumer;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;

/**
 *  Category 8: BuildPali 5대 서브모듈 통합 매트릭스 & 마스터 대시보드
 */
public final class ModuleInfoSettingsPanel implements SettingsCategoryPanel {

    private final BiConsumer<Integer, String> sectionNavigator;
    /** Every card the same height, so the two of a row line up: a title row and up to three summary lines. */
    private static final int CARD_HEIGHT = 58;

    public ModuleInfoSettingsPanel() {
        this((BiConsumer<Integer, String>) null);
    }

    public ModuleInfoSettingsPanel(Consumer<Integer> categoryNavigator) {
        this(categoryNavigator == null ? null : (cat, sec) -> categoryNavigator.accept(cat));
    }

    public ModuleInfoSettingsPanel(BiConsumer<Integer, String> sectionNavigator) {
        this.sectionNavigator = sectionNavigator;
    }

    @Override
    public FlowLayout buildPanel(BuildPaliOwoMainScreen mainScreen) {
        FlowLayout panel = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        panel.padding(Insets.of(2));
        panel.gap(6);

        EditorState state = EditorState.get();

        // ── 아코디언 섹션 1: 5대 서브모듈 매트릭스 & 실시간 제어 ──
        AccordionSection accDashboard = new AccordionSection(Text.translatable("gui.settings.module.dashboard_title").getString(), true);
        FlowLayout bodyDashboard = accDashboard.getBody();
        bodyDashboard.gap(6);

        var descLbl = Components.label(Text.translatable("gui.settings.module.dashboard_desc"));
        descLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
        descLbl.horizontalSizing(Sizing.fill(100));
        bodyDashboard.child(descLbl);

        String realCoreVer = getModVersion("buildpali-core");
        String realGuiVer = getModVersion("buildpali-gui");
        String realTerrainVer = getModVersion("buildpali-terrain");
        String real3dioVer = getModVersion("buildpali-3dio");
        String realAiVer = getModVersion("buildpali-ai");

        // the five cards two per row (one per row left half the page empty)
        java.util.List<Component> cards = new java.util.ArrayList<>();

        // 1. Core 모듈 카드 (Cat 3 Engine 섹션 점프)
        String coreSummary = GuiText.tr("gui.settings.module.core_desc",
                state.wandItemId != null ? state.wandItemId : "minecraft:wooden_axe",
                state.tickTimeBudgetMs,
                state.rayTraceDistance,
                state.historyMaxUndoCount).getString();
        cards.add(buildModuleCard("Core Engine (:core)", realCoreVer, Semantic.MODULE_CORE, coreSummary,
                BuildPaliSettingsModal.CAT_BUILD, BuildingSettingsPanel.SEC_ENGINE));

        // the cards in the modules' order: core → gui → terrain → 3dio → ai

        // 2. GUI 모듈 카드 (Cat 1 점프)
        String guiSummary = GuiText.tr("gui.settings.module.gui_desc", state.panelGlassOpacity).getString();
        cards.add(buildModuleCard("GUI & Workspace (:gui)", realGuiVer, Semantic.MODULE_GUI, guiSummary,
                BuildPaliSettingsModal.CAT_THEME, null));

        // 3. Terrain 모듈 카드 (Cat 3 Engine 섹션 점프: 광선 추적 거리 & 유체 타겟팅)
        String terrainSummary = Text.translatable("gui.settings.module.terrain_desc").getString();
        cards.add(buildModuleCard("Terrain Sculptor (:terrain)", realTerrainVer, Semantic.MODULE_TERRAIN, terrainSummary,
                BuildPaliSettingsModal.CAT_BUILD, BuildingSettingsPanel.SEC_ENGINE));

        // 4. 3D I/O 모듈 카드 (Cat 3 Engine 섹션 점프: 미확인 블록 매핑 정책 & 클립보드 볼륨)
        String modelsSummary = Text.translatable("gui.settings.module.models_desc").getString();
        cards.add(buildModuleCard("3D Model & I/O (:3dio)", real3dioVer, Semantic.MODULE_3DIO, modelsSummary,
                BuildPaliSettingsModal.CAT_BUILD, BuildingSettingsPanel.SEC_ENGINE));

        // 5. AI 모듈 카드 (Cat 4 점프)
        String aiSummary = GuiText.tr("gui.settings.module.ai_desc",
                state.useLocalLlm ? "Local" : "Cloud",
                state.aiTemperature,
                Text.translatable(state.aiEnableChainOfThought ? "gui.panel.sym.on" : "gui.panel.sym.off")).getString();
        cards.add(buildModuleCard("AI Copilot (:ai)", realAiVer, Semantic.MODULE_AI, aiSummary,
                BuildPaliSettingsModal.CAT_AI, null));

        // 전체 동기화 버튼
        var syncAllBtn = BPViewBuilder.squarePrimaryBtn(GuiIconResources.REFRESH, 22, "settings.module.sync_all",
                Text.translatable("gui.settings.module.sync_all"), b -> {
            EditorConfigPersistenceManager.saveSettings();
            MinecraftClient client = MinecraftClient.getInstance();
            if (client != null && client.player != null) {
                client.getSoundManager().play(PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.0f));
                client.player.sendMessage(Text.translatable("gui.settings.module.sync_done"), true);
            }
        });
        // the button sits in the fifth card's empty half, bottom-right like a card's own action
        FlowLayout syncBox = Containers.verticalFlow(Sizing.fill(100), Sizing.fixed(CARD_HEIGHT));
        syncBox.alignment(io.wispforest.owo.ui.core.HorizontalAlignment.RIGHT, io.wispforest.owo.ui.core.VerticalAlignment.BOTTOM);
        syncBox.child(w(syncAllBtn));

        for (int i = 0; i < cards.size(); i += 2) {
            bodyDashboard.child(SettingsLayout.pair(cards.get(i), i + 1 < cards.size() ? cards.get(i + 1) : syncBox,
                    io.wispforest.owo.ui.core.VerticalAlignment.TOP));
        }



        panel.child(accDashboard.getContainer());

        // ── 아코디언 섹션 2: 마인크래프트 & Fabric 런타임 호환성 ──
        AccordionSection accEnv = new AccordionSection(Text.translatable("gui.settings.module.sec.runtime").getString(), false);
        FlowLayout bodyEnv = accEnv.getBody();
        bodyEnv.child(Components.label(Text.translatable("gui.settings.module.target_mc", getModVersion("minecraft"))).color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT))).sizing(Sizing.fill(100), Sizing.content()));
        bodyEnv.child(Components.label(Text.translatable("gui.settings.module.target_fabric", getModVersion("fabricloader"))).color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT))).sizing(Sizing.fill(100), Sizing.content()));
        bodyEnv.child(Components.label(Text.translatable("gui.settings.module.target_java", System.getProperty("java.version"), System.getProperty("os.arch"))).color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED))).sizing(Sizing.fill(100), Sizing.content()));
        panel.child(accEnv.getContainer());

        // ── 아코디언 섹션 3: 라이선스 & 리포지토리 ──
        AccordionSection accInfo = new AccordionSection(Text.translatable("gui.settings.module.sec.license").getString(), false);
        FlowLayout bodyInfo = accInfo.getBody();
        bodyInfo.child(Components.label(Text.translatable("gui.settings.module.license_text")).color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT))).sizing(Sizing.fill(100), Sizing.content()));
        bodyInfo.child(Components.label(Text.translatable("gui.settings.module.github_text")).color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED))).sizing(Sizing.fill(100), Sizing.content()));
        panel.child(accInfo.getContainer());

        return panel;
    }

    private Component buildModuleCard(String title, String version, int accentColor, String summaryText, int targetCategory, String targetSection) {
        FlowLayout card = Containers.verticalFlow(Sizing.fill(100), Sizing.fixed(CARD_HEIGHT));
        card.surface(EditorStyle.surface(EditorStyle.Token.SECTION_BG));
        card.padding(Insets.of(6));
        card.gap(4);

        // wraps: title, version and status are wider than a card on a small screen
        // the title, version and status wrap on the left; the settings button stays at the top right of every card
        FlowLayout headerRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        headerRow.gap(4);
        FlowLayout header = Containers.ltrTextFlow(Sizing.expand(), Sizing.content());
        header.gap(6);
        headerRow.child(header);

        var titleLbl = Components.label(Text.literal(title));
        titleLbl.color(Color.ofArgb(accentColor));
        header.child(w(titleLbl));

        boolean installed = version != null;
        if (!installed) targetCategory = -1;
        var verLbl = Components.label(Text.literal(installed ? "v" + version : ""));
        verLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
        header.child(w(verLbl));

        header.child(statusDot(installed));

        final int target = targetCategory;
        final String section = targetSection;
        if (target >= 0) {
            var jumpBtn = BPViewBuilder.squareIconBtn(GuiIconResources.SETTINGS, 18, "settings.module.jump." + target,
                    Text.translatable("gui.settings.module.jump_btn"), b -> {
                if (sectionNavigator != null) {
                    MinecraftClient.getInstance().getSoundManager().play(
                            PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.0f));
                    sectionNavigator.accept(target, section);
                }
            });
            jumpBtn.textShadow(false);
            headerRow.child(w(jumpBtn));
        }

        card.child(headerRow);

        var summaryLbl = Components.label(Text.literal(summaryText));
        summaryLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT)));
        summaryLbl.horizontalSizing(Sizing.fill(100));   // wraps (a one-line summary ran past the card)
        card.child(w(summaryLbl));

        return card;
    }

    /**
     * A 6 px round dot after the version: filled green when the module is loaded, a grey ring when it is not; the
     * tooltip says which. Drawn, since a unicode bullet in the text breaks at GUI scale 1.
     */
    private static Component statusDot(boolean installed) {
        FlowLayout dot = Containers.horizontalFlow(Sizing.fixed(6), Sizing.fixed(6));
        dot.margins(Insets.top(2));   // centred on the title's text line
        int color = installed ? EditorStyle.semanticSuccessText() : EditorStyle.get(EditorStyle.Token.TEXT_MUTED);
        dot.surface((ctx, comp) -> {
            int x = comp.x(), y = comp.y();
            // rows of a 6 px circle: 2, 4, 6, 6, 4, 2 pixels wide
            int[] half = {1, 2, 3, 3, 2, 1};
            for (int row = 0; row < 6; row++) {
                int h = half[row];
                if (installed || row == 0 || row == 5) {
                    ctx.fill(x + 3 - h, y + row, x + 3 + h, y + row + 1, color);
                } else {   // a ring: only the row's two ends
                    ctx.fill(x + 3 - h, y + row, x + 4 - h, y + row + 1, color);
                    ctx.fill(x + 2 + h, y + row, x + 3 + h, y + row + 1, color);
                }
            }
        });
        tooltip(dot, Text.translatable(installed ? "gui.settings.module.active" : "gui.settings.module.not_installed"));
        return dot;
    }

    /** The module's version, or null when it isn't installed. */
    private String getModVersion(String modId) {
        return FabricLoader.getInstance().getModContainer(modId)
                .map(c -> c.getMetadata().getVersion().getFriendlyString())
                .orElse(null);
    }
}
