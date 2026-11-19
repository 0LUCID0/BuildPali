package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.system;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.tools.ToolCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui.UiCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessFiles;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessLight;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessUi;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.RuleTileGrid;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.WorldSlice;
import net.minecraft.server.MinecraftServer;
import dev.buildpali.gui.integration.SystemCommandHelper;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import net.minecraft.util.math.BlockPos;
import java.io.File;
import java.nio.file.Files;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.JobListStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.WorldRuleStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.LeverComponent;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.TimeDial;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.WorldPanelView;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.FenceBlock;
import net.minecraft.block.RedstoneLampBlock;
import net.minecraft.block.ScaffoldingBlock;
import net.minecraft.entity.Entity;
import net.minecraft.entity.FallingBlockEntity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.math.Box;
import net.minecraft.world.GameRules;
import net.minecraft.world.LightType;
import java.util.List;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessFiles.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessLight.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessUi.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld.*;
import dev.buildpali.core.logic.edit.BlockColorTable;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.CandidateFilter;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.dock.BuildPaliPanelDropdownHeader;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.AnnotationStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CapabilityState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.SavedViewStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.DetailHeader;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.DetailScreen;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.container.ScrollContainer;
import io.wispforest.owo.ui.core.Component;
import io.wispforest.owo.ui.core.ParentComponent;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.Identifier;
import net.minecraft.util.WorldSavePath;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.system.UtilCases.*;

/** World properties panel, sky clock, bed/farm/mob detail, and block rule cases. */
public final class UtilWorldPanelCases {
    private UtilWorldPanelCases() {}

    public static void add(List<Case> CASES) {
        // 월드 속성 패널 — Axiom 처럼 시간·날씨·월드 멈추기. 패널 버튼이 보내는 패킷 그대로:
        //     정오 → 비 → 해 멈춤. 게임 규칙은 전부 열렸다(op 권한: /gamerule 그대로) — keepInventory 는 바뀌고,
        //     범위 밖(randomTickSpeed 99999)·이상한 값(doFireTick=maybe)·없는 규칙·명령을 섞은 시간은 거절돼야 한다.
        //     끝나면 시간·날씨·규칙을 원래대로 돌린다.
        CASES.add(new Case("world.properties_panel", 82,
            () -> {},
            () -> {
                worldTimeBefore = onServer(server -> server.getOverworld().getTimeOfDay(), 0L);
                worldCycleBefore = onServer(server -> server.getOverworld().getGameRules().getBoolean(GameRules.DO_DAYLIGHT_CYCLE), true);
                worldWeatherCycleBefore = onServer(server -> server.getOverworld().getGameRules().getBoolean(GameRules.DO_WEATHER_CYCLE), true);
                GuiEditorPackets.world("time", "6000");
                // both running, so the dial's switches (clicked in act) stop them
                GuiEditorPackets.world("rule", "doDaylightCycle=true");
                GuiEditorPackets.world("rule", "doWeatherCycle=true");
                worldKeepInvBefore = onServer(server -> server.getOverworld().getGameRules().getBoolean(GameRules.KEEP_INVENTORY), false);
                worldTickSpeedBefore = onServer(server -> server.getOverworld().getGameRules().getInt(GameRules.RANDOM_TICK_SPEED), 3);
                worldFireBefore = onServer(server -> server.getOverworld().getGameRules().getBoolean(GameRules.DO_FIRE_TICK), true);
                GuiEditorPackets.world("rule", "keepInventory=" + !worldKeepInvBefore);   // any rule now, for an op
                GuiEditorPackets.world("rule", "randomTickSpeed=99999");   // over the cap
                GuiEditorPackets.world("rule", "doFireTick=maybe");        // not true/false
                GuiEditorPackets.world("rule", "buildpaliNoSuchRule=true");
                GuiEditorPackets.world("time", "noon; op @a");             // not a tick count
                // a saved view, so the panel has a two-button row to check ("▶ name" | delete); removed in verify
                SavedViewStore.save(WORLD_VIEW);
                WorldPanelView.setDialOpen(true);   // the dial is folded above the picture until its sky is clicked
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) {
                    // activateRightPanel opens the dock (also one the layout hid); flipping the user's
                    // collapse here left it shut for the cases after
                    worldSidebarOpened = false;
                    { WorldPanelView.setDetail(null); scr.activateRightPanel(DockablePanel.PanelType.WORLD); }
                }
            },
            // the time dial, wound the way a mouse does it (click focus, drag, let go): pressed at 09:00 of day 0 and
            // wound clockwise a turn and a half, which is 39000 (day 1, 21:00), not a time of day that wrapped round;
            // then the rain icon in its corner, clicked through the root too
            () -> {
                worldNoonSeen = onServer(server -> server.getOverworld().getTimeOfDay(), -1L);
                var dial = findById(TimeDial.class, WorldPanelView.TIME_DIAL_ID);
                if (dial == null) {
                    worldDialSeen = "no time dial in the world panel";
                    return;
                }
                worldDialSeen = windDial(dial, 3000, 12, 3000);
                clickOn(dial, dial.weatherPoint(1));
                // the switches under the ring: the time stops, the weather stops changing
                // on compact 854x480 windows these sit below the dock's fold, so fall back to direct press when clipped
                for (int fi = 0; fi < 2; fi++) {
                    int[] fp = dial.flowPoint(fi);
                    if (inView(dial, fp)) clickOn(dial, fp);
                    else dial.onMouseDown(fp[0], fp[1], 0);
                }
                // a lever: "show notes" flips when pressed (put back in verify). Pressed, not clicked at its place:
                // it sits below the panel's fold, where the scroll area takes no clicks
                worldNotesBefore = AnnotationStore.isVisible();
                var lever = findButton(Text.translatable("gui.panel.notes.visible").getString());
                if (lever != null) lever.onPress();
                worldLeverSeen = lever == null ? "no notes lever"
                    : "notes lever " + worldNotesBefore + " -> "
                        + AnnotationStore.isVisible();
            },
            () -> {
                screenshot("editor-test-world.png");
                // two-button rows: a saved view's "delete" sits beside its "▶ name" and is on screen (buttons used
                // to be pushed off the dock by an expand(100) per button); the view was saved for this in act
                var sunrise = findButton(WORLD_VIEW);
                ButtonComponent noonBtn = null;
                if (sunrise != null && ((Component) (Object) sunrise).parent() instanceof
                        ParentComponent row && row.children().size() > 1
                        && row.children().get(1) instanceof ButtonComponent del) {
                    noonBtn = del;
                }
                SavedViewStore.delete(WORLD_VIEW);
                boolean sideBySide = sunrise != null && noonBtn != null
                        && noonBtn.getX() >= sunrise.getX() + sunrise.getWidth() && noonBtn.getY() == sunrise.getY()
                        && noonBtn.getX() + noonBtn.getWidth() <= MC.currentScreen.width && noonBtn.getWidth() > 8;
                long tod = worldNoonSeen;
                long dialTod = onServer(server -> server.getOverworld().getTimeOfDay(), -1L);
                boolean dialSet = dialTod >= 39000 && dialTod <= 39020;   // the sun runs until the switch stops it
                boolean raining = onServer(server -> server.getOverworld().isRaining(), false);
                boolean sunStopped = !onServer(server -> server.getOverworld().getGameRules()
                        .getBoolean(GameRules.DO_DAYLIGHT_CYCLE), true);
                boolean weatherStopped = !onServer(server -> server.getOverworld().getGameRules()
                        .getBoolean(GameRules.DO_WEATHER_CYCLE), true);
                boolean keepFlipped = onServer(server -> server.getOverworld().getGameRules()
                        .getBoolean(GameRules.KEEP_INVENTORY), worldKeepInvBefore) != worldKeepInvBefore;
                boolean badRefused = onServer(server -> server.getOverworld().getGameRules().getInt(GameRules.RANDOM_TICK_SPEED), -1) == worldTickSpeedBefore
                        && onServer(server -> server.getOverworld().getGameRules().getBoolean(GameRules.DO_FIRE_TICK), !worldFireBefore) == worldFireBefore;
                GuiEditorPackets.world("rule", "keepInventory=" + worldKeepInvBefore);
                // put the world back - the sun as it was (the run keeps it stopped at noon), not always running
                GuiEditorPackets.world("rule", "doDaylightCycle=" + worldCycleBefore);
                GuiEditorPackets.world("rule", "doWeatherCycle=" + worldWeatherCycleBefore);
                GuiEditorPackets.world("weather", "clear");
                GuiEditorPackets.world("time", String.valueOf(worldTimeBefore));
                if (worldSidebarOpened
                        && MC.currentScreen instanceof BuildPaliOwoMainScreen scr) {
                    scr.toggleRightSidebarCollapse();
                }
                WorldPanelView.setDialOpen(false);
                boolean noon = tod >= 6000 && tod <= 6100;   // the sun runs until the switch stops it (a few ticks)
                boolean leverFlipped = worldLeverSeen.equals("notes lever " + worldNotesBefore + " -> " + !worldNotesBefore);
                AnnotationStore.setVisible(worldNotesBefore);
                return (noon && raining && sunStopped && weatherStopped && keepFlipped && badRefused && sideBySide && dialSet && leverFlipped)
                    ? "PASS the world panel set noon, rain (its icon), and stopped the sun and the weather (the dial's switches);"
                        + " keepInventory changed (every rule is open to an op), out-of-range and bad values were refused;"
                        + " its two-button rows show both buttons; the time dial (" + worldDialSeen + ") set " + dialTod
                        + "; " + worldLeverSeen
                    : "FAIL timeOfDay=" + tod + " dial " + worldDialSeen + " -> " + dialTod + " " + worldLeverSeen
                        + " raining=" + raining + " sunStopped=" + sunStopped + " weatherStopped=" + weatherStopped
                        + " keepInventoryChanged=" + keepFlipped + " badValuesRefused=" + badRefused + " twoButtonRow=" + sideBySide
                        + " sunrise=" + describe(sunrise) + " noon=" + describe(noonBtn);
            }, 0));

