package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import java.util.stream.Collectors;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.*;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 * 상단바 실시간 자동완성 드롭다운 관리자.
 *
 * <h3>접두사 모드 (VSCode Ctrl+Shift+P 스타일)</h3>
 * <ul>
 *   <li>{@code >}  — 명령 실행 (기본 모드)</li>
 *   <li>{@code @}  — 패널/도구 즉시 이동</li>
 *   <li>{@code :}  — 좌표 텔레포트  (예: {@code :100 64 200})</li>
 *   <li>{@code #}  — 스키매틱 검색  (예: {@code #my_castle})</li>
 *   <li>(없음)     — fallback 통합 퍼지 검색</li>
 * </ul>
 *
 * 퍼지 매칭 + MRU 히스토리 우선 정렬이 적용된다.
 */
public class BuildPaliCommandDropdownManager {

    // ── 모드 enum ─────────────────────────────────────────────────────────────
    public enum PaletteMode { DEFAULT, COMMAND, PANEL, COORD, SCHEMATIC }

    // ── 아이템 레코드 ──────────────────────────────────────────────────────────
    /**
     * @param label    표시 레이블
     * @param command  실행 커맨드
     * @param shortcut 단축키 힌트 텍스트 (빈 문자열이면 표시 안 함)
     * @param keywords 퍼지 검색 키워드 배열
     */
    public record DropdownItem(String label, String command, String shortcut, String[] keywords) {

        /** keywords-only 편의 생성자 (shortcut 없음). */
        public static DropdownItem of(String label, String command, String... keywords) {
            return new DropdownItem(label, command, "", keywords);
        }

        /** shortcut 포함 편의 팩토리. */
        public static DropdownItem withShortcut(String label, String command, String shortcut, String... keywords) {
            return new DropdownItem(label, command, shortcut, keywords);
        }

        /** 퍼지 매칭 점수 반환. {@code Integer.MIN_VALUE} = 미매칭 제외. */
        public int fuzzyScore(String query) {
            if (query == null || query.isEmpty()) return 0;
            String[] candidates = new String[keywords.length + 2];
            candidates[0] = label;
            candidates[1] = command;
            System.arraycopy(keywords, 0, candidates, 2, keywords.length);
            return FuzzyMatcher.scoreAny(query, candidates);
        }
    }

    private static List<DropdownItem> getAllDropdownItems() {
        return List.of(
            DropdownItem.of(Text.translatable("gui.dropdown.panel.ai").getString(), "jump:ai", "ai", "assistant", "generate", "bot"),
            DropdownItem.of(Text.translatable("gui.dropdown.panel.terrain").getString(), "jump:terrain", "terrain", "trn", "noise", "land"),
            DropdownItem.of(Text.translatable("gui.dropdown.panel.io").getString(), "jump:io", "io", "schem", "schematic", "litematica", "file"),
            DropdownItem.of(Text.translatable("gui.dropdown.panel.shape").getString(), "jump:shape", "shape", "sphere", "cylinder", "box", "cube"),
            DropdownItem.of(Text.translatable("gui.dropdown.panel.brush").getString(), "jump:brush", "brush", "smooth", "erode", "paint"),
            DropdownItem.of(Text.translatable("gui.dropdown.panel.nbt").getString(), "jump:nbt", "nbt", "tag", "data", "blockentity"),
            DropdownItem.of(Text.translatable("gui.dropdown.panel.creative").getString(), "jump:creative", "palette", "creative", "inv", "block", "gradient"),
            DropdownItem.of(Text.translatable("gui.dropdown.panel.settings").getString(), "jump:settings", "settings", "set", "config", "key", "theme"),
            DropdownItem.of(Text.translatable("gui.dropdown.panel.hist").getString(), "jump:hist", "history", "hist", "undo", "redo"),
            DropdownItem.of(Text.translatable("gui.dropdown.tool.sculpt").getString(), "tool:sculpt", "sculpt", "carve", "mold"),
            DropdownItem.of(Text.translatable("gui.dropdown.tool.extrude").getString(), "tool:extrude", "extrude", "pull", "push", "face"),
            DropdownItem.of(Text.translatable("gui.dropdown.tool.smooth").getString(), "tool:smooth", "smooth", "flat", "even"),
            DropdownItem.of(Text.translatable("gui.dropdown.tool.raise").getString(), "tool:raise", "raise", "up", "hill", "mountain"),
            DropdownItem.of(Text.translatable("gui.dropdown.tool.lower").getString(), "tool:lower", "lower", "down", "valley", "hole"),
            DropdownItem.of(Text.translatable("gui.dropdown.panel.jobs").getString(), "jump:jobs", "jobs", "task", "queue", "sys", "perf", "threads"),
            DropdownItem.of(Text.translatable("gui.dropdown.nav.jumpto").getString(), "cmd:jumpto", "jumpto", "teleport", "tp", "jump"),
            DropdownItem.of(Text.translatable("gui.dropdown.nav.thru").getString(), "cmd:thru", "thru", "through", "wall", "pass"),
            DropdownItem.of(Text.translatable("gui.dropdown.nav.unstuck").getString(), "cmd:unstuck", "unstuck", "escape", "free"),
            DropdownItem.of(Text.translatable("gui.dropdown.nav.up").getString(), "cmd:up 5", "up", "ascend", "glass"),
            DropdownItem.of(Text.translatable("gui.dropdown.nav.ceil").getString(), "cmd:ceil", "ceil", "ceiling", "top"),
            DropdownItem.of(Text.translatable("gui.dropdown.sys.perf").getString(), "cmd:sys perf", "perf", "fps", "tps", "memory"),
            DropdownItem.of(Text.translatable("gui.dropdown.sys.threads").getString(), "cmd:sys threads", "threads", "cpu", "async"),
            DropdownItem.of(Text.translatable("gui.dropdown.sys.reload").getString(), "cmd:sys reload", "reload", "refresh", "config")
        );
    }


    private FlowLayout commandDropdownOverlay = null;
    private int dropdownSelectedIndex = 0;
    private final List<DropdownItem> currentDropdownMatches = new ArrayList<>();

    private FlowLayout currentRoot;
    private int currentScreenWidth;
    private Consumer<String> currentExecuteCallback;
    private PaletteMode currentMode = PaletteMode.DEFAULT;
    private String currentModeHint = "";

    // ── 접두사 파싱 ───────────────────────────────────────────────────────────

    /** 쿼리에서 모드와 정규화된 검색어를 추출한다. */
    private static String[] parseQuery(String raw) {
        if (raw == null || raw.isEmpty()) return new String[]{"DEFAULT", ""};
        String q = raw.trim();
        if (q.startsWith(">"))  return new String[]{"COMMAND",   q.substring(1).trim()};
        if (q.startsWith("@"))  return new String[]{"PANEL",     q.substring(1).trim()};
        if (q.startsWith(":"))  return new String[]{"COORD",     q.substring(1).trim()};
        if (q.startsWith("#"))  return new String[]{"SCHEMATIC",  q.substring(1).trim()};
        return new String[]{"DEFAULT", q};
    }

    // ── 공개 API ──────────────────────────────────────────────────────────────

    public void updateDropdown(FlowLayout root, int screenWidth, String query, Consumer<String> onCommandExecute) {
        this.currentRoot = root;
        this.currentScreenWidth = screenWidth;
        this.currentExecuteCallback = onCommandExecute;

        closeDropdown();

        String[] parsed = parseQuery(query);
        currentMode = PaletteMode.valueOf(parsed[0]);
        String q = parsed[1].toLowerCase();

        currentDropdownMatches.clear();

        // 1. 빈 입력 → 즐겨찾기 핀(★) 우선 표시 + 최근 히스토리(MRU)
        if (q.isEmpty()) {
            List<String> pinned = PaletteHistoryStore.getPinned();
            for (String cmd : pinned) {
                String pinLabel = Text.translatable("gui.dropdown.pin_prefix", cmd).getString();
                currentDropdownMatches.add(DropdownItem.withShortcut(pinLabel, cmd, "★", "pin", "fav"));
                if (currentDropdownMatches.size() >= 4) break;
            }

            List<String> recent = PaletteHistoryStore.getRecent();
            for (String cmd : recent) {
                if (PaletteHistoryStore.isPinned(cmd)) continue;
                String mruLabel = Text.translatable("gui.dropdown.recent_prefix", cmd).getString();
                currentDropdownMatches.add(DropdownItem.withShortcut(mruLabel, cmd, "Alt+↵"));
                if (currentDropdownMatches.size() >= 8) break;
            }
            // MRU/핀이 없으면 기본 목록 표시
            if (currentDropdownMatches.isEmpty()) {
                for (DropdownItem item : getAllDropdownItems()) {
                    currentDropdownMatches.add(item);
                    if (currentDropdownMatches.size() >= 6) break;
                }
            }
        } else if (currentMode == PaletteMode.COORD) {
            // : 모드 → 좌표 이동 전용 항목 생성
            currentDropdownMatches.add(DropdownItem.withShortcut(
                Text.translatable("gui.dropdown.coord_goto", q).getString(), ":tp " + q, "Enter", "tp", "teleport", "goto"));
        } else if (currentMode == PaletteMode.SCHEMATIC) {
            // # 모드 → 스키매틱 검색
            currentDropdownMatches.add(DropdownItem.withShortcut(
                Text.translatable("gui.dropdown.schematic_load", q).getString(), "jump:io|load:" + q, "Enter", "schem", "load"));

        } else {
            // @ 모드는 PANEL 목록만, DEFAULT/COMMAND는 ALL 목록에서 퍼지 검색
            List<DropdownItem> allItems = getAllDropdownItems();
            List<DropdownItem> pool = allItems;
            if (currentMode == PaletteMode.PANEL) {
                pool = allItems.stream()
                    .filter(it -> it.command().startsWith("jump:"))
                    .collect(Collectors.toList());
            } else if (currentMode == PaletteMode.COMMAND) {
                pool = allItems.stream()
                    .filter(it -> !it.command().startsWith("jump:"))
                    .collect(Collectors.toList());
            }

            // 퍼지 매칭 + 스코어 정렬
            record Scored(DropdownItem item, int score) {}
            List<Scored> scored = new ArrayList<>();
            for (DropdownItem item : pool) {
                int s = item.fuzzyScore(q);
                if (s > Integer.MIN_VALUE) scored.add(new Scored(item, s));
            }
            scored.sort(Comparator.comparingInt(Scored::score).reversed());
            for (Scored s : scored) {
                currentDropdownMatches.add(s.item());
                if (currentDropdownMatches.size() >= 6) break;
            }

            // 실시간 인자 위저드 (Argument Helper Wizard)
            if (q.startsWith("set ") || q.startsWith("fill ") || q.startsWith("replace ")) {
                String[] commonBlocks = {"stone", "oak_planks", "glass", "smooth_stone", "glowstone", "sea_lantern", "dirt"};
                String blockPrefix = q.contains(" ") ? q.substring(q.lastIndexOf(' ') + 1) : "";
                for (String block : commonBlocks) {
                    if (blockPrefix.isEmpty() || block.startsWith(blockPrefix)) {
                        String fullCmd = q.substring(0, q.lastIndexOf(' ') + 1) + block;
                        currentDropdownMatches.add(DropdownItem.withShortcut(Text.translatable("gui.dropdown.block_arg_suggest", block).getString(), fullCmd, "Tab/Enter"));
                        if (currentDropdownMatches.size() >= 8) break;
                    }
                }
            }
        }

        // 모드 힌트 텍스트
        currentModeHint = switch (currentMode) {
            case COMMAND   -> Text.translatable("gui.dropdown.mode.command").getString();
            case PANEL     -> Text.translatable("gui.dropdown.mode.panel").getString();
            case COORD     -> Text.translatable("gui.dropdown.mode.coord").getString();
            case SCHEMATIC -> Text.translatable("gui.dropdown.mode.schematic").getString();
            default        -> Text.translatable("gui.dropdown.mode.default").getString();
        };

        if (currentDropdownMatches.isEmpty()) {
            dropdownSelectedIndex = -1;
            return;
        }
        dropdownSelectedIndex = 0;
        renderDropdown();
    }

    public void navigate(int direction) {
        if (currentDropdownMatches.isEmpty()) return;
        dropdownSelectedIndex = (dropdownSelectedIndex + direction + currentDropdownMatches.size()) % currentDropdownMatches.size();
        renderDropdown();
    }

    public DropdownItem getSelectedItem() {
        if (dropdownSelectedIndex >= 0 && dropdownSelectedIndex < currentDropdownMatches.size()) {
            return currentDropdownMatches.get(dropdownSelectedIndex);
        }
        return null;
    }

    public boolean isOpen() {
        return commandDropdownOverlay != null && commandDropdownOverlay.parent() != null;
    }

    public void closeDropdown() {
        if (commandDropdownOverlay != null && commandDropdownOverlay.parent() != null) {
            commandDropdownOverlay.parent().removeChild(commandDropdownOverlay);
        }
        commandDropdownOverlay = null;
        dropdownSelectedIndex = -1;
    }

    private void renderDropdown() {
        if (currentRoot == null || currentDropdownMatches.isEmpty()) return;
        if (commandDropdownOverlay != null && commandDropdownOverlay.parent() != null) {
            commandDropdownOverlay.parent().removeChild(commandDropdownOverlay);
        }

        FlowLayout dropdownCard = Containers.verticalFlow(Sizing.fixed(440), Sizing.content());
        dropdownCard.surface(Surface.flat(0xF816161A));
        dropdownCard.padding(Insets.of(6));
        dropdownCard.gap(3);
        int posX = Math.max(0, (currentScreenWidth - 440) / 2);
        dropdownCard.positioning(Positioning.absolute(posX, 30));

        // ── 헤더: 모드 뱃지 + 힌트 텍스트 ──────────────────────────
        FlowLayout headerRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        headerRow.verticalAlignment(VerticalAlignment.CENTER);
        headerRow.gap(6);

        // 모드 컬러
        int modeColor = switch (currentMode) {
            case COMMAND   -> 0xFF4CAF50;
            case PANEL     -> 0xFF4A9EFF;
            case COORD     -> 0xFFFFD700;
            case SCHEMATIC -> 0xFFFF9800;
            default        -> 0xFF8A8A8E;
        };
        headerRow.child(Components.label(Text.literal("  " + currentModeHint))
                .color(Color.ofArgb(modeColor)));
        dropdownCard.child(headerRow);

        // ── 아이템 행 ────────────────────────────────────────────────
        for (int i = 0; i < currentDropdownMatches.size(); i++) {
            DropdownItem item = currentDropdownMatches.get(i);
            boolean isSelected = (i == dropdownSelectedIndex);
            boolean isPinned = PaletteHistoryStore.isPinned(item.command());

            // 아이템 행: 레이블 + 핀 토글 버튼 + 우측 단축키 힌트
            FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
            row.verticalAlignment(VerticalAlignment.CENTER);
            row.gap(4);

            // 선택 마커 + 레이블 버튼
            String markerLabel = (isSelected ? "▶ " : "   ") + item.label();
            var btn = Components.button(Text.literal(markerLabel), b -> {
                PaletteHistoryStore.push(item.command()); // MRU 기록
                closeDropdown();
                if (currentExecuteCallback != null) {
                    currentExecuteCallback.accept(item.command());
                }
            });
            size(btn, Sizing.fill(85), Sizing.fixed(20));
            int bgNormal = isSelected ? 0xFF1D4ED8 : 0xFF222226;
            int bgHover  = isSelected ? 0xFF2563EB : 0xFF33333A;
            btn.renderer(ButtonComponent.Renderer.flat(bgNormal, bgHover, 0xFF161618));
            btn.textShadow(isSelected);
            row.child(w(btn));

            // ★ 핀 토글 버튼
            var pinBtn = Components.button(Text.literal(isPinned ? "★" : "☆"), b -> {
                PaletteHistoryStore.togglePin(item.command());
                renderDropdown();
            });
            size(pinBtn, Sizing.fixed(18), Sizing.fixed(18));
            pinBtn.renderer(ButtonComponent.Renderer.flat(0x00000000, 0x33FFAA00, 0x00000000));
            tooltip(w(pinBtn), isPinned ? Text.translatable("gui.dropdown.pin.unpin") : Text.translatable("gui.dropdown.pin.pin"));
            row.child(w(pinBtn));

            // 단축키 힌트 뱃지 (shortcut이 있을 때만)
            String sc = item.shortcut();
            if (sc != null && !sc.isEmpty()) {
                var scLabel = Components.label(Text.literal(sc));
                scLabel.color(Color.ofArgb(0xFF555560));
                row.child(w(scLabel));
            }

            dropdownCard.child(row);
        }


        commandDropdownOverlay = Containers.verticalFlow(Sizing.fill(100), Sizing.fill(100));
        commandDropdownOverlay.surface(Surface.BLANK);
        commandDropdownOverlay.positioning(Positioning.absolute(0, 0));
        commandDropdownOverlay.child(dropdownCard);

        currentRoot.child(commandDropdownOverlay);
        UIButtonStyler.apply(currentRoot);
    }
}
