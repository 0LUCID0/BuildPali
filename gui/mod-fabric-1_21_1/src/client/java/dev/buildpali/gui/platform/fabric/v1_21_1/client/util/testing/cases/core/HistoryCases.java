package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.core;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessFiles;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessLight;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessUi;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld;

import net.minecraft.block.Blocks;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.gui.integration.ClipboardCommandHelper;
import dev.buildpali.gui.integration.GuiEditorPackets;
import net.minecraft.util.math.BlockPos;
import java.util.ArrayList;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.HistoryListStore;
import net.minecraft.block.BlockState;
import java.util.List;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessFiles.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessLight.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessUi.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld.*;
import java.util.HashMap;
import java.util.Map;

/**
 * Editor harness cases: Undo, redo and the history commands.
 * <p>Cases are defined here and run in {@link EditorInteractionTestHarness#RUN_ORDER}; order matters (an
 * undo reaches two steps past its own edits, and some cases consume what the one before left).</p>
 */
public final class HistoryCases {

    private HistoryCases() {}

    /** history.undo_big_chunk_edit: the column's corner, its states before, and what the set and the undo left. */
    public static BlockPos bigCol = BlockPos.ORIGIN;
    public static final Map<BlockPos, BlockState> bigBefore = new HashMap<>();
    public static int bigStone = -1;
    public static int bigDiff = -1;

    /** Cells of the 16×40×16 column at {@link #bigCol} that are stone, and that differ from {@link #bigBefore}. */
    public static int[] bigColumnState() {
        return onServer(sv -> {
            var w = sv.getOverworld();
            int stone = 0, diff = 0;
            for (var e : bigBefore.entrySet()) {
                var st = w.getBlockState(e.getKey());
                if (st.isOf(Blocks.STONE)) stone++;
                if (!st.equals(e.getValue())) diff++;
            }
            return new int[]{stone, diff};
        }, new int[]{-1, -1});
    }

    /** history.undo_through_selection: what is typed, and the corners' x and the block it must leave. */
    private static final String[][] STEPS = {
        {"selection pos1 %A", "A?"}, {"selection pos2 %B", "AB"}, {"edit set gold_block", "AB gold"},
        {"selection pos1 %C", "CB gold"}, {"selection pos2 %D", "CD gold"},
        {"history undo", "CB gold"}, {"history undo", "AB gold"}, {"history undo", "AB"},
        {"history redo", "AB gold"}, {"history redo", "CB gold"}, {"history redo", "CD gold"},
        {"history undo 3", "AB"}, {"history redo 3", "CD gold"}, {"history undo block", "CD"}};
    private static int stepAt = -1;
    private static String stepWrong = "";

    private static BlockPos stepCorner(char name) {
        return regionMin(186).add(3 + "ABCD".indexOf(name), 2, 3);
    }

    /** The corners by name and whether the edit stands. */
    private static String stepState() {
        return onServer(sv -> {
            var sel = BuildPaliCoreFabricMod.getPlayerSelection(MC.player.getUuidAsString());
            StringBuilder s = new StringBuilder();
            for (var p : new BlockPos3i[]{sel.getPos1(), sel.getPos2()}) {
                char at = '?';
                for (char c : "ABCD".toCharArray()) {
                    BlockPos b = stepCorner(c);
                    if (p != null && p.getX() == b.getX() && p.getY() == b.getY() && p.getZ() == b.getZ()) at = c;
                }
                s.append(at);
            }
            return s + (sv.getOverworld().getBlockState(stepCorner('A')).isOf(Blocks.GOLD_BLOCK) ? " gold" : "");
        }, "");
    }

    /** history.snapshot_keeps_state: the snapshot has been taken. */
    public static boolean snapProbeTaken = false;
    /** history.snap_select_restore: the stepper's step, and whether the first restore brought the stone back. */
    public static int snapStep = -1;
    public static boolean snapStoneBack = false;

    /** history.timeline_jump: its step, the store version it waits past, the rows before the jump. */
    public static int histPhase = 0;
    public static long histVersion = 0;
    public static List<String> histRowsBefore = new ArrayList<>();