        // 시간 다이얼의 나머지 입력 — 30000(1일차 정오)에서 반시계로 두 바퀴 감으면 0에서 멈춰야 하고(더 뒤로 안 감),
        //     시 칸의 "25"+Enter 는 거절(원래 시로 돌아감), 틱 칸 "30000"+Enter, 시 칸 "06" 과 분 칸 "30" 은 그날(1일차)의
        //     24500, 시 ▲ 와 분 ▼ 뒤엔 07:29 = 25484. 클릭과 키는 화면 루트로 보내 실제 입력과 같은 길.
        // 틱 칸은 가만히 있어야 한다 — 숫자에 폭을 맞추던 때는 자릿수가 바뀔 때마다 칸이 커졌다 줄며 옮겨 다녔고
        //     (해 표시도 함께), 0 근처에서 다이얼을 감으면 매 걸음 그랬다. 해를 돌려 9999 → 10000 을 넘기고, 이어서
        //     1500 에서 0 까지 한 틱에 한 걸음씩 감으며 매 틱 칸의 위치·폭과 크기 요청 수를 본다.
        CASES.add(new Case("world.tick_box_steady", 82,
            () -> {},
            () -> {
                worldTimeBefore = onServer(server -> server.getOverworld().getTimeOfDay(), 0L);
                worldCycleBefore = onServer(server -> server.getOverworld().getGameRules().getBoolean(GameRules.DO_DAYLIGHT_CYCLE), true);
                GuiEditorPackets.world("rule", "doDaylightCycle=true");
                GuiEditorPackets.world("time", "9960");
                WorldPanelView.setDialOpen(true);   // the dial is folded above the picture until its sky is clicked
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) { WorldPanelView.setDetail(null); scr.activateRightPanel(DockablePanel.PanelType.WORLD); }
                tickBoxTicks = 0;
                tickBoxBounds.clear();
                tickBoxTexts.clear();
                tickBoxResizesBefore = -1;
            },
            () -> {},
            () -> {
                var dial = findById(TimeDial.class, WorldPanelView.TIME_DIAL_ID);
                var box = textBoxById(WorldPanelView.TIME_DIAL_ID + "-ticks");
                var root = uiRoot();
                int t = tickBoxTicks++;
                if (dial == null || box == null || root == null) return t >= 60;
                if (t == 4) tickBoxResizesBefore = dial.tickResizes();   // after the panel's first fit
                if (t == 30) {                                           // the sun stopped, at 1500: wind it down
                    GuiEditorPackets.world("rule", "doDaylightCycle=false");
                    GuiEditorPackets.world("time", "1500");
                }
                if (t >= 36 && t <= 52) {                                // a drag step a tick, 1500 -> 0 and held
                    int[] q = dial.pointFor(Math.floorMod(1500 - (t - 36) * 100, 24000));
                    double qx = dial.x() + q[0], qy = dial.y() + q[1];
                    if (t == 36) root.onMouseDown(qx, qy, 0);
                    else if (t == 52) root.onMouseUp(qx, qy, 0);
                    else root.onMouseDrag(qx, qy, 0, 0, 0);
                }
                if (t >= 4) {
                    var c = (Component) (Object) box;
                    tickBoxBounds.add(c.x() + "," + c.y() + " " + c.width() + "x" + c.height());
                    tickBoxTexts.add(box.getText());
                }
                if (t == 20) UiCases.grabPixels("editor-test-dial-running.png");   // the switches on, for a look
                if (t == 57) UiCases.grabPixels("editor-test-dial.png");           // the dial at 0, stopped
                return t >= 58;
            },
            () -> {
                WorldPanelView.setDialOpen(false);
                GuiEditorPackets.world("rule", "doDaylightCycle=" + worldCycleBefore);
                GuiEditorPackets.world("time", String.valueOf(worldTimeBefore));
                var dial = findById(TimeDial.class, WorldPanelView.TIME_DIAL_ID);
                int resizes = dial == null || tickBoxResizesBefore < 0 ? -1 : dial.tickResizes() - tickBoxResizesBefore;
                // both digit changes happened: 4 -> 5 while the sun ran, and 4 -> 3 -> 1 while winding
                boolean crossed = tickBoxTexts.contains("9998") || tickBoxTexts.contains("9999");
                boolean five = tickBoxTexts.stream().anyMatch(x -> x.length() == 5);
                boolean wound = tickBoxTexts.contains("900") && tickBoxTexts.contains("0");
                boolean ok = dial != null && crossed && five && wound && tickBoxBounds.size() == 1 && resizes == 0;
                return (ok ? "PASS the tick box stayed put across 9999 -> 10000 and winding 1500 -> 0: " : "FAIL ")
                    + "at " + tickBoxBounds + ", " + resizes + " resize requests, crossed 10000 " + (crossed && five)
                    + ", wound to 0 " + wound + " (" + tickBoxTexts.size() + " values)";
            }, 0));

        CASES.add(new Case("world.time_field", 82,
            () -> {},
            () -> {
                worldTimeBefore = onServer(server -> server.getOverworld().getTimeOfDay(), 0L);
                worldCycleBefore = onServer(server -> server.getOverworld().getGameRules().getBoolean(GameRules.DO_DAYLIGHT_CYCLE), true);
                GuiEditorPackets.world("rule", "doDaylightCycle=false");
                GuiEditorPackets.world("time", "30000");
                WorldPanelView.setDialOpen(true);   // the dial is folded above the picture until its sky is clicked
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) {
                    // activateRightPanel opens the dock (also one the layout hid); flipping the user's
                    // collapse here left it shut for the cases after
                    worldSidebarOpened = false;
                    { WorldPanelView.setDetail(null); scr.activateRightPanel(DockablePanel.PanelType.WORLD); }
                }
            },
            () -> {
                var dial = findById(TimeDial.class, WorldPanelView.TIME_DIAL_ID);
                var hourBox = textBoxById(WorldPanelView.TIME_DIAL_ID + "-hour");
                var minuteBox = textBoxById(WorldPanelView.TIME_DIAL_ID + "-minute");
                var tickBox = textBoxById(WorldPanelView.TIME_DIAL_ID + "-ticks");
                var root = uiRoot();
                if (dial == null || hourBox == null || minuteBox == null || tickBox == null || root == null) {
                    worldDialSeen = "dial " + (dial != null) + ", hour box " + (hourBox != null) + ", minute box "
                        + (minuteBox != null) + ", tick box " + (tickBox != null) + ", screen " + (root != null);
                    return;
                }
                String[] game = TimeDial.gameTimeLines();
                long gameTicks = MC.world == null ? -1 : MC.world.getTime();
                String shown = game == null ? "" : game[0].replaceAll("[^0-9]", "");
                long shownTicks = shown.isEmpty() ? -1 : Long.parseLong(shown);
                worldGameTimeSeen = game == null ? "no game time"
                    : "game time line " + (Math.abs(shownTicks - gameTicks) <= 40 ? "matches" : "is " + shownTicks + ", world " + gameTicks)
                        + (dial.gameTimeClearOfRing() ? ", clear of the ring" : ", over the ring " + Arrays.toString(dial.gameTimeBox()));
                // noon's colour: clear, rain, thunder — each darker, and greyer (the blue's lead over red shrinks)
                int[] noon = {TimeDial.skyAt(0, 0, 0, 0), TimeDial.skyAt(0, 1, 0, 0), TimeDial.skyAt(0, 1, 1, 0)};
                boolean greys = true;
                for (int k = 1; k < 3; k++) {
                    int a = noon[k - 1], b = noon[k];
                    greys &= (b & 0xFF) < (a & 0xFF) && ((b & 0xFF) - ((b >> 16) & 0xFF)) < ((a & 0xFF) - ((a >> 16) & 0xFF));
                }
                worldGameTimeSeen += greys ? "; the sky greys with rain and thunder"
                    : "; the sky doesn't grey: " + String.format("%06X %06X %06X", noon[0] & 0xFFFFFF, noon[1] & 0xFFFFFF, noon[2] & 0xFFFFFF);
                String wound = windDial(dial, 6000, 16, -3000);
                boolean focused = typeInto(root, hourBox, "25");
                String afterBad = hourBox.getText();
                typeInto(root, tickBox, "30000");
                typeInto(root, hourBox, "06");
                typeInto(root, minuteBox, "30");
                long typed = dial.shownTime();
                clickOn(dial, dial.arrowPoint(true, true));
                clickOn(dial, dial.arrowPoint(false, false));
                worldDialSeen = "wound back two turns: " + wound + "; hour box focused by the click " + focused
                    + ", after 25 it showed " + afterBad + ", after 30000, 06 and 30 " + typed + ", hour up and minute down"
                    + " -> " + dial.shownTime() + " " + TimeDial.clock(dial.shownTime());
            },
            () -> {
                WorldPanelView.setDialOpen(false);
                long now = onServer(server -> server.getOverworld().getTimeOfDay(), -1L);
                GuiEditorPackets.world("rule", "doDaylightCycle=" + worldCycleBefore);
                GuiEditorPackets.world("time", String.valueOf(worldTimeBefore));
                if (worldSidebarOpened && MC.currentScreen instanceof BuildPaliOwoMainScreen scr) {
                    scr.toggleRightSidebarCollapse();
                }
                boolean ok = now == 25484 && worldGameTimeSeen.equals("game time line matches, clear of the ring; the sky greys with rain and thunder") && worldDialSeen.contains("held at 0") && worldDialSeen.contains("focused by the click true")
                    && !worldDialSeen.contains("after 25 it showed 25") && worldDialSeen.contains("06 and 30 24500")
                    && worldDialSeen.endsWith("-> 25484 07:29");
                return (ok ? "PASS the dial's other inputs: " : "FAIL ") + worldDialSeen + "; the server's time " + now
                    + "; " + worldGameTimeSeen;
            }, 0));

        // 월드 속성: 블록과 플레이어 — Axiom 의 Block Drops / Block Gravity / Trample Farmland /
        //     Player Invulnerability. 월드 패널 레버 넷을 클릭해 규칙을 바꾸고 서버에서 결과를 본다: 흙을
        //     부숴도 아이템이 안 나오고, 공중의 모래가 그대로 있고, 10칸에서 떨어져도 농지가 흙이 안
        //     되고, 플레이어가 피해를 안 받는다. 규칙은 끝나면 원래대로 돌린다.
        //     (-PeditorTestFlag=rulesControl: 블록 규칙 버튼을 안 누른다 — 실패해야 한다)
        // 건축 보조 타일 — 레버 열 줄이 타일 격자가 됐다. 빠른 설치 타일을 화면으로 눌러 켜지고(끄고), 다시 눌러
        //     원래대로 돌아오는지 본다. 타일은 도크 아래쪽이라 먼저 스크롤해 보이게 한다.
        // 월드 단면 — 규칙마다 그림 속 사물. 상자(인벤토리 유지)·깃털(낙하 피해)·팬텀(불면증)·화약(몹 전리품)·
        //     덩굴(덩굴 번짐)을 화면으로 눌러 서버의 규칙이 바뀌는지 보고, 명령 블록을 눌러 서랍(레버 9 + 숫자 5)이
        //     열리는지 본다. 규칙은 끝나면 원래대로.
        // 하늘 시계 — 단면의 하늘이 시계다. 해를 정오에서 해질녘 자리까지 끌면 서버 시각이 12000 이 되고, 하늘 오른쪽
        //     위 비 아이콘을 누르면 비가 오고, 빈 하늘을 누르면 다이얼이 펼쳐졌다가 다시 누르면 접힌다. 끝나면 원래대로.
        CASES.add(new Case("world.sky_clock", 82,
            () -> {},
            () -> {
                worldTimeBefore = onServer(server -> server.getOverworld().getTimeOfDay(), 0L);
                worldCycleBefore = onServer(server -> server.getOverworld().getGameRules().getBoolean(GameRules.DO_DAYLIGHT_CYCLE), true);
                GuiEditorPackets.world("rule", "doDaylightCycle=false");
                GuiEditorPackets.world("time", "30000");   // noon of day 1
                WorldPanelView.setDialOpen(false);
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) { WorldPanelView.setDetail(null); scr.activateRightPanel(DockablePanel.PanelType.WORLD); }
                skyTicks = 0;
                skyStep = 0;
                skySeen = "";
            },
            () -> {},
            () -> {
                int t = ++skyTicks;
                var slice = findById(WorldSlice.class, WorldPanelView.SLICE_ID);
                var root = uiRoot();
                if (root == null || slice == null && skyStep != 3 && skyStep != 4) return t >= 160;
                if (skyStep == 3 || skyStep == 4) slice = null;   // the clock's screen is up: no picture to look at
                // one step at a time, each once the sky is on screen
                // the drag needs the sun on screen (at sunset it's down by the land), the clicks only the sky
                boolean seen = slice == null || inView(slice, slice.skyPoint()) && (skyStep != 0 || inView(slice, slice.sunPoint()))
                    && (skyStep != 1 || inView(slice, slice.weatherPoint(1)));
                if (!seen) {
                    if (t % 5 == 0) scrollIntoView(slice);
                    return t >= 160;
                }
                if (skyStep == 0 && t >= 8) {   // the sun, pressed where it is and dragged to sunset
                    int[] from = slice.sunPoint();
                    boolean down = root.onMouseDown(slice.x() + from[0], slice.y() + from[1], 0);
                    for (int k = 1; k <= 8; k++) {
                        int[] q = slice.sunPointAt(6000 + k * 750);
                        root.onMouseDrag(slice.x() + q[0], slice.y() + q[1], 0, 0, 0);
                    }
                    int[] to = slice.sunPointAt(12000);
                    root.onMouseUp(slice.x() + to[0], slice.y() + to[1], 0);
                    skySeen += "dragged (press " + down + ");";
                    skyStep = 1;
                    skyAt = t;
                } else if (skyStep == 1 && t >= skyAt + 10) {
                    clickOn(slice, slice.weatherPoint(1));          // rain
                    skySeen += "rain clicked;";
                    skyStep = 2;
                    skyAt = t;
                } else if (skyStep == 2 && t >= skyAt + 6) {
                    screenshot("editor-test-sky.png");              // sunset in the rain, for a look
                    clickOn(slice, slice.skyPoint());               // unfold the dial
                    skyStep = 3;
                    skyAt = t;
                } else if (skyStep == 3 && t >= skyAt + 6) {
                    var header = findById(DetailHeader.class, WorldPanelView.CLOCK_HEADER_ID);
                    if (header == null || !inView(header, header.backPoint())) {
                        if (header != null && t % 5 == 0) scrollToTop(header);
                        if (header == null) {
                            skySeen += "no clock screen;";
                            skyStep = 5;
                        }
                        return t >= 160;
                    }
                    screenshot("editor-test-sky-dial.png");         // the clock's screen, in the picture's place
                    skySeen += "dial " + (findById(TimeDial.class, WorldPanelView.TIME_DIAL_ID) != null ? "unfolded" : "missing") + ";";
                    clickOn(header, header.backPoint());            // ← back to the picture
                    skyStep = 4;
                    skyAt = t;
                } else if (skyStep == 4 && t >= skyAt + 6) {
                    skySeen += "dial " + (findById(TimeDial.class, WorldPanelView.TIME_DIAL_ID) == null
                        && findById(WorldSlice.class, WorldPanelView.SLICE_ID) != null ? "folded" : "still there") + ";";
                    skyStep = 5;
                }
                return skyStep == 5 || t >= 160;
            },
            () -> {
                long tod = onServer(server -> server.getOverworld().getTimeOfDay(), -1L);
                boolean raining = onServer(server -> server.getOverworld().isRaining(), false);
                GuiEditorPackets.world("weather", "clear");
                GuiEditorPackets.world("rule", "doDaylightCycle=" + worldCycleBefore);
                GuiEditorPackets.world("time", String.valueOf(worldTimeBefore));
                WorldPanelView.setDialOpen(false);
                boolean ok = tod == 36000 && raining && skySeen.contains("dial unfolded;") && skySeen.contains("dial folded;");
                return (ok ? "PASS the sun dragged from noon to sunset set 36000 (day 1, 12000); the sky's rain icon made it rain;"
                        + " the open sky unfolded the dial and folded it again" : "FAIL time " + tod + " raining " + raining + " " + skySeen);
            }, 0));

        // 침대 세부 화면 — 단면의 침대를 누르면 그림 자리에 세부 화면이 뜬다. 스폰 반경 칸에 12+Enter, 스폰 청크 반경 ▲,
        //     팬텀(불면증) 클릭이 서버 규칙을 바꾸고, ← 를 누르면 단면이 돌아온다. 규칙은 끝나면 원래대로.
        CASES.add(new Case("world.bed_detail", 113,
            () -> {},
            () -> {
                bedBefore.clear();
                onServer(sv -> {
                    var rules = sv.getOverworld().getGameRules();
                    bedBefore.put("spawnRadius", rules.getInt(GameRules.SPAWN_RADIUS));
                    bedBefore.put("spawnChunkRadius", rules.getInt(GameRules.SPAWN_CHUNK_RADIUS));
                    bedBefore.put("doInsomnia", rules.getBoolean(GameRules.DO_INSOMNIA) ? 1 : 0);
                    return true;
                }, false);
                WorldPanelView.setDetail(null);
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) { WorldPanelView.setDetail(null); scr.activateRightPanel(DockablePanel.PanelType.WORLD); }
                bedTicks = 0;
                bedStep = 0;
                bedSeen = "";
            },
            () -> {},
            () -> {
                int t = ++bedTicks;
                var root = uiRoot();
                if (root == null) return t >= 160;
                var slice = findById(WorldSlice.class, WorldPanelView.SLICE_ID);
                var screen = findById(DetailScreen.class, WorldPanelView.DETAIL_ID);
                if (bedStep == 0) {   // the bed in the picture
                    if (slice == null || !inView(slice, slice.spotPoint("bed"))) {
                        if (t % 5 == 0) scrollPointIntoView(slice, slice == null ? null : slice.spotPoint("bed"));
                        if (t == 158) screenshot("editor-test-bed-stuck.png");
                        if (t == 159) bedSeen += "bed never on screen (picture " + (slice == null ? "missing" : "at " + slice.x() + "," + slice.y()
                            + " " + slice.width() + "x" + slice.height()) + ", detail " + (screen != null) + ");";
                        return t >= 160;
                    }
                    clickOn(slice, slice.spotPoint("bed"));
                    bedStep = 1;
                    bedAt = t;
                } else if (bedStep == 1 && t >= bedAt + 4) {
                    var box = textBoxById(WorldPanelView.DETAIL_ID + "-spawnRadius");
                    if (screen == null || box == null) {
                        bedSeen += "no detail screen;";
                        return true;
                    }
                    if (!inView(screen, screen.arrowPoint("spawnChunkRadius", true)) || !inView(screen, screen.togglePoint("insomnia"))) {
                        if (t % 5 == 0) scrollToTop(screen);
                        if (t == 159) bedSeen += "the screen's boxes never on screen;";
                        return t >= 160;
                    }
                    // every rule reached the client (the payload held 32, which cut off the "s" rules)
                    var chunkBox = textBoxById(WorldPanelView.DETAIL_ID + "-spawnChunkRadius");
                    if (chunkBox == null || chunkBox.getText().isEmpty()) bedSeen += "the spawn chunk box was empty;";
                    typeInto(root, box, "12");
                    clickOn(screen, screen.arrowPoint("spawnChunkRadius", true));
                    clickOn(screen, screen.togglePoint("insomnia"));
                    bedSeen += "typed, stepped, toggled;";
                    bedStep = 2;
                    bedAt = t;
                } else if (bedStep == 2 && t >= bedAt + 10) {
                    if (screen == null || !inView(screen, screen.backPoint())) {
                        if (t % 5 == 0) scrollToTop(screen);
                        return t >= 160;
                    }
                    screenshot("editor-test-bed.png");   // the bed's screen after the changes, for a look
                    clickOn(screen, screen.backPoint());
                    bedStep = 3;
                    bedAt = t;
                } else if (bedStep == 3 && t >= bedAt + 4) {
                    bedSeen += (slice != null && screen == null ? "picture back;" : "still the screen;");
                    return true;
                }
                return t >= 160;
            },
            () -> {
                int radius = onServer(sv -> sv.getOverworld().getGameRules().getInt(GameRules.SPAWN_RADIUS), -1);
                int chunks = onServer(sv -> sv.getOverworld().getGameRules().getInt(GameRules.SPAWN_CHUNK_RADIUS), -1);
                boolean insomnia = onServer(sv -> sv.getOverworld().getGameRules().getBoolean(GameRules.DO_INSOMNIA), false);
                int chunksBefore = bedBefore.getOrDefault("spawnChunkRadius", 2);
                boolean insomniaBefore = bedBefore.getOrDefault("doInsomnia", 1) == 1;
                GuiEditorPackets.world("rule", "spawnRadius=" + bedBefore.getOrDefault("spawnRadius", 10));
                GuiEditorPackets.world("rule", "spawnChunkRadius=" + chunksBefore);
                GuiEditorPackets.world("rule", "doInsomnia=" + insomniaBefore);
                WorldPanelView.setDetail(null);
                boolean ok = !bedSeen.contains("empty") && radius == 12 && chunks == chunksBefore + 1 && insomnia != insomniaBefore && bedSeen.endsWith("picture back;");
                return (ok ? "PASS the bed's screen: 12 typed set the spawn radius, ▲ took the spawn chunks to " + chunks
                        + ", the phantom flipped insomnia, and ← brought the picture back"
                        : "FAIL radius " + radius + " chunks " + chunksBefore + "->" + chunks + " insomnia " + insomniaBefore + "->" + insomnia + " " + bedSeen);
            }, 0));

        // 경작지 세부 화면 — 단면의 경작지를 누르면 밭 화면이 뜬다. 랜덤 틱 속도 칸에 30+Enter, 눈 쌓임 ▲, 덩굴 클릭이
        //     서버 규칙을 바꾸고, ← 뒤 단면의 눈을 누르면 같은 화면이 뜬다. 규칙은 끝나면 원래대로.
        CASES.add(new Case("world.farm_detail", 113,
            () -> {},
            () -> {
                farmBefore.clear();
                onServer(sv -> {
                    var rules = sv.getOverworld().getGameRules();
                    farmBefore.put("randomTickSpeed", rules.getInt(GameRules.RANDOM_TICK_SPEED));
                    farmBefore.put("snowAccumulationHeight", rules.getInt(GameRules.SNOW_ACCUMULATION_HEIGHT));
                    farmBefore.put("doVinesSpread", rules.getBoolean(GameRules.DO_VINES_SPREAD) ? 1 : 0);
                    return true;
                }, false);
                WorldPanelView.setDetail(null);
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) { WorldPanelView.setDetail(null); scr.activateRightPanel(DockablePanel.PanelType.WORLD); }
                farmTicks = 0;
                farmStep = 0;
                farmSeen = "";
            },
            () -> {},
            () -> {
                int t = ++farmTicks;
                var root = uiRoot();
                if (root == null) return t >= 200;
                var slice = findById(WorldSlice.class, WorldPanelView.SLICE_ID);
                var screen = findById(DetailScreen.class, WorldPanelView.DETAIL_ID);
                if (farmStep == 0 || farmStep == 4) {   // the farmland (then the snow) in the picture
                    String spot = farmStep == 0 ? "ticks" : "snow";
                    if (slice == null || !inView(slice, slice.spotPoint(spot))) {
                        if (t % 5 == 0) scrollPointIntoView(slice, slice == null ? null : slice.spotPoint(spot));
                        return t >= 200;
                    }
                    clickOn(slice, slice.spotPoint(spot));
                    farmStep++;
                    farmAt = t;
                } else if (farmStep == 1 && t >= farmAt + 4) {
                    var box = textBoxById(WorldPanelView.DETAIL_ID + "-randomTickSpeed");
                    if (screen == null || box == null) {
                        farmSeen += "no field screen;";
                        return true;
                    }
                    if (!inView(screen, screen.togglePoint("vines"))) {
                        if (t % 5 == 0) scrollToTop(screen);
                        return t >= 200;
                    }
                    typeInto(root, box, "30");
                    clickOn(screen, screen.togglePoint("vines"));
                    farmStep = 2;
                    farmAt = t;
                } else if (farmStep == 2 && t >= farmAt + 4) {
                    if (screen == null) {
                        farmSeen += "no field screen;";
                        return true;
                    }
                    int[] snowArrow = screen.arrowPoint("snowAccumulationHeight", true);
                    if (!inView(screen, snowArrow)) {
                        if (t % 5 == 0) scrollPointIntoView(screen, snowArrow);
                        return t >= 200;
                    }
                    clickOn(screen, snowArrow);
                    farmSeen += "typed, stepped, toggled;";
                    farmStep = 3;
                    farmAt = t;
                } else if (farmStep == 3 && t >= farmAt + 10) {
                    if (screen == null || !inView(screen, screen.backPoint())) {
                        if (t % 5 == 0) scrollToTop(screen);
                        return t >= 200;
                    }
                    screenshot("editor-test-farm.png");   // the field after the changes, for a look
                    clickOn(screen, screen.backPoint());
                    farmStep = 4;
                    farmAt = t;
                } else if (farmStep == 5 && t >= farmAt + 4) {
                    farmSeen += (screen != null ? "the snow opened the field;" : "the snow opened nothing;");
                    if (screen != null && inView(screen, screen.backPoint())) clickOn(screen, screen.backPoint());
                    return true;
                }
                return t >= 200;
            },
            () -> {
                int speed = onServer(sv -> sv.getOverworld().getGameRules().getInt(GameRules.RANDOM_TICK_SPEED), -1);
                int snow = onServer(sv -> sv.getOverworld().getGameRules().getInt(GameRules.SNOW_ACCUMULATION_HEIGHT), -1);
                boolean vines = onServer(sv -> sv.getOverworld().getGameRules().getBoolean(GameRules.DO_VINES_SPREAD), false);
                int snowBefore = farmBefore.getOrDefault("snowAccumulationHeight", 1);
                boolean vinesBefore = farmBefore.getOrDefault("doVinesSpread", 1) == 1;
                GuiEditorPackets.world("rule", "randomTickSpeed=" + farmBefore.getOrDefault("randomTickSpeed", 3));
                GuiEditorPackets.world("rule", "snowAccumulationHeight=" + snowBefore);
                GuiEditorPackets.world("rule", "doVinesSpread=" + vinesBefore);
                WorldPanelView.setDetail(null);
                boolean ok = speed == 30 && snow == Math.min(8, snowBefore + 1) && vines != vinesBefore
                    && farmSeen.contains("the snow opened the field;");
                return (ok ? "PASS the field's screen: 30 typed set the random tick speed, ▲ took the snow to " + snow
                        + ", the vines flipped, and the snow in the picture opened the same screen"
                        : "FAIL speed " + speed + " snow " + snowBefore + "->" + snow + " vines " + vinesBefore + "->" + vines + " " + farmSeen);
            }, 0));

        // 몹 세부 화면 — 단면의 ▾(몹)를 누르면 몹 화면: 몹 밀집 칸에 30+Enter, 순찰대 생성 레버가 서버 규칙을 바꾼다.
        //     몹·명령 블록·스티브 화면을 한 장씩 찍어 둔다. 규칙은 끝나면 원래대로.
        CASES.add(new Case("world.mob_detail", 113,
            () -> {},
            () -> {
                mobCrammingBefore = onServer(sv -> sv.getOverworld().getGameRules().getInt(GameRules.MAX_ENTITY_CRAMMING), 24);
                mobPatrolBefore = onServer(sv -> sv.getOverworld().getGameRules().getBoolean(GameRules.DO_PATROL_SPAWNING), true);
                { WorldPanelView.setDetail(null); if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) scr.activateRightPanel(DockablePanel.PanelType.WORLD); }
                mobTicks = 0;
                mobStep = 0;
                mobSeen = "";
            },
            () -> {},
            () -> {
                int t = ++mobTicks;
                var root = uiRoot();
                if (root == null) return t >= 240;
                var slice = findById(WorldSlice.class, WorldPanelView.SLICE_ID);
                var screen = findById(DetailScreen.class, WorldPanelView.DETAIL_ID);
                if (mobStep == 0) {   // the mob mark in the picture
                    if (slice == null || !inView(slice, slice.spotPoint("mobs"))) {
                        if (t % 5 == 0) scrollPointIntoView(slice, slice == null ? null : slice.spotPoint("mobs"));
                        return t >= 240;
                    }
                    clickOn(slice, slice.spotPoint("mobs"));
                    mobStep = 1;
                    mobAt = t;
                } else if (mobStep == 1 && t >= mobAt + 4) {
                    var box = textBoxById(WorldPanelView.DETAIL_ID + "-maxEntityCramming");
                    if (screen == null || box == null) {
                        mobSeen += "no mob screen;";
                        return true;
                    }
                    if (!inView(screen, screen.platePoint("maxEntityCramming"))) {
                        if (t % 5 == 0) scrollToTop(screen);
                        return t >= 240;
                    }
                    screenshot("editor-test-mobs.png");
                    typeInto(root, box, "30");
                    var lever = findButton(Text.translatable("gamerule.doPatrolSpawning").getString());
                    if (lever != null) lever.onPress();
                    mobSeen += "typed, lever " + (lever != null) + ";";
                    mobStep = 2;
                    mobAt = t;
                } else if (mobStep == 2 && t >= mobAt + 6) {   // the command block's and Steve's screens, for a look
                    WorldPanelView.setDetail("server");
                    if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) scr.activateRightPanel(DockablePanel.PanelType.WORLD);
                    mobStep = 3;
                    mobAt = t;
                } else if (mobStep == 3 && t >= mobAt + 4) {
                    if (screen != null) scrollToTop(screen);
                    mobStep = 4;
                    mobAt = t;
                } else if (mobStep == 4 && t >= mobAt + 6) {
                    screenshot("editor-test-server.png");
                    mobStep = 40;   // then its levers, scrolled down to the panel's foot
                    mobAt = t;
                    scrollPointIntoView(slice, slice.spotPoint("server"));
                } else if (mobStep == 40 && t >= mobAt + 8) {
                    screenshot("editor-test-server-levers.png");
                    WorldPanelView.setDetail("steve");
                    if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) scr.activateRightPanel(DockablePanel.PanelType.WORLD);
                    mobStep = 5;
                    mobAt = t;
                } else if (mobStep == 5 && t >= mobAt + 4) {
                    if (screen != null) scrollToTop(screen);
                    mobStep = 6;
                    mobAt = t;
                } else if (mobStep == 6 && t >= mobAt + 6) {
                    screenshot("editor-test-steve.png");
                    return true;
                }
                return t >= 240;
            },
            () -> {
                int cramming = onServer(sv -> sv.getOverworld().getGameRules().getInt(GameRules.MAX_ENTITY_CRAMMING), -1);
                boolean patrol = onServer(sv -> sv.getOverworld().getGameRules().getBoolean(GameRules.DO_PATROL_SPAWNING), mobPatrolBefore);
                GuiEditorPackets.world("rule", "maxEntityCramming=" + mobCrammingBefore);
                GuiEditorPackets.world("rule", "doPatrolSpawning=" + mobPatrolBefore);
                WorldPanelView.setDetail(null);
                boolean ok = cramming == 30 && patrol != mobPatrolBefore;
                return (ok ? "PASS the mobs' screen: 30 typed set max entity cramming, its lever flipped patrol spawning"
                        : "FAIL cramming " + cramming + " patrol " + mobPatrolBefore + "->" + patrol + " " + mobSeen);
            }, 0));

        CASES.add(new Case("world.slice_rules", 113,
            () -> {},
            () -> {
                sliceTicks = 0;
                sliceSeen = "";
                sliceBefore.clear();
                onServer(sv -> {
                    var rules = sv.getOverworld().getGameRules();
                    for (String r : SLICE_RULES) {
                        sliceBefore.put(r, rules.getBoolean(new GameRules.Key<GameRules.BooleanRule>(r, GameRules.Category.MISC)));
                    }
                    return true;
                }, false);
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) { WorldPanelView.setDetail(null); scr.activateRightPanel(DockablePanel.PanelType.WORLD); }
            },
            () -> {},
            () -> {
                int t = ++sliceTicks;
                var slice = findById(WorldSlice.class, WorldPanelView.SLICE_ID);
                if (slice == null && !sliceSeen.contains("server-open")) return t >= 160;   // (the command block's screen replaces it)
                if (t % 5 == 1) {   // the next thing not yet clicked into the middle (the picture is taller than the dock)
                    for (String r : SLICE_RULES) {
                        if (!sliceSeen.contains(r + ";")) {
                            scrollPointIntoView(slice, slice.spotPoint(spotId(r)));
                            break;
                        }
                    }
                }
                // each rule's thing, once it's on screen; then the command block twice (open, look, fold)
                for (String r : SLICE_RULES) {
                    String id = spotId(r);
                    if (!sliceSeen.contains(r + ";") && inView(slice, slice.spotPoint(id)) && t > 6) {
                        boolean was = BuildPaliPanelDropdownHeader.isDropdownOpen();
                        int[] sp = slice.spotPoint(id);
                        clickOn(slice, sp);
                        sliceSeen += r + ";";
                        if (!was && BuildPaliPanelDropdownHeader.isDropdownOpen())
                            sliceSeen += "MENU OPENED by " + r + " at " + (slice.x() + sp[0]) + "," + (slice.y() + sp[1]) + " under " + ToolCases.whatIsUnder(slice.x() + sp[0], slice.y() + sp[1]) + ";";
                    }
                }
                boolean allClicked = Arrays.stream(SLICE_RULES).allMatch(r -> sliceSeen.contains(r + ";"));
                if (allClicked && !sliceSeen.contains("server-open") && !inView(slice, slice.spotPoint("server")) && t % 5 == 3) {
                    // the command block is at the picture's foot: scroll to the drawer under it
                    scrollPointIntoView(slice, slice.spotPoint("server"));
                }
                if (allClicked && !sliceSeen.contains("server-open") && inView(slice, slice.spotPoint("server"))) {
                    int[] sp = slice.spotPoint("server");
                    clickOn(slice, sp);
                    sliceSeen += "server-open;";
                    if (BuildPaliPanelDropdownHeader.isDropdownOpen()) sliceSeen += "MENU OPENED by the open click at " + (slice.x() + sp[0]) + "," + (slice.y() + sp[1]) + " under " + ToolCases.whatIsUnder(slice.x() + sp[0], slice.y() + sp[1]) + ";";
                    return false;
                }
                if (sliceSeen.contains("server-open") && !sliceSeen.contains("drawer:")) {
                    int numbers = 0;
                    for (String r : new String[]{"maxCommandChainLength", "maxCommandForkCount", "commandModificationBlockLimit",
                            "playersNetherPortalDefaultDelay", "playersNetherPortalCreativeDelay"}) {
                        if (textBoxById(WorldPanelView.DETAIL_ID + "-" + r) != null) numbers++;
                    }
                    int levers = 0;
                    for (String r : new String[]{"commandBlockOutput", "sendCommandFeedback", "logAdminCommands", "reducedDebugInfo",
                            "announceAdvancements", "showDeathMessages", "globalSoundEvents", "spectatorsGenerateChunks",
                            "disableElytraMovementCheck"}) {
                        if (findButton(Text.translatable("gamerule." + r).getString()) != null) levers++;
                    }
                    sliceSeen += "drawer:" + levers + "+" + numbers + ";";
                }
                if (sliceSeen.contains("drawer:") && !sliceSeen.contains("folded")) {
                    // back to the picture with the screen's ←, once it's on screen
                    var screen = findById(DetailScreen.class, WorldPanelView.DETAIL_ID);
                    if (screen == null || !inView(screen, screen.backPoint())) {
                        if (t % 5 == 0) scrollToTop(screen);
                        return t >= 160;
                    }
                    clickOn(screen, screen.backPoint());
                    sliceSeen += "folded;";
                    if (BuildPaliPanelDropdownHeader.isDropdownOpen()) sliceSeen += "MENU OPENED by the fold click;";
                }
                return sliceSeen.contains("folded;") || t >= 160;
            },
            () -> {
                StringBuilder wrong = new StringBuilder();
                for (String r : SLICE_RULES) {
                    boolean before = sliceBefore.getOrDefault(r, false);
                    boolean now = onServer(sv -> sv.getOverworld().getGameRules()
                        .getBoolean(new GameRules.Key<GameRules.BooleanRule>(r, GameRules.Category.MISC)), before);
                    if (now == before) wrong.append(' ').append(r).append(" stayed ").append(now);
                    GuiEditorPackets.world("rule", r + "=" + before);
                }
                boolean drawer = sliceSeen.contains("drawer:9+5;");
                boolean ok = wrong.isEmpty() && drawer && !sliceSeen.contains("MENU OPENED");
                return (ok ? "PASS five rules flipped by clicks on their things in the picture, and the command block's screen"
                        + " held 9 levers and 5 number boxes" : "FAIL" + wrong + " seen " + sliceSeen);
            }, 0));

        CASES.add(new Case("world.capability_tiles", 113,
            () -> {},
            () -> {
                capTicks = 0;
                capClicks = 0;
                capSeen = "";
                capBefore = CapabilityState.fastPlace;
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) { WorldPanelView.setDetail(null); scr.activateRightPanel(DockablePanel.PanelType.WORLD); }
            },
            () -> {},
            () -> {
                int t = ++capTicks;
                var grid = findById(RuleTileGrid.class, WorldPanelView.CAP_GRID_ID);
                if (grid == null) {   // the aids are in Steve's drawer under the picture: open it, as a click on him does
                    var slice = findById(WorldSlice.class, WorldPanelView.SLICE_ID);
                    if (slice != null && inView(slice, slice.spotPoint("steve"))) {
                        if (t % 4 == 0) clickOn(slice, slice.spotPoint("steve"));
                    } else if (t % 5 == 0) {
                        scrollPointIntoView(slice, slice == null ? null : slice.spotPoint("steve"));
                    }
                    return t >= 80;
                }
                if (!inView(grid, grid.tilePoint("fast_place"))) {
                    if (t % 5 == 0) scrollIntoView(grid);
                    return t >= 80;
                }
                if (capClicks < 2 && t % 2 == 0) {      // two clicks, a tick apart
                    clickOn(grid, grid.tilePoint("fast_place"));
                    capSeen += (capSeen.isEmpty() ? "" : " -> ") + grid.tileOn("fast_place");
                    capClicks++;
                    if (capClicks == 1) screenshot("editor-test-caps.png");   // fast place on, for a look
                }
                return capClicks >= 2;
            },
            () -> {
                boolean now = CapabilityState.fastPlace;
                boolean ok = capSeen.equals(!capBefore + " -> " + capBefore) && now == capBefore;
                if (now != capBefore) CapabilityState.fastPlace = capBefore;
                return (ok ? "PASS the fast-place tile flipped the aid and flipped it back: " : "FAIL ")
                    + capBefore + " -> " + capSeen + (ok ? "" : " (now " + now + ")");
            }, 0));

        CASES.add(new Case("world.block_rules", 113,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(113).add(5, 1, 5));
                GuiEditorPackets.selectPos(2, regionMin(113).add(5, 1, 5));
                GuiEditorPackets.op("set", "farmland[moisture=7]");   // wet: a random tick dries it, never turns it to dirt
                rulesInvulnBefore = onServer(sv -> sv.getPlayerManager().getPlayer(MC.player.getUuid())
                    .isInvulnerableTo(sv.getOverworld().getDamageSources().generic()), true);
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) {
                    // activateRightPanel opens the dock (also one the layout hid); flipping the user's
                    // collapse here left it shut for the cases after
                    worldSidebarOpened = false;
                    { WorldPanelView.setDetail(null); scr.activateRightPanel(DockablePanel.PanelType.WORLD); }
                }
            },
            () -> {
                boolean control = Boolean.getBoolean("buildpali.editorTest.rulesControl");
                rulesPressed = 0;
                rulesTicks = 0;
                rulesClicked = false;
                rulesSeen = "";
                rulesVersionAtAct = WorldRuleStore.version();
                // the picture into view; its things are clicked a few ticks on, once the scroll has got there
                scrollIntoView(findById(WorldSlice.class, WorldPanelView.SLICE_ID));
            },
            () -> {
                // bring the picture into view for the screenshot the check takes
                scrollIntoView(findById(WorldSlice.class, WorldPanelView.SLICE_ID));
                onServer(sv -> {
                    var w = sv.getOverworld();
                    var sp = sv.getPlayerManager().getPlayer(MC.player.getUuid());
                    BlockPos r = regionMin(113);
                    w.setBlockState(r.add(2, 1, 2), Blocks.DIRT.getDefaultState());
                    w.breakBlock(r.add(2, 1, 2), true);
                    // count the drop now: the region floats, so an item would fall out of any box by verify time
                    var items = w.getEntitiesByClass(ItemEntity.class,
                        new Box(r.add(2, 1, 2)).expand(2), e -> true);
                    rulesDrops = items.size();
                    items.forEach(Entity::discard);
                    w.setBlockState(r.add(8, 6, 8), Blocks.SAND.getDefaultState());
                    BlockPos f = r.add(5, 1, 5);
                    var farm = w.getBlockState(f);
                    farm.getBlock().onLandedUpon(w, farm, f, sp, 10f);
                    return true;
                }, false);
            },
            () -> {
                int t = ++rulesTicks;
                var grid = findById(WorldSlice.class, WorldPanelView.SLICE_ID);
                // the picture is taller than the dock: each thing is clicked once it is on screen, scrolling between them
                // (a click through the screen, as a player flips it: the panel asked for the rules when it opened, so
                // each thing must already show the other side)
                boolean control = Boolean.getBoolean("buildpali.editorTest.rulesControl");
                boolean scrolled = false;
                for (String[] b : RULE_LEVERS) {
                    if (grid == null || t < 6 || rulesSeen.contains(b[0] + ";")) continue;
                    if (control && !b[0].endsWith("Invulnerability")) {
                        rulesSeen += b[0] + ";";
                        continue;
                    }
                    int[] p = grid.spotPoint(spotId(b[0]));
                    if (p == null || !inView(grid, p)) {
                        if (!scrolled && t % 5 == 0) scrollPointIntoView(grid, p);
                        scrolled = true;
                        continue;
                    }
                    Boolean on = grid.spotOn(spotId(b[0]));
                    if (on != null && on != Boolean.parseBoolean(b[1])) {
                        clickOn(grid, p);
                        rulesPressed++;
                    }
                    rulesSeen += b[0] + ";";
                }
                rulesClicked = Arrays.stream(RULE_LEVERS).allMatch(b -> rulesSeen.contains(b[0] + ";"));
                if (!rulesClicked) return t >= 120;
                return serverHas(regionMin(113).add(5, 1, 5), "minecraft:farmland")
                    && onServer(sv -> ruleOn(sv, "buildpaliPlayerInvulnerability"), false);
            },
            () -> {
                BlockPos r = regionMin(113);
                int drops = rulesDrops;
                boolean sandStayed = serverHas(r.add(8, 6, 8), "minecraft:sand");
                boolean farmKept = serverHas(r.add(5, 1, 5), "minecraft:farmland");
                boolean invuln = onServer(sv -> sv.getPlayerManager().getPlayer(MC.player.getUuid())
                    .isInvulnerableTo(sv.getOverworld().getDamageSources().generic()), false);
                // the levers show what the server answered after the change
                boolean answered = WorldRuleStore.version() > rulesVersionAtAct;
                StringBuilder leverWrong = new StringBuilder();
                var grid = findById(WorldSlice.class, WorldPanelView.SLICE_ID);
                for (String[] b : RULE_LEVERS) {
                    Boolean on = grid == null ? null : grid.spotOn(spotId(b[0]));
                    if (on == null || on != Boolean.parseBoolean(b[1])) {
                        leverWrong.append(' ').append(b[0]).append('=').append(grid == null ? "missing" : on);
                    }
                }
                screenshot("editor-test-levers.png");
                // put the world back: rules, the sand (placed outside history), stray drops
                for (String rule : new String[]{"doTileDrops=true", "buildpaliDoBlockGravity=true",
                        "buildpaliDoTrampleFarmland=true", "buildpaliPlayerInvulnerability=false"}) {
                    GuiEditorPackets.world("rule", rule);
                }
                onServer(sv -> {
                    var w = sv.getOverworld();
                    for (var e : w.getEntitiesByClass(ItemEntity.class, new Box(r).expand(12), e -> true)) e.discard();
                    for (var e : w.getEntitiesByClass(FallingBlockEntity.class, new Box(r).expand(12), e -> true)) e.discard();
                    for (int y = 0; y <= 7; y++) {
                        if (w.getBlockState(r.add(8, y, 8)).isOf(Blocks.SAND)) w.setBlockState(r.add(8, y, 8), Blocks.AIR.getDefaultState());
                    }
                    return true;
                }, false);
                if (worldSidebarOpened
                        && MC.currentScreen instanceof BuildPaliOwoMainScreen scr) {
                    scr.toggleRightSidebarCollapse();
                }
                return (rulesPressed == 4 && drops == 0 && sandStayed && farmKept && !rulesInvulnBefore && invuln
                        && answered && leverWrong.isEmpty())
                    ? "PASS four things in the World panel picture clicked: broken dirt dropped nothing, floating sand stayed, a 10-block"
                        + " landing left the farmland, the player became invulnerable (was not before), and each lever"
                        + " shows the server's answer"
                    : "FAIL flipped=" + rulesPressed + "/4 drops=" + drops + " sandStayed=" + sandStayed
                        + " farmlandKept=" + farmKept + " invulnerable " + rulesInvulnBefore + " -> " + invuln
                        + " serverAnswered=" + answered + " leversWrong:" + (leverWrong.isEmpty() ? " none" : leverWrong);
            }, 1));

    }
}