    public static void add(List<Case> CASES) {
        // 9s') 스냅샷 복원이 방향까지 되돌리는지 — 예전 스냅샷은 블록 id 만 저장해서
        //        복원하면 모든 계단이 north/bottom 으로 돌아왔다.
        //        act: 스냅샷(동기 명령) 먼저, 그 뒤 금블록 덮기(워크큐에서 나중에 실행).
        CASES.add(new Case("history.snapshot_keeps_state", 44,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(44).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(44).add(1, 1, 1));
                GuiEditorPackets.op("set", "oak_stairs[facing=east,half=top]");
            },
            () -> {},
            () -> runCommand("history snapshot restore snap_probe"),
            // the snapshot waits for the stair (a cold first set can take > 20 ticks), the restore for the gold
            () -> {
                BlockPos c = regionMin(44).add(1, 1, 1);
                if (!snapProbeTaken) {
                    if (!"east/top".equals(stairState(c))) return false;
                    runCommand("history snapshot save snap_probe");
                    GuiEditorPackets.op("set", "gold_block");
                    snapProbeTaken = true;
                    return false;
                }
                return serverHas(c, "minecraft:gold_block");
            },
            () -> {
                snapProbeTaken = false;
                String st = stairState(regionMin(44).add(1, 1, 1));
                return "east/top".equals(st)
                    ? "PASS snapshot restore brought the stair back as east/top"
                    : "FAIL after restore: " + st + " (expected east/top; north/bottom = id-only snapshot)";
            }, 3));

        // 기록 창 — Axiom 의 History. 돌·흙·금을 차례로 놓으면 목록이 금→흙→돌 순서로 무엇을 했는지
        //     보여주고, 두 번째 줄(흙)을 누르면 흙 전으로 돌아간다: 금·흙은 사라지고 돌은 남으며,
        //     다시 하기 쪽 첫 줄은 흙이다.
        CASES.add(new Case("history.timeline_jump", 95,
            () -> {},
            () -> {
                histPhase = 0;
                BlockPos r = regionMin(95);
                String[] what = {"stone", "dirt", "gold_block"};
                for (int i = 0; i < 3; i++) {
                    GuiEditorPackets.selectPos(1, r.add(1 + i, 1, 1));
                    GuiEditorPackets.selectPos(2, r.add(1 + i, 1, 1));
                    GuiEditorPackets.op("set", what[i]);
                }
            },
            () -> {},
            () -> {
                BlockPos r = regionMin(95);
                switch (histPhase) {
                    case 0 -> {
                        if (serverHas(r.add(3, 1, 1), "minecraft:gold_block")) {
                            histVersion = HistoryListStore.version();
                            GuiEditorPackets.historyList();
                            histPhase = 1;
                        }
                    }
                    case 1 -> {
                        if (HistoryListStore.version() != histVersion) {
                            histRowsBefore = new ArrayList<>(
                                HistoryListStore.undoRows());
                            GuiEditorPackets.op("undo_to", 2);           // the second row: back to before the dirt
                            histPhase = 2;
                        }
                    }
                    case 2 -> {
                        if (serverHas(r.add(2, 1, 1), "minecraft:air") && serverHas(r.add(3, 1, 1), "minecraft:air")) {
                            histVersion = HistoryListStore.version();
                            GuiEditorPackets.historyList();
                            histPhase = 3;
                        }
                    }
                    case 3 -> {
                        return HistoryListStore.version() != histVersion;
                    }
                    default -> { }
                }
                return false;
            },
            () -> {
                BlockPos r = regionMin(95);
                var undo = HistoryListStore.undoRows();
                var redo = HistoryListStore.redoRows();
                boolean order = histRowsBefore.size() >= 3 && histRowsBefore.get(0).contains("gold_block")
                        && histRowsBefore.get(1).contains("dirt") && histRowsBefore.get(2).contains("stone");
                boolean world = serverHas(r.add(1, 1, 1), "minecraft:stone") && serverHas(r.add(2, 1, 1), "minecraft:air")
                        && serverHas(r.add(3, 1, 1), "minecraft:air");
                boolean after = !undo.isEmpty() && undo.get(0).contains("stone") && redo.size() >= 2 && redo.get(0).contains("dirt");
                return (histPhase == 3 && order && world && after)
                    ? "PASS the timeline read gold, dirt, stone; clicking dirt went back to just before it (stone stays, dirt is next to redo)"
                    : "FAIL phase=" + histPhase + " rows=" + (histRowsBefore.size() > 3 ? histRowsBefore.subList(0, 3) : histRowsBefore)
                        + " order=" + order + " world=" + world + " undoNow=" + (undo.isEmpty() ? "[]" : undo.get(0))
                        + " redoNow=" + redo;
            }, 1));

        // FastAsyncWorldEdit 의 //history rollback — 플레이어의 최근 편집을 되돌린다(반경 안만). 가까운 금 set 과 먼
        //     다이아 set 을 한 뒤 반경 4 로 rollback 하면 금만 사라지고 다이아는 남는다.
        CASES.add(new Case("history.rollback_radius", 172,
            () -> { },
            () -> {
                BlockPos r = regionMin(172);
                teleportLooking(r.add(2, 3, 2), 0f, 90f);
                runCommand("selection pos1 " + xyz(r.add(2, 1, 2)).replace(',', ' '));
                runCommand("selection pos2 " + xyz(r.add(2, 1, 2)).replace(',', ' '));
                runCommand("edit set gold_block");
                runCommand("selection pos1 " + xyz(r.add(10, 1, 10)).replace(',', ' '));
                runCommand("selection pos2 " + xyz(r.add(10, 1, 10)).replace(',', ' '));
                runCommand("edit set diamond_block");
                extraStep = 0;
            },
            () -> { },
            () -> {
                BlockPos r = regionMin(172);
                if (extraStep == 0) {
                    if (!(serverHas(r.add(2, 1, 2), "minecraft:gold_block") && serverHas(r.add(10, 1, 10), "minecraft:diamond_block")
                            && playerNear(r.add(2, 3, 2), 1.5))) return false;
                    runCommand("history rollback " + MC.player.getGameProfile().getName() + " 10 4");
                }
                return ++extraStep > 25;
            },
            () -> {
                BlockPos r = regionMin(172);
                boolean near = serverHas(r.add(2, 1, 2), "minecraft:air");
                boolean far = serverHas(r.add(10, 1, 10), "minecraft:diamond_block");
                extraStep = 0;
                return (near && far)
                    ? "PASS the rollback within 4 blocks took back the gold and left the diamond 11 blocks away"
                    : "FAIL near gold rolled back " + near + ", far diamond kept " + far;
            }, 3));

        // FastAsyncWorldEdit 의 //history list·//history find — 가까운 금 3칸 set 과 먼 다이아 5칸 set 을 한 뒤 list 는
        //     최근 것부터 #1 5블록·#2 3블록, 반경 4 find 는 내 편집 1개·3블록(먼 다이아는 안 셈)을 보여준다.
        CASES.add(new Case("history.list_find", 176,
            () -> { },
            () -> {
                BlockPos r = regionMin(176);
                runCommand("selection pos1 " + (r.getX() + 1) + " " + (r.getY() + 1) + " " + (r.getZ() + 1));
                runCommand("selection pos2 " + (r.getX() + 3) + " " + (r.getY() + 1) + " " + (r.getZ() + 1));
                runCommand("edit set gold_block");
                extraStep = 0;
            },
            () -> { },
            () -> {
                BlockPos r = regionMin(176);
                switch (extraStep) {
                    case 0 -> {
                        if (!serverHas(r.add(3, 1, 1), "minecraft:gold_block")) return false;
                        runCommand("selection pos1 " + (r.getX() + 1) + " " + (r.getY() + 1) + " " + (r.getZ() + 9));
                        runCommand("selection pos2 " + (r.getX() + 5) + " " + (r.getY() + 1) + " " + (r.getZ() + 9));
                        runCommand("edit set diamond_block");
                        extraStep = 1;
                    }
                    case 1 -> {
                        if (!serverHas(r.add(5, 1, 9), "minecraft:diamond_block")) return false;
                        teleportLooking(r.add(2, 3, 1), 0f, 90f);
                        extraStep = 2;
                    }
                    case 2 -> {
                        if (!playerNear(r.add(2, 3, 1), 1.5)) return false;
                        chatMark = CHAT.size();
                        runCommand("history list");
                        runCommand("history find 10 4");
                        extraStep = 3;
                    }
                    default -> {
                        return ++extraStep > 8;
                    }
                }
                return false;
            },
            () -> {
                String name = MC.player.getGameProfile().getName();
                boolean newest = chatSince(chatMark, "#1 5 block(s)") || chatSince(chatMark, "#1 5블록");
                boolean older = chatSince(chatMark, "#2 3 block(s)") || chatSince(chatMark, "#2 3블록");
                boolean found = chatSince(chatMark, name + ": 1 edit(s), 3 block(s)")
                    || chatSince(chatMark, name + ": 편집 1개, 여기서 3블록");
                extraStep = 0;
                return (newest && older && found)
                    ? "PASS history list showed #1 the 5 diamonds and #2 the 3 golds; find within 4 counted 1 edit, 3 blocks (not the far diamonds)"
                    : "FAIL list #1 5 blocks " + newest + ", #2 3 blocks " + older + ", find 1 edit 3 blocks " + found;
            }, 2));

        // 한 청크에 8192 블록이 넘는 편집(16×40×16)을 되돌리면 전부 돌아온다: 배치 큐가 큰 배치를 조각내면 조각마다 다른
        //     id 로 바뀐 블록을 알렸고, 기록은 조각을 몰라서 다 버렸다 — 되돌리기가 그 편집을 통째로 남겼다(속도 측정의
        //     4M 되돌리기가 끝나지 않던 까닭). 케이스 칸(16³)엔 안 들어가서 칸 서쪽 청크 하나에서 하고, 칸마다 서버에서 센다.
        CASES.add(new Case("history.undo_big_chunk_edit", 186,
            () -> { },
            () -> {
                BlockPos r = regionMin(186);
                bigCol = new BlockPos(((r.getX() - 32) >> 4) << 4, r.getY(), (r.getZ() >> 4) << 4);
                bigBefore.clear();
                bigBefore.putAll(onServer(sv -> {
                    Map<BlockPos, BlockState> m = new HashMap<>();
                    for (int x = 0; x < 16; x++) for (int y = 0; y < 40; y++) for (int z = 0; z < 16; z++) {
                        BlockPos p = bigCol.add(x, y, z);
                        m.put(p, sv.getOverworld().getBlockState(p));
                    }
                    return m;
                }, new HashMap<BlockPos, BlockState>()));
                runCommand("selection pos1 " + xyz(bigCol).replace(',', ' '));
                runCommand("selection pos2 " + xyz(bigCol.add(15, 39, 15)).replace(',', ' '));
                runCommand("edit set stone");
                bigStone = -1;
                bigDiff = -1;
                extraStep = 0;
                perfWait = 0;
            },
            () -> { },
            () -> {
                int[] s = bigColumnState();
                if (extraStep == 0) {
                    if (s[0] < bigBefore.size() && ++perfWait < 150) return false;
                    bigStone = s[0];
                    runCommand("history undo");
                    extraStep = 1;
                    perfWait = 0;
                    return false;
                }
                if (s[1] > 0 && ++perfWait < 150) return false;
                bigDiff = s[1];
                return true;
            },
            () -> {
                extraStep = 0;
                boolean ok = bigBefore.size() == 10240 && bigStone == 10240 && bigDiff == 0;
                return (ok ? "PASS " : "FAIL ") + "set stone on a 16x40x16 column in one chunk: " + bigStone + " of " + bigBefore.size()
                    + " stone; after one undo " + bigDiff + " cells differ from before";
            }, 0));

        // an edit, then two corners moved: each undo is one step back, selection or blocks, and the redo comes back the same way
        CASES.add(new Case("history.undo_through_selection", 186,
            () -> {
                stepAt = -1;
                stepWrong = "";
            },
            () -> { },
            () -> { },
            () -> {
                if (stepAt >= 0 && !stepState().equals(STEPS[stepAt][1]) && ++perfWait < 60) return false;
                if (stepAt >= 0 && !stepState().equals(STEPS[stepAt][1])) {
                    stepWrong = "after step " + (stepAt + 1) + " (" + STEPS[stepAt][0] + "): " + stepState() + ", expected " + STEPS[stepAt][1];
                    return true;
                }
                if (++stepAt == STEPS.length) return true;
                perfWait = 0;
                String line = STEPS[stepAt][0];
                int c = line.indexOf('%');
                runCommand(c < 0 ? line : line.substring(0, c) + xyz(stepCorner(line.charAt(c + 1))).replace(',', ' '));
                return false;
            },
            () -> stepWrong.isEmpty() && stepAt == STEPS.length
                ? "PASS undo and redo go one step at a time through an edit and the selection changes after it"
                : "FAIL " + (stepWrong.isEmpty() ? "stopped at step " + stepAt : stepWrong), 0));

        // WorldEdit 의 /snap sel·use 와 //restore — 돌일 때 찍은 snapa, 금일 때 찍은 snapb, 지금은 다이아.
        //     snap sel 2(두 번째로 최근 = snapa) 뒤 restore 는 돌을, snap use snapb 뒤 restore 는 금을 되돌린다.
        CASES.add(new Case("history.snap_select_restore", 140,
            () -> {
                snapStep = -1;
                snapStoneBack = false;
                GuiEditorPackets.selectPos(1, regionMin(140).add(3, 1, 3));
                GuiEditorPackets.selectPos(2, regionMin(140).add(5, 1, 5));
                GuiEditorPackets.op("set", "stone");
            },
            () -> {},
            () -> {},
            () -> {
                BlockPos c = regionMin(140).add(4, 1, 4);
                switch (snapStep) {
                    case -1 -> { if (!serverHas(c, "minecraft:stone")) return false;
                                 runCommand("history snapshot save snapa"); GuiEditorPackets.op("set", "gold_block"); snapStep = 0; }
                    case 0 -> { if (!serverHas(c, "minecraft:gold_block")) return false;
                                runCommand("history snapshot save snapb"); GuiEditorPackets.op("set", "diamond_block"); snapStep = 1; }
                    case 1 -> { if (!serverHas(c, "minecraft:diamond_block")) return false;
                                runCommand("history snapshot use 2"); runCommand("history snapshot restore"); snapStep = 2; }
                    case 2 -> { if (!serverHas(c, "minecraft:stone")) return false;
                                snapStoneBack = true; runCommand("history snapshot use snapb"); runCommand("history snapshot restore"); snapStep = 3; }
                    case 3 -> { return serverHas(c, "minecraft:gold_block"); }
                    default -> { return true; }
                }
                return false;
            },
            () -> {
                boolean gold = serverHas(regionMin(140).add(4, 1, 4), "minecraft:gold_block");
                return (snapStoneBack && gold)
                    ? "PASS snap sel 2 + restore brought the stone back, snap use snapb + restore the gold"
                    : "FAIL stone came back " + snapStoneBack + ", then gold " + gold + " (step " + snapStep + ")";
            }, 5));

        // 블록 히스토리 — Gemini 의 버튼은 없는 /bp hist inspect|rollback|restore|scan 을 보냈다. 이제 history
        //     rollback / rerun 을 조준한 블록에(반경 0: 그 블록만): 금과 옆의 에메랄드를 놓고 금 자리만 롤백하면 금만
        //     사라지고, 같은 자리를 다시 적용(rerun)하면 금이 돌아와야 한다 — 롤백 자체를 다시 적용하지 않고.
        CASES.add(new Case("history.block_rollback_rerun", 197,
            () -> {
                BlockPos r = regionMin(197);
                GuiEditorPackets.selectPos(1, r.add(5, 1, 5));
                GuiEditorPackets.selectPos(2, r.add(5, 1, 5));
                GuiEditorPackets.op("set", "gold_block");
                GuiEditorPackets.selectPos(1, r.add(6, 1, 5));
                GuiEditorPackets.selectPos(2, r.add(6, 1, 5));
                GuiEditorPackets.op("set", "emerald_block");
            },
            () -> ClipboardCommandHelper.sendHistoryRestoreCommand(false, 60, 0, regionMin(197).add(5, 1, 5)),
            () -> ClipboardCommandHelper.sendHistoryRestoreCommand(true, 60, 0, regionMin(197).add(5, 1, 5)),
            () -> serverHas(regionMin(197).add(5, 1, 5), "minecraft:air"),
            () -> {
                BlockPos r = regionMin(197);
                boolean goldBack = serverHas(r.add(5, 1, 5), "minecraft:gold_block");
                boolean emeraldKept = serverHas(r.add(6, 1, 5), "minecraft:emerald_block");
                return (goldBack && emeraldKept)
                    ? "PASS rolling back the aimed block (radius 0) took the gold and left the emerald beside it; a rerun"
                        + " there put the gold back"
                    : "FAIL goldBack=" + goldBack + " emeraldKept=" + emeraldKept;
            }, 4));
    }
}

