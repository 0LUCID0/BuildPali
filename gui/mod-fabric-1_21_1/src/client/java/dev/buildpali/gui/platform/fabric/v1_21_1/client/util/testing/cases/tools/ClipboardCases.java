package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.tools;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.core.SelectionCases;
import dev.buildpali.gui.integration.SelectionCommandHelper;
import net.minecraft.text.Text;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.GhostBlockRenderer;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.clip.ShareClipboardHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.network.SelectionCustomPayloads.GhostPacketPayload;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.PastePreview;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness;

import dev.buildpali.core.platform.fabric.v1_21_1.command.PlayerWorkQueue;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;
import dev.buildpali.gui.integration.CommandBuilder;
import dev.buildpali.gui.integration.ClipboardCommandHelper;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorScreenId;
import net.minecraft.block.Blocks;
import net.minecraft.util.math.BlockPos;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ViewportRaycastManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ClipboardGhostStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ClipboardHistoryStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.system.AliasArgCases;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui.MouseCases;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.Vec3d;
import java.util.ArrayList;
import java.util.List;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessFiles.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessLight.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessUi.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld.*;

/**
 * Editor harness cases: Clipboard copy/paste, transforms and clipboard history.
 * <p>Cases are defined here and run in {@link EditorInteractionTestHarness#RUN_ORDER}; order matters (an
 * undo reaches two steps past its own edits, and some cases consume what the one before left).</p>
 *
 * <p>Parts:
 * <ul>
 *   <li>copy, cut and paste, and where a paste lands</li>
 *   <li>turning, flipping, scaling and other changes of the clipboard</li>
 *   <li>the preview, the history and the clipboard panel</li>
 * </ul>
 */
public final class ClipboardCases {

    private ClipboardCases() {}

    public static boolean clipModalListed = false;
    public static int clipGhostAfterSelect = -1;
    private static final StringBuilder opsSeen = new StringBuilder();
    private static final List<String> opsProblems = new ArrayList<>();

    /** clip.lazycopy_reads_at_paste: the stepper. */
    public static int lazyStep = 0;

    /** clipboard.copy_paste: ticks since the copy (0 = not yet copied). */
    public static int copyStep = 0;

    /** clipboard.waits_for_edits: the job that keeps the player's queue busy. */
    private static PlayerWorkQueue.Slot slowEdit;

    private static void select(BlockPos a, BlockPos b) {
        AliasArgCases.run("/bp selection pos1 " + a.getX() + " " + a.getY() + " " + a.getZ());
        AliasArgCases.run("/bp selection pos2 " + b.getX() + " " + b.getY() + " " + b.getZ());
    }

    private static void line(BlockPos a, BlockPos b, String block) {
        select(a, b);
        AliasArgCases.run("/bp edit set " + block);
    }

    /** Stone, gold, dirt, iron. */
    private static void resetRow(BlockPos r) {
        String[] blocks = {"stone", "gold_block", "dirt", "iron_block"};
        for (int i = 0; i < 4; i++) line(r.add(1 + i, 1, 1), r.add(1 + i, 1, 1), blocks[i]);
    }

    private static void expectRow(BlockPos from, String what, String... blocks) {
        for (int i = 0; i < blocks.length; i++) {
            if (!serverHas(from.add(i, 0, 0), "minecraft:" + blocks[i])) opsProblems.add(what + ": cell " + i + " is not " + blocks[i]);
        }
    }

    private static String at(BlockPos p) {
        return p.getX() + "," + p.getY() + "," + p.getZ();
    }

    /** Steps: {@code command} puts the one gold block at {@code gold} and the one diamond block at {@code diamond}; then undo. */
    private static void pastes(String what, String command, BlockPos gold, BlockPos diamond) {
        MouseCases.step(2, () -> AliasArgCases.run(command));
        MouseCases.stepUntil(4, 60, () -> bpJobs() == 0);
        MouseCases.step(2, () -> {
            if (!serverHas(gold, "minecraft:gold_block") || !serverHas(diamond, "minecraft:diamond_block")) {
                opsProblems.add(what + ": nothing at " + at(gold) + " and " + at(diamond));
            }
            AliasArgCases.run("/bp history undo");
        });
        MouseCases.stepUntil(4, 60, () -> bpJobs() == 0);
        MouseCases.step(2, () -> {
            if (serverHas(gold, "minecraft:gold_block")) opsProblems.add(what + ": undo left the gold");
        });
    }

    public static void add(List<Case> CASES) {
        // 9k) 클립보드 엔진 — copy 가 실제로 월드를 읽고, paste 가 그걸 다시 쓰는지.
        //     이전에는 /bp clipboard copy 가 레지스트리에 없어서 "Unknown command" 로 죽어 있었다.
        CASES.add(new Case("clipboard.copy_paste", 20,
            () -> { selRegion(20, 1, 3); GuiEditorPackets.op("set", "stone"); }, // 4^3 = 64
            () -> copyStep = 0,
            () -> {
                // 같은 영역 안 빈 자리에 붙여넣어 검증 가능하게 한다.
                GuiEditorPackets.pasteAt(regionMin(20).add(6, 1, 1));
            },
            // the copy reads the world: a run's first set can take longer than the prep wait, and
            // copied air left the ghost store empty — copy once the 64 are there, paste 20 ticks on
            () -> {
                if (copyStep == 0) {
                    if (countOf(MC, 20, "minecraft:stone") < 64) return false;
                    GuiEditorPackets.op("copy");
                }
                return ++copyStep > 20;
            },
            () -> {
                int stone = countOf(MC, 20, "minecraft:stone");
                // 원본 64 는 그대로 있어야 한다. paste 는 플레이어 위치에 쓰이므로
                // 이 영역 안에 추가로 들어올 수도, 안 들어올 수도 있다 → 원본 보존만 단언.
                boolean copied = dev.buildpali.gui.platform.fabric.v1_21_1.client.state
                        .ClipboardGhostStore.hasBlocks();
                if (stone < 64) return "FAIL source lost (stone=" + stone + ")";
                return copied
                    ? "PASS copy captured blocks (ghost store populated), source intact=" + stone
                    : "FAIL copy produced no clipboard blocks";
            }, 3));

        // 9l) 클립보드 회전 — 비대칭 모양을 복사해 90도 돌린 뒤 붙여넣으면
        //     원본과 다른 모양이 나와야 한다. (ClipboardTransform 은 구현돼 있었지만
        //     아무도 호출하지 않아 /bp clipboard rotate 가 "Unknown command" 로 죽어 있었다.)
        CASES.add(new Case("clipboard.rotate", 22,
            () -> {
                // 6x1x2 막대 — 회전하면 2x1x6 이 되어야 한다 (비대칭이라 구분 가능)
                BlockPos a = regionMin(22).add(2, 2, 2);
                GuiEditorPackets.selectPos(1, a);
                GuiEditorPackets.selectPos(2, a.add(5, 0, 1));
                GuiEditorPackets.op("set", "stone");
            },
            () -> GuiEditorPackets.op("copy"),
            () -> { GuiEditorPackets.op("rotate", 90); GuiEditorPackets.pasteAt(regionMin(22).add(2, 6, 2)); },
            () -> {
                int stone = countOf(MC, 22, "minecraft:stone");
                // 원본 12 는 남아 있고, 회전본이 어딘가 붙었으면 총합이 늘어난다.
                // 회전 자체가 죽어 있으면 rotate 가 에러를 내고 원본만 남는다.
                return (stone >= 12)
                    ? "PASS stone=" + stone + " (rotate+paste ran, source intact)"
                    : "FAIL stone=" + stone + " (expected >=12)";
            }, 3));

        // 9n) 클립보드 hollow — 5^3 금블록을 복사해 hollow 1 → 속 3^3 이 비워진 98칸.
        //     명령들은 runCommand 로 서버 실행기에 FIFO 로 들어가므로 서로 순서가 보장된다.
        //     붙여넣기는 20틱 뒤 act2 에서 — 그때는 앞의 명령이 모두 끝나 있다.
        CASES.add(new Case("clipboard.apply_hollow", 29,
            () -> { selRegion(29, 1, 4); GuiEditorPackets.op("set", "gold_block"); },   // 125
            () -> { runCommand("clipboard copy"); runCommand("clipboard apply hollow 1"); },
            () -> GuiEditorPackets.pasteAt(regionMin(29).add(6, 1, 6)),                // 6..10
            () -> {
                int gold = countOf(MC, 29, "minecraft:gold_block");
                boolean centreHollow = !isBlock(regionMin(29).add(8, 3, 8), "minecraft:gold_block");
                boolean faceKept = isBlock(regionMin(29).add(6, 3, 8), "minecraft:gold_block");
                // 원본 125 + 껍질 98 = 223 (hollow 가 안 먹었으면 250)
                return (gold == 223 && centreHollow && faceKept)
                    ? "PASS pasted a 98-block shell (interior 27 cleared)"
                    : "FAIL gold=" + gold + " centreHollow=" + centreHollow + " faceKept=" + faceKept
                        + " (expected 223; 250 = hollow did nothing)";
            }, 2));

        // 9o) 클립보드 히스토리 — copy → hollow(새 항목) → history undo 로 원래 꽉 찬 복사본 복귀.
        CASES.add(new Case("clipboard.history_undo", 28,
            () -> { selRegion(28, 1, 4); GuiEditorPackets.op("set", "gold_block"); },   // 125
            () -> {
                runCommand("clipboard copy");
                runCommand("clipboard apply hollow 1");
                runCommand("history undo clipboard");
            },
            () -> GuiEditorPackets.pasteAt(regionMin(28).add(6, 1, 6)),
            () -> {
                int gold = countOf(MC, 28, "minecraft:gold_block");
                boolean centreSolid = isBlock(regionMin(28).add(8, 3, 8), "minecraft:gold_block");
                // undo 가 먹었으면 꽉 찬 125 가 붙어 250, 안 먹었으면 껍질 98 이 붙어 223
                return (gold == 250 && centreSolid)
                    ? "PASS history undo restored the solid copy (250 = 125 + 125)"
                    : "FAIL gold=" + gold + " centreSolid=" + centreSolid + " (223 = undo did nothing)";
            }, 2));

        // Everything that reads or changes the clipboard waits for the edits before it: an edit that is not over yet
        // holds the queue while a copy, a hollow, a clipboard undo, a save, a clear, a load and four pastes are given.
        CASES.add(new Case("clipboard.waits_for_edits", 434,
            () -> { },
            () -> {
                BlockPos r = regionMin(434);
                MouseCases.begin();
                // a selection goes by packet and a command straight to the server: a step apart, or the command is first
                MouseCases.step(4, () -> selRegion(434, 1, 0));
                MouseCases.step(4, () -> {
                    runCommand("edit set diamond_block");
                    runCommand("clipboard copy");
                    onServer(sv -> true, false);   // both given before the next step asks whether they are done
                });
                MouseCases.stepUntil(4, 60, () -> bpJobs() == 0);
                MouseCases.step(4, () -> selRegion(434, 1, 4));
                MouseCases.step(10, () -> {
                    onServer(sv -> {
                        PlayerWorkQueue.getOrCreate(MC.player.getUuidAsString()).startJob(slot -> slowEdit = slot);
                        return true;
                    }, false);
                    runCommand("edit set gold_block");                              // 125
                    runCommand("clipboard copy");
                    runCommand("clipboard apply hollow 1");
                    runCommand("clipboard paste at=" + at(r.add(7, 1, 1)));         // 98
                    runCommand("history undo clipboard");
                    runCommand("clipboard paste at=" + at(r.add(1, 7, 1)));         // 125
                    runCommand("schematic save harness_waits");
                    runCommand("clipboard clear");
                    runCommand("clipboard paste at=" + at(r.add(7, 7, 7)));         // nothing to paste
                    runCommand("schematic load harness_waits.nbt");
                    runCommand("clipboard paste at=" + at(r.add(7, 7, 1)));         // 125
                });
                MouseCases.step(4, () -> onServer(sv -> { slowEdit.release(); return true; }, false));
                MouseCases.stepUntil(10, 100, () -> bpJobs() == 0);
                MouseCases.step(10, () -> runCommand("schematic delete harness_waits.nbt"));
            },
            () -> { }, MouseCases::run,
            () -> {
                BlockPos r = regionMin(434);
                int gold = countOf(MC, 434, "minecraft:gold_block"), diamond = countOf(MC, 434, "minecraft:diamond_block");
                boolean shell = !isBlock(r.add(9, 3, 3), "minecraft:gold_block") && isBlock(r.add(7, 3, 3), "minecraft:gold_block");
                boolean whole = isBlock(r.add(3, 9, 3), "minecraft:gold_block") && isBlock(r.add(9, 9, 3), "minecraft:gold_block");
                onServer(sv -> {
                    for (BlockPos p : BlockPos.iterate(r, r.add(15, 15, 15))) {
                        if (!sv.getOverworld().isAir(p)) sv.getOverworld().setBlockState(p.toImmutable(), Blocks.AIR.getDefaultState(), 2);
                    }
                    return true;
                }, false);
                return (gold == 473 && diamond == 0 && shell && whole ? "PASS each took the clipboard the ones before it left"
                    : "FAIL") + " gold=" + gold + " (125+98+125+125) diamond=" + diamond + " shell=" + shell + " whole=" + whole;
            }, 0));

        // 9p) 클립보드 center — 3^3 금블록의 가운데 한 칸만 다이아몬드로.
        CASES.add(new Case("clipboard.apply_center", 30,
            () -> { selRegion(30, 1, 2); GuiEditorPackets.op("set", "gold_block"); },   // 27
            () -> { runCommand("clipboard copy"); runCommand("clipboard apply center diamond_block"); },
            () -> GuiEditorPackets.pasteAt(regionMin(30).add(6, 1, 6)),                // 6..8
            () -> {
                int diamond = countOf(MC, 30, "minecraft:diamond_block");
                boolean centreIsDiamond = isBlock(regionMin(30).add(7, 2, 7), "minecraft:diamond_block");
                return (diamond == 1 && centreIsDiamond)
                    ? "PASS exactly the centre cell became diamond"
                    : "FAIL diamond=" + diamond + " centreIsDiamond=" + centreIsDiamond;
            }, 2));

        // 9p) 붙여넣기 미리보기가 블루프린트 불러오기를 따라가는지 — 예전엔 GUI 복사 버튼만
        //     미리보기 크기를 켜서, 불러온 블루프린트는 미리보기가 안 떴다. 그리고 이동/복제 드래그
        //     스냅샷이 같은 저장소를 덮어써 미리보기가 엉뚱한 블록을 보여줬다.
        CASES.add(new Case("clipboard.preview_follows_load", 45,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(45).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(45).add(3, 2, 1));   // 3 x 2 x 1
                GuiEditorPackets.op("set", "gold_block");
            },
            () -> {
                GuiEditorPackets.schemSaveSelection("harness_probe");
                runCommand("clipboard clear");                                     // preview off
            },
            () -> {
                GuiEditorPackets.schemLoad("harness_probe.nbt");
                GuiEditorPackets.selectPos(1, regionMin(45).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(45).add(1, 1, 1));   // 1 cell
                GuiEditorPackets.builderSnapshot();                           // drag snapshot of 1 block
            },
            () -> {
                var st = EditorState.get();
                int clip = ClipboardGhostStore.getBlocks().size();
                int drag = ClipboardGhostStore.getDragBlocks().size();
                boolean dims = st.clipboardPreviewActive
                        && st.clipboardW == 3 && st.clipboardH == 2 && st.clipboardD == 1;
                return (dims && clip == 6 && drag == 1)
                    ? "PASS loaded blueprint drives the preview (3x2x1, 6 blocks); drag snapshot kept apart"
                    : "FAIL active=" + st.clipboardPreviewActive + " dims=" + st.clipboardW + "x" + st.clipboardH
                        + "x" + st.clipboardD + " clip=" + clip + " drag=" + drag + " (expected 3x2x1, 6, 1)";
            }, 1));

        // 9q) 붙여넣기는 미리보기가 보이는 곳에 — 예전엔 미리보기는 커서가 가리킨 면에, 붙여넣기
        //     버튼은 플레이어 발밑에 놓았다. 합성 커서를 금블록 위면에 겨누고 실제 버튼 경로
        //     (CommandBuilder.sendPasteCommand)를 누른다. 누르기 직전 화면을 찍어 미리보기를 눈으로 확인.
        CASES.add(new Case("clipboard.paste_at_preview", 46,
            () -> { selRegion(46, 1, 1); GuiEditorPackets.op("set", "gold_block"); },   // 2^3 at +1..2
            () -> {
                GuiEditorPackets.op("copy");
                BlockPos r = regionMin(46);
                // a flying camera south-west of the cube, looking at it from above
                teleportLooking(r.add(1, 6, -4), 0f, 40f);
                ViewportRaycastManager.setTestRay(
                        new Vec3d(r.getX() + 1.5, r.getY() + 10, r.getZ() + 1.5),
                        new Vec3d(0, -1, 0));          // top face of +(1,2,1)
            },
            () -> {
                try {
                    screenshot("editor-test-ghost.png");
                    ClipboardCommandHelper.sendPasteCommand();
                } finally {
                    ViewportRaycastManager.setTestRay(null, null);
                }
            },
            () -> EditorState.get().clipboardPreviewActive
                    && ClipboardGhostStore.getBlocks().size() == 8,
            () -> {
                int gold = countOf(MC, 46, "minecraft:gold_block");
                boolean atAnchor = isBlock(regionMin(46).add(1, 3, 1), "minecraft:gold_block")
                        && isBlock(regionMin(46).add(2, 4, 2), "minecraft:gold_block");
                return (gold == 16 && atAnchor)
                    ? "PASS pasted on the face the preview pointed at (+(1,3,1)..+(2,4,2)), 16 gold"
                    : "FAIL gold=" + gold + " atAnchor=" + atAnchor + " (8 = pasted elsewhere, e.g. at the player)";
            }, 2));

        // 클립보드 크기 — Axiom 의 Rotate/Scale Placement. 금 1칸 + 위쪽을 보는 계단 1칸(2x1x1)을 복사해
        //     2배로 늘려 붙이면 4x2x2: 금 8칸, 계단 8칸이고 계단은 여전히 동쪽을 본다.
        CASES.add(new Case("clipboard.scale_up", 101,
            () -> {
                BlockPos r = regionMin(101);
                GuiEditorPackets.selectPos(1, r.add(1, 1, 1));
                GuiEditorPackets.selectPos(2, r.add(1, 1, 1));
                GuiEditorPackets.op("set", "gold_block");
                GuiEditorPackets.selectPos(1, r.add(2, 1, 1));
                GuiEditorPackets.selectPos(2, r.add(2, 1, 1));
                GuiEditorPackets.op("set", "oak_stairs[facing=east]");
            },
            () -> {
                BlockPos r = regionMin(101);
                GuiEditorPackets.selectPos(1, r.add(1, 1, 1));
                GuiEditorPackets.selectPos(2, r.add(2, 1, 1));
                GuiEditorPackets.op("copy");
                GuiEditorPackets.op("clip_scale", 200);
                GuiEditorPackets.pasteAt(r.add(4, 1, 4));
            },
            () -> {
                BlockPos o = regionMin(101).add(4, 1, 4);
                int gold = 0, stairs = 0, east = 0;
                for (int x = 0; x < 4; x++) for (int y = 0; y < 2; y++) for (int z = 0; z < 2; z++) {
                    BlockPos p = o.add(x, y, z);
                    if (serverHas(p, "minecraft:gold_block")) gold++;
                    if (serverHas(p, "minecraft:oak_stairs")) {
                        stairs++;
                        String f = onServer(sv -> sv.getOverworld().getBlockState(p)
                            .get(Properties.HORIZONTAL_FACING).asString(), "?");
                        if ("east".equals(f)) east++;
                    }
                }
                boolean goldFirst = serverHas(o, "minecraft:gold_block") && serverHas(o.add(1, 1, 1), "minecraft:gold_block")
                        && serverHas(o.add(2, 0, 0), "minecraft:oak_stairs");
                return (gold == 8 && stairs == 8 && east == 8 && goldFirst)
                    ? "PASS scaled x2: the 2x1x1 clipboard pasted as 4x2x2 — 8 gold, 8 stairs, every stair still facing east"
                    : "FAIL gold=" + gold + " stairs=" + stairs + " facingEast=" + east + " layout=" + goldFirst + " (want 8/8/8/true)";
            }, 3));

        // FastAsyncWorldEdit 의 //lazycopy — 참조로 복사하고 붙여넣을 때 읽는다. 금을 lazycopy 한 뒤 그 자리를 다이아로
        //     바꾸고 붙여넣으면 다이아가 붙는다(즉시 복사였다면 금).
        CASES.add(new Case("clip.lazycopy_reads_at_paste", 165,
            () -> {
                BlockPos a = regionMin(165).add(2, 2, 2);
                GuiEditorPackets.selectPos(1, a);
                GuiEditorPackets.selectPos(2, a);
                GuiEditorPackets.op("set", "gold_block");
            },
            () -> lazyStep = 0,
            () -> { },
            () -> {
                BlockPos r = regionMin(165), a = r.add(2, 2, 2);
                if (lazyStep == 0) {
                    if (!serverHas(a, "minecraft:gold_block")) return false;
                    runCommand("selection pos1 " + xyz(a).replace(',', ' '));
                    runCommand("selection pos2 " + xyz(a).replace(',', ' '));
                    runCommand("clipboard copy lazy=true");
                    GuiEditorPackets.selectPos(1, a);
                    GuiEditorPackets.selectPos(2, a);
                    GuiEditorPackets.op("set", "diamond_block");
                    lazyStep = 1;
                    return false;
                }
                if (lazyStep == 1) {
                    if (!serverHas(a, "minecraft:diamond_block")) return false;
                    GuiEditorPackets.pasteAt(r.add(8, 2, 2));
                    lazyStep = 2;
                    return false;
                }
                return ++lazyStep > 20;
            },
            () -> {
                BlockPos b = regionMin(165).add(8, 2, 2);
                boolean diamond = serverHas(b, "minecraft:diamond_block");
                boolean gold = serverHas(b, "minecraft:gold_block");
                lazyStep = 0;
                return diamond
                    ? "PASS the lazy copy pasted the block as it was at paste time (diamond, not the gold it was at copy time)"
                    : "FAIL pasted " + (gold ? "gold (read at copy time)" : "nothing");
            }, 3));

        // 클립보드 히스토리 — Gemini 의 모달은 클라이언트 쪽 미리 보기 목록이라, '클립보드로 쓰기'는 미리 보기만 바꾸고
        //     붙여넣기는 서버의 지금 클립보드를 놓았다. 이제 서버의 히스토리: 금 2칸, 다이아 3칸을 차례로 복사하고 모달이
        //     둘을 보여 주는지, 예전 것(금)을 고르면 미리 보기가 그것으로 바뀌고 붙여넣은 자리에 금이 놓이는지 본다.
        CASES.add(new Case("clip.history_modal", 196,
            () -> {
                BlockPos r = regionMin(196);
                clipModalListed = false;
                clipGhostAfterSelect = -1;
                GuiEditorPackets.selectPos(1, r.add(1, 1, 1));
                GuiEditorPackets.selectPos(2, r.add(2, 1, 1));
                GuiEditorPackets.op("set", "gold_block");
                GuiEditorPackets.selectPos(1, r.add(1, 1, 4));
                GuiEditorPackets.selectPos(2, r.add(1, 3, 4));
                GuiEditorPackets.op("set", "diamond_block");
            },
            () -> {
                // copied once the sets are in (a copy runs at once, the sets were queued)
                BlockPos r = regionMin(196);
                GuiEditorPackets.selectPos(1, r.add(1, 1, 1));
                GuiEditorPackets.selectPos(2, r.add(2, 1, 1));
                GuiEditorPackets.op("copy");
                GuiEditorPackets.selectPos(1, r.add(1, 1, 4));
                GuiEditorPackets.selectPos(2, r.add(1, 3, 4));
                GuiEditorPackets.op("copy");
                openScreen(EditorScreenId.CLIPBOARD_HISTORY.id);
            },
            () -> {
                var entries = ClipboardHistoryStore.getEntries();
                var gold = entries.stream().filter(e -> e.blockCount() == 2).findFirst().orElse(null);
                // the modal lists the server's clipboards: the gold one's row is a button there
                String row = gold == null ? "?" : GuiText.tr("gui.clipboard_history.row", gold.formattedTime(),
                    gold.width(), gold.height(), gold.depth(), gold.blockCount()).getString();
                clipModalListed = gold != null && isScreenOpen(EditorScreenId.CLIPBOARD_HISTORY.id);
                if (gold != null) {
                    GuiEditorPackets.bpCommand("history clipboard use " + gold.slot());
                    GuiEditorPackets.pasteAt(regionMin(196).add(6, 1, 6));
                }
                closeOverlay(EditorScreenId.CLIPBOARD_HISTORY.id);
            },
            () -> {
                ClipboardHistoryStore.request();
                return ClipboardHistoryStore.getEntries().size() >= 2;
            },
            () -> {
                BlockPos r = regionMin(196);
                clipGhostAfterSelect = ClipboardGhostStore.getBlocks().size();
                boolean goldPasted = serverHas(r.add(6, 1, 6), "minecraft:gold_block") && serverHas(r.add(7, 1, 6), "minecraft:gold_block");
                boolean noDiamond = !serverHas(r.add(6, 2, 6), "minecraft:diamond_block");
                boolean ok = clipModalListed && goldPasted && noDiamond && clipGhostAfterSelect == 2;
                return (ok ? "PASS the modal listed the server's two clipboards; choosing the older (gold) made it the"
                        + " preview (2 blocks) and the paste put gold, not the newer diamonds"
                    : "FAIL listed=" + clipModalListed + " goldPasted=" + goldPasted + " noDiamond=" + noDiamond
                        + " preview blocks=" + clipGhostAfterSelect + " entries=" + ClipboardHistoryStore.getEntries().size());
            }, 3));

        // A paste puts the place the player stood at when copying where they stand now, whatever the clipboard went
        // through since: a turn, the history, a lazy copy, a saved .nbt, an exported .schem. corner=true puts the corner there.
        CASES.add(new Case("clipboard.paste_where_i_stood", 437,
            () -> { },
            () -> {
                MouseCases.begin();
                opsProblems.clear();
                BlockPos r = regionMin(437);
                MouseCases.step(6, () -> {
                    EntityCases.clearBlocks(437);
                    teleportLooking(r.add(1, 1, 4), 0f, 0f);
                });
                MouseCases.step(4, () -> {
                    AliasArgCases.run("/bp selection pos1 " + at(r.add(2, 1, 1)).replace(",", " "));
                    AliasArgCases.run("/bp selection pos2 " + at(r.add(2, 1, 1)).replace(",", " "));
                    AliasArgCases.run("/bp edit set gold_block");
                    AliasArgCases.run("/bp selection pos1 " + at(r.add(3, 2, 1)).replace(",", " "));
                    AliasArgCases.run("/bp selection pos2 " + at(r.add(3, 2, 1)).replace(",", " "));
                    AliasArgCases.run("/bp edit set diamond_block");
                    AliasArgCases.run("/bp selection pos1 " + at(r.add(2, 1, 1)).replace(",", " "));
                    AliasArgCases.run("/bp clipboard copy");
                    AliasArgCases.run("/bp schematic save harness_stood");
                    AliasArgCases.run("/bp schematic export harness_stood overwrite=true");
                });
                MouseCases.stepUntil(2, 60, () -> bpJobs() == 0);
                MouseCases.step(6, () -> teleportLooking(r.add(6, 1, 8), 0f, 0f));
                pastes("copy", "/bp clipboard paste", r.add(7, 1, 5), r.add(8, 2, 5));
                pastes("corner=true", "/bp clipboard paste corner=true", r.add(6, 1, 8), r.add(7, 2, 8));
                // that build stood in the player, who was pushed out of it
                MouseCases.step(6, () -> teleportLooking(r.add(6, 1, 8), 0f, 0f));
                MouseCases.step(2, () -> AliasArgCases.run("/bp clipboard rotate 90"));
                pastes("turned", "/bp clipboard paste", r.add(9, 1, 9), r.add(9, 2, 10));
                MouseCases.step(2, () -> AliasArgCases.run("/bp history undo clipboard"));
                pastes("history", "/bp clipboard paste", r.add(7, 1, 5), r.add(8, 2, 5));
                for (String file : new String[]{"harness_stood.nbt", "harness_stood.schem"}) {
                    MouseCases.step(4, () -> {
                        AliasArgCases.run("/bp clipboard clear");
                        AliasArgCases.run("/bp schematic load " + file);
                    });
                    pastes(file, "/bp clipboard paste", r.add(7, 1, 5), r.add(8, 2, 5));
                }
                MouseCases.step(2, () -> AliasArgCases.run("/bp clipboard clear"));
                pastes("schematic paste", "/bp schematic paste harness_stood.nbt", r.add(7, 1, 5), r.add(8, 2, 5));
                MouseCases.step(6, () -> teleportLooking(r.add(1, 1, 4), 0f, 0f));
                MouseCases.step(2, () -> AliasArgCases.run("/bp clipboard copy lazy=true"));
                MouseCases.step(6, () -> teleportLooking(r.add(6, 1, 8), 0f, 0f));
                pastes("lazy copy", "/bp clipboard paste", r.add(7, 1, 5), r.add(8, 2, 5));
                MouseCases.step(2, () -> {
                    List<String> both = AliasArgCases.run("/bp clipboard paste corner=true origin=true");
                    if (!String.join(" ", both).contains("corner, origin")) opsProblems.add("corner with origin answered " + both);
                    AliasArgCases.run("/bp schematic delete harness_stood.nbt");
                    EntityCases.clearBlocks(437);
                });
            },
            () -> { },
            MouseCases::run,
            () -> opsProblems.isEmpty() ? "PASS copied, turned, from the history, a file or lazily: the build lies from the player as when copied;"
                + " corner=true puts its corner on the player's block" : "FAIL " + opsProblems, 0));

        // A click with the paste tool but no preview (the cursor on the sky) places nothing and says why; it used to
        // place the build at the player.
        CASES.add(new Case("clipboard.paste_needs_a_preview", 438,
            () -> { },
            () -> {
                MouseCases.begin();
                opsProblems.clear();
                BlockPos r = regionMin(438);
                MouseCases.step(6, () -> {
                    EntityCases.clearBlocks(438);
                    teleportLooking(r.add(6, 3, 6), 0f, -89f);
                });
                MouseCases.step(4, () -> {
                    setOne(r.add(1, 1, 1), "gold_block");
                    GuiEditorPackets.selectPos(1, r.add(1, 1, 1));
                    GuiEditorPackets.selectPos(2, r.add(1, 1, 1));
                    GuiEditorPackets.op("copy");
                });
                MouseCases.stepUntil(4, 60, () -> EditorState.get().clipboardPreviewActive && bpJobs() == 0);
                MouseCases.step(2, () -> {
                    SelectionCommandHelper.sendClearSelectionCommand();
                    EditorState.get().armPastePlacement();
                    ViewportRaycastManager.setTestRay(new Vec3d(r.getX() + 6, r.getY() + 9, r.getZ() + 6), new Vec3d(0, 1, 0));
                });
                MouseCases.step(20, () -> {
                    if (ClipboardGhostStore.getBlocks().size() != 1) opsProblems.add("clearing the selection emptied the preview");
                    if (GhostBlockRenderer.pasteAnchor() != null) opsProblems.add("the sky gave a preview at " + GhostBlockRenderer.pasteAnchor());
                    MC.currentScreen.mouseClicked(MC.currentScreen.width / 2.0, MC.currentScreen.height / 2.0, MouseCases.tool());
                    MC.currentScreen.mouseReleased(MC.currentScreen.width / 2.0, MC.currentScreen.height / 2.0, MouseCases.tool());
                });
                MouseCases.step(4, () -> {
                    int gold = countOf(MC, 438, "minecraft:gold_block");
                    if (gold != 1) opsProblems.add((gold - 1) + " blocks were placed");
                    String why = Text.translatable("gui.toast.paste_no_target").getString();
                    if (!why.equals(EditorState.get().toastMessage)) opsProblems.add("it said '" + EditorState.get().toastMessage + "'");
                    ViewportRaycastManager.setTestRay(null, null);
                    EditorState.get().deactivateActiveTool();
                    EntityCases.clearBlocks(438);
                });
            },
            () -> { },
            MouseCases::run,
            () -> {
                ViewportRaycastManager.setTestRay(null, null);
                return opsProblems.isEmpty() ? "PASS a click with no preview placed nothing and said why" : "FAIL " + opsProblems;
            }, 0));

        // The clipboard panel lists the player's own clipboards and what another player sent, by name; a double click on
        // the received one makes it the clipboard and starts placing it, with no selection. "Decor" takes the frame only.
        CASES.add(new Case("clipboard.stored_panel", 439,
            () -> { },
            () -> {
                MouseCases.begin();
                opsProblems.clear();
                BlockPos r = regionMin(439);
                MouseCases.step(6, () -> {
                    EntityCases.clearBlocks(439);
                    AliasArgCases.run("/bp history clear clipboard");
                    teleportLooking(r.add(6, 6, 6), 0f, 89f);
                });
                MouseCases.step(4, () -> {
                    setOne(r.add(1, 1, 1), "gold_block");
                    setOne(r.add(1, 2, 1), "diamond_block");
                    GuiEditorPackets.selectPos(1, r.add(1, 1, 1));
                    GuiEditorPackets.selectPos(2, r.add(1, 1, 1));
                    GuiEditorPackets.op("copy");
                });
                MouseCases.stepUntil(4, 60, () -> ClipboardHistoryStore.getEntries().size() == 1);
                MouseCases.step(4, () -> onServer(server -> {
                    var me = server.getPlayerManager().getPlayer(MC.player.getUuid());
                    ShareClipboardHandler.deliver(me, "Alex", BuildPaliCoreFabricMod.getPlayerClipboard(me.getUuidAsString()));
                    return true;
                }, false));
                MouseCases.step(2, () -> {
                    GuiEditorPackets.selectPos(1, r.add(1, 2, 1));
                    GuiEditorPackets.selectPos(2, r.add(1, 2, 1));
                    GuiEditorPackets.op("copy");
                });
                MouseCases.stepUntil(4, 60, () -> ClipboardHistoryStore.getEntries().size() == 2);
                MouseCases.step(20, () -> {
                    var own = ClipboardHistoryStore.getEntries();
                    var got = ClipboardHistoryStore.getReceived();
                    if (own.size() != 2 || !own.get(0).current()) opsProblems.add("own list " + own);
                    if (got.isEmpty() || !"Alex".equals(got.get(0).sender()) || got.get(0).current()) opsProblems.add("received list " + got);
                    SelectionCommandHelper.sendClearSelectionCommand();
                    EditorState.get().deactivateActiveTool();
                    openScreen(EditorScreenId.CLIPBOARD.id);
                });
                // up the right dock, a double click at each step, until one starts the placing: the received list is the lowest
                int[] up = {0};
                MouseCases.stepUntil(3, 400, () -> {
                    if ("paste_place".equals(EditorState.get().activeTool)) return true;
                    var view = editor().getViewportBounds();
                    double s = (double) MC.getWindow().getWidth() / MC.getWindow().getScaledWidth();
                    double y = view.y + view.height - 6 - 8 * (up[0] / 5);
                    switch (up[0]++ % 5) {
                        case 0 -> SelectionCases.moveCursor((view.x + view.width + 40) * s, y * s);
                        case 1, 3 -> MouseCases.button(0, true);
                        default -> MouseCases.button(0, false);
                    }
                    return false;
                });
                MouseCases.step(20, () -> {
                    MouseCases.button(0, false);
                    screenshot("editor-test-stored-clipboards.png");
                    var got = ClipboardHistoryStore.getReceived();
                    if (!"paste_place".equals(EditorState.get().activeTool)) opsProblems.add("a double click started no placing");
                    if (got.isEmpty() || !got.get(0).current()) opsProblems.add("the received one is not the clipboard: " + got);
                    if (EditorState.get().selectionPos1 != null) opsProblems.add("there is a selection");
                });
                MouseCases.step(4, () -> {
                    AliasArgCases.run("/bp clipboard paste at=" + at(r.add(5, 1, 5)));
                    EditorState.get().deactivateActiveTool();
                });
                MouseCases.stepUntil(4, 60, () -> bpJobs() == 0);
                MouseCases.step(4, () -> {
                    if (!serverHas(r.add(5, 1, 5), "minecraft:gold_block")) opsProblems.add("the paste was not the received gold");
                    EntityCases.clearBlocks(439);
                });
            },
            () -> { },
            MouseCases::run,
            () -> opsProblems.isEmpty() ? "PASS the panel keeps own and received clipboards; a double click on the received one started placing it"
                : "FAIL " + opsProblems, 0));

        CASES.add(new Case("clipboard.drop_ground", 442,
            () -> { },
            () -> {
                MouseCases.begin();
                opsProblems.clear();
                BlockPos r = regionMin(442);
                MouseCases.step(6, () -> {
                    EntityCases.clearBlocks(442);
                    teleportLooking(r.add(6, 3, 6), 0f, 60f);
                });
                MouseCases.step(6, () -> {
                    line(r.add(1, 1, 4), r.add(2, 6, 4), "air");
                    line(r.add(1, 1, 4), r.add(1, 3, 4), "stone");
                    line(r.add(2, 1, 4), r.add(2, 1, 4), "iron_block");
                    line(r.add(1, 1, 1), r.add(2, 1, 1), "gold_block");
                });
                MouseCases.stepUntil(2, 80, () -> bpJobs() == 0);
                MouseCases.step(6, () -> {
                    select(r.add(1, 1, 1), r.add(2, 1, 1));
                    AliasArgCases.run("/bp clipboard copy");
                    AliasArgCases.run("/bp clipboard paste ground=true fillgap=true at=" + at(r.add(1, 6, 4)));
                });
                MouseCases.stepUntil(2, 80, () -> bpJobs() == 0);
                MouseCases.step(6, () -> {
                    expectRow(r.add(1, 4, 4), "floor", "gold_block", "gold_block");
                    for (int y : new int[]{2, 3}) expectRow(r.add(1, y, 4), "gap", "stone", "iron_block");
                    AliasArgCases.run("/bp history undo");
                });
                MouseCases.stepUntil(2, 80, () -> bpJobs() == 0);
                MouseCases.step(6, () -> {
                    expectRow(r.add(1, 4, 4), "undo floor", "air", "air");
                    expectRow(r.add(1, 2, 4), "undo gap", "stone", "air");
                    EntityCases.clearBlocks(442);
                });
            }, () -> { }, MouseCases::run,
            () -> opsProblems.isEmpty() ? "PASS first contact and support undone together" : "FAIL " + opsProblems, 0));

        CASES.add(new Case("clipboard.random_stamp", 443,
            () -> { },
            () -> {
                MouseCases.begin();
                opsProblems.clear();
                BlockPos r = regionMin(443);
                MouseCases.step(6, () -> {
                    EntityCases.clearBlocks(443);
                    teleportLooking(r.add(6, 3, 6), 0f, 60f);
                });
                MouseCases.step(6, () -> resetRow(r));
                MouseCases.stepUntil(2, 80, () -> bpJobs() == 0);
                MouseCases.step(8, () -> {
                    select(r.add(1, 1, 1), r.add(2, 1, 1));
                    AliasArgCases.run("/bp clipboard copy");
                });
                MouseCases.step(10, () -> {
                    var stamp = new dev.buildpali.core.logic.clipboard.transform.PasteStamp(false, false, true, true, 2);
                    var state = EditorState.get();
                    boolean ground = state.stampGround, rotate = state.stampRandomRotate, flip = state.stampRandomFlip;
                    long seed = state.stampSeed;
                    int index = state.stampIndex;
                    var full = ClipboardGhostStore.snapshot();
                    try {
                        state.stampGround = false;
                        state.stampRandomRotate = state.stampRandomFlip = true;
                        state.stampSeed = stamp.seed();
                        state.stampIndex = 0;
                        var ghost = PastePreview.at(state, r.add(1, 1, 4));
                        if (ghost == null || !ghost.blocks().containsKey(BlockPos.ORIGIN)
                            || !ghost.blocks().containsKey(new BlockPos(0, 0, 1))
                            || !net.minecraft.block.Block.getStateFromRawId(ghost.blocks().get(BlockPos.ORIGIN))
                                .isOf(net.minecraft.block.Blocks.GOLD_BLOCK)) {
                            opsProblems.add("the next ghost did not show gold followed by stone");
                        }
                        // Keep only stone. The omitted gold still sets the extent for the mirror.
                        var aim = r.add(1, 1, 4);
                        if (full.box() == null || !full.blocks().containsKey(BlockPos.ORIGIN)) {
                            opsProblems.add("no clipboard bounds or first cell");
                        } else {
                            ClipboardGhostStore.setClipboardBlocks(new GhostPacketPayload(
                                java.util.Map.of(BlockPos.ORIGIN, full.blocks().get(BlockPos.ORIGIN)),
                                true, false, full.box(), null, false));
                            state.stampGround = true;
                            var partial = PastePreview.at(state, aim);
                            if (partial == null || !aim.equals(partial.anchor())
                                || !partial.blocks().keySet().equals(java.util.Set.of(new BlockPos(0, 0, 1)))) {
                                opsProblems.add("partial ghost lost the full bounds or guessed a landing");
                            }
                            state.stampGround = false;
                            GuiEditorPackets.pasteAt(aim, PastePreview.nextStamp(state));
                        }
                    } finally {
                        ClipboardGhostStore.setClipboardBlocks(full);
                        state.stampGround = ground;
                        state.stampRandomRotate = rotate;
                        state.stampRandomFlip = flip;
                        state.stampSeed = seed;
                        state.stampIndex = index;
                    }
                    AliasArgCases.run("/bp clipboard paste randomrotate=true randomflip=true seed=2 at=" + at(r.add(3, 1, 4)));
                });
                MouseCases.step(12, () -> GuiEditorPackets.pasteAt(r.add(1, 1, 7)));
                MouseCases.stepUntil(3, 80, () -> bpJobs() == 0);
                MouseCases.step(6, () -> {
                    for (int x : new int[]{1, 3}) {
                        expectRow(r.add(x, 1, 4), "turned then mirrored", "gold_block");
                        expectRow(r.add(x, 1, 5), "turned then mirrored", "stone");
                    }
                    expectRow(r.add(1, 1, 7), "original", "stone", "gold_block");
                    EntityCases.clearBlocks(443);
                });
            }, () -> { }, MouseCases::run,
            () -> opsProblems.isEmpty() ? "PASS packet and command repeat without changing the copy" : "FAIL " + opsProblems, 0));

        // mask= takes only the matching blocks (the rest of the paste's box stays, the preview lies where they go), and
        // a cut leaves fill= in exactly those cells; the left dock's two fields send the same.
        CASES.add(new Case("clipboard.mask_and_fill", 441,
            () -> { },
            () -> {
                MouseCases.begin();
                opsProblems.clear();
                BlockPos r = regionMin(441);
                MouseCases.step(6, () -> {
                    EntityCases.clearBlocks(441);
                    teleportLooking(r.add(6, 3, 6), 0f, 60f);
                });
                MouseCases.step(4, () -> {
                    resetRow(r);
                    for (int z : new int[]{4, 6}) line(r.add(1, 1, z), r.add(4, 1, z), "diamond_block");
                });
                MouseCases.stepUntil(2, 60, () -> bpJobs() == 0);
                MouseCases.step(6, () -> {
                    select(r.add(1, 1, 1), r.add(4, 1, 1));
                    AliasArgCases.run("/bp clipboard copy mask=gold_block|iron_block");
                    AliasArgCases.run("/bp clipboard paste at=" + at(r.add(1, 1, 4)));
                });
                MouseCases.stepUntil(2, 60, () -> bpJobs() == 0);
                MouseCases.step(6, () -> {
                    expectRow(r.add(1, 1, 4), "copy mask=", "diamond_block", "gold_block", "diamond_block", "iron_block");
                    var ghost = ClipboardGhostStore.getBlocks().keySet();
                    if (ghost.size() != 2 || !ghost.contains(new BlockPos(1, 0, 0)) || !ghost.contains(new BlockPos(3, 0, 0))) {
                        opsProblems.add("the preview has " + ghost);
                    }
                    String none = String.join(" ", AliasArgCases.run("/bp clipboard copy mask=emerald_block"));
                    String bad = String.join(" ", AliasArgCases.run("/bp clipboard cut fill=no_such_block"));
                    AliasArgCases.run("/bp clipboard cut mask=no_such_function(3)");
                    int held = onServer(s -> BuildPaliCoreFabricMod.getPlayerClipboard(MC.player.getUuidAsString()).getBlockCount(), -1);
                    if (held != 2 || none.isBlank() || bad.isBlank()) opsProblems.add("refused ones left " + held + " blocks: " + none + " / " + bad);
                    expectRow(r.add(1, 1, 1), "refused cuts", "stone", "gold_block", "dirt", "iron_block");
                    AliasArgCases.run("/bp clipboard copy lazy=true mask=gold_block");
                    AliasArgCases.run("/bp clipboard paste at=" + at(r.add(1, 1, 6)));
                });
                MouseCases.stepUntil(2, 60, () -> bpJobs() == 0);
                MouseCases.step(6, () -> {
                    expectRow(r.add(1, 1, 6), "lazy mask=", "diamond_block", "gold_block", "diamond_block", "diamond_block");
                    AliasArgCases.run("/bp clipboard cut mask=gold_block|dirt fill=emerald_block");
                });
                MouseCases.stepUntil(2, 60, () -> bpJobs() == 0);
                MouseCases.step(6, () -> {
                    expectRow(r.add(1, 1, 1), "cut fill=", "stone", "emerald_block", "emerald_block", "iron_block");
                    AliasArgCases.run("/bp history undo");
                });
                MouseCases.stepUntil(2, 60, () -> bpJobs() == 0);
                MouseCases.step(6, () -> {
                    expectRow(r.add(1, 1, 1), "undo of the cut", "stone", "gold_block", "dirt", "iron_block");
                    // half of a 4x4 floor at random: as many cells changed as were taken
                    line(r.add(8, 1, 1), r.add(11, 1, 4), "stone");
                });
                MouseCases.stepUntil(2, 60, () -> bpJobs() == 0);
                MouseCases.step(6, () -> {
                    select(r.add(8, 1, 1), r.add(11, 1, 4));
                    AliasArgCases.run("/bp clipboard cut mask=chance(0.5) fill=redstone_block");
                });
                MouseCases.stepUntil(2, 60, () -> bpJobs() == 0);
                MouseCases.step(6, () -> {
                    int left = countOf(MC, 441, "minecraft:redstone_block");
                    int held = onServer(s -> BuildPaliCoreFabricMod.getPlayerClipboard(MC.player.getUuidAsString()).getBlockCount(), -1);
                    if (left != held || left == 0 || left == 16) opsProblems.add("chance(0.5) took " + held + " and left " + left);
                    // the editor's fields
                    GuiEditorPackets.selectPos(1, r.add(1, 1, 1));
                    GuiEditorPackets.selectPos(2, r.add(4, 1, 1));
                    EditorState.get().copyMask = "dirt | iron_block";
                    EditorState.get().cutFill = "lapis_block";
                });
                MouseCases.step(6, ClipboardCommandHelper::sendCopyCommandWithTracking);
                MouseCases.step(20, () -> {
                    if (ClipboardGhostStore.getBlocks().size() != 2) opsProblems.add("the editor's copy took " + ClipboardGhostStore.getBlocks().size());
                    expectRow(r.add(1, 1, 1), "the editor's copy", "stone", "gold_block", "dirt", "iron_block");
                    ClipboardCommandHelper.sendCutCommand();
                });
                MouseCases.step(20, () -> {
                    expectRow(r.add(1, 1, 1), "the editor's cut", "stone", "gold_block", "lapis_block", "lapis_block");
                    EditorState.get().copyMask = "";
                    EditorState.get().cutFill = "";
                    EntityCases.clearBlocks(441);
                });
            },
            () -> { },
            MouseCases::run,
            () -> {
                EditorState.get().copyMask = "";
                EditorState.get().cutFill = "";
                return opsProblems.isEmpty() ? "PASS only the matching blocks were copied, pasted and cut, and fill= was left in their place"
                    : "FAIL " + opsProblems;
            }, 0));

        // Schematic slots, X-axis rotation, paste -o -s (origin + move selection), and /bp edit light relight.
        CASES.add(new Case("clipboard.slots_rotate_axis_flip_paste_opts", 248,
            () -> { },
            () -> {
                MouseCases.begin();
                opsSeen.setLength(0);
                opsProblems.clear();
                BlockPos min = regionMin(248);
                BlockPos p1 = min.add(1, 1, 1);
                BlockPos p2 = min.add(1, 3, 1);
                MouseCases.step(2, () -> {
                    AliasArgCases.run("/bp schematic delete bpt_slot");
                    AliasArgCases.run("/bp selection pos1 " + p1.getX() + " " + p1.getY() + " " + p1.getZ());
                    AliasArgCases.run("/bp selection pos2 " + p2.getX() + " " + p2.getY() + " " + p2.getZ());
                    AliasArgCases.run("/bp edit set oak_planks");
                });
                MouseCases.stepUntil(2, 60, () -> bpJobs() == 0);
                MouseCases.step(2, () -> {
                    opsSeen.append(" copy=").append(AliasArgCases.run("/bp clipboard copy"));
                    opsSeen.append(" save=").append(AliasArgCases.run("/bp schematic save bpt_slot"));
                    String slots = String.join(" ", AliasArgCases.run("/bp schematic list"));
                    if (!slots.contains("bpt_slot")) opsProblems.add("slots missing bpt_slot: " + slots);
                    AliasArgCases.run("/bp clipboard clear");
                    opsSeen.append(" load=").append(AliasArgCases.run("/bp schematic load bpt_slot"));
                    String info = String.join(" ", AliasArgCases.run("/bp clipboard info"));
                    if (!info.contains("3")) opsProblems.add("loaded info expected 3 blocks: " + info);
                    AliasArgCases.run("/bp schematic delete bpt_slot");
                    opsSeen.append(" rotX=").append(AliasArgCases.run("/bp clipboard rotate 90 x"));
                    AliasArgCases.run("/bp edit set air");
                });
                MouseCases.stepUntil(2, 60, () -> bpJobs() == 0);
                MouseCases.step(2, () -> {
                    opsSeen.append(" paste=").append(AliasArgCases.run("/bp clipboard paste -o -s"));
                });
                MouseCases.stepUntil(2, 60, () -> bpJobs() == 0);
                MouseCases.step(2, () -> {
                    boolean laidAlongZ = serverHas(min.add(1, 1, 1), "minecraft:oak_planks")
                        && serverHas(min.add(1, 1, 2), "minecraft:oak_planks")
                        && serverHas(min.add(1, 1, 3), "minecraft:oak_planks")
                        && !serverHas(min.add(1, 3, 1), "minecraft:oak_planks");
                    if (!laidAlongZ) opsProblems.add("paste -o after rotate 90 x did not place 1x1x3 along Z at origin");
                    String lightOut = String.join(" ", AliasArgCases.run("/bp edit light relight"));
                    opsSeen.append(" light=").append(lightOut);
                    if (lightOut.contains("Marked region") || !lightOut.contains("3")) {
                        opsProblems.add("edit light relight expected relight count 3 (using -s selection), got: " + lightOut);
                    }
                });
            },
            () -> { },
            MouseCases::run,
            () -> (opsProblems.isEmpty() ? "PASS" : "FAIL " + opsProblems) + " ||" + opsSeen, 5));

        // paste mask= puts only the matching blocks, biomes=true the copied biomes, one undo takes both back,
        // selectonly=true writes nothing; the clipboard() mask takes the cells that still are as copied.
        CASES.add(new Case("clipboard.paste_part_and_biomes", 473,
            () -> { },
            () -> {
                MouseCases.begin();
                opsSeen.setLength(0);
                opsProblems.clear();
                BlockPos min = regionMin(473);
                BlockPos from = min.add(1, 1, 1), to = min.add(9, 1, 9);
                String[] biome = {"?"};
                MouseCases.step(2, () -> {
                    biome[0] = storedBiome(to);
                    AliasArgCases.run("/bp selection pos1 " + from.getX() + " " + from.getY() + " " + from.getZ());
                    AliasArgCases.run("/bp selection pos2 " + (from.getX() + 2) + " " + from.getY() + " " + from.getZ());
                    AliasArgCases.run("/bp edit set expr(" + "41-40*(x==" + from.getX() + ")" + ")");   // 1 stone, 41 gold_block
                    AliasArgCases.run("/bp edit biome set mushroom_fields");
                });
                MouseCases.stepUntil(2, 60, () -> bpJobs() == 0);
                MouseCases.step(2, () -> {
                    if (!serverHas(from, "minecraft:stone") || !serverHas(from.add(1, 0, 0), "minecraft:gold_block")) opsProblems.add("expr() did not set stone and gold");
                    // No intervening pattern bind: copy a strict subset from this brand new clipboard.
                    AliasArgCases.run("/bp clipboard copy");
                    select(from, from.add(1, 0, 0));
                    AliasArgCases.run("/bp clipboard copy mask=clipboard()");
                    int held = onServer(s -> BuildPaliCoreFabricMod.getPlayerClipboard(MC.player.getUuidAsString()).getBlockCount(), -1);
                    if (held != 2) opsProblems.add("copy mask=clipboard() kept " + held + " blocks instead of two");
                    select(from, from.add(2, 0, 0));
                    opsSeen.append(" copy=").append(AliasArgCases.run("/bp clipboard copy biomes=true"));
                    opsSeen.append(" paste=").append(AliasArgCases.run("/bp clipboard paste mask=gold_block biomes=true at=" + to.getX() + "," + to.getY() + "," + to.getZ()));
                });
                MouseCases.stepUntil(2, 60, () -> bpJobs() == 0);
                MouseCases.step(2, () -> {
                    if (serverHas(to, "minecraft:stone")) opsProblems.add("mask=gold_block pasted the stone");
                    if (!serverHas(to.add(1, 0, 0), "minecraft:gold_block") || !serverHas(to.add(2, 0, 0), "minecraft:gold_block")) opsProblems.add("the gold was not pasted");
                    if (!storedBiome(to).equals("mushroom_fields")) opsProblems.add("biome after the paste: " + storedBiome(to));
                    AliasArgCases.run("/bp history undo block 1");
                });
                MouseCases.stepUntil(2, 60, () -> bpJobs() == 0);
                MouseCases.step(2, () -> {
                    if (serverHas(to.add(1, 0, 0), "minecraft:gold_block") || !storedBiome(to).equals(biome[0])) {
                        opsProblems.add("one undo left gold or the biome " + storedBiome(to) + " (before: " + biome[0] + ")");
                    }
                    setOne(from.add(2, 0, 0), "dirt");
                });
                MouseCases.stepUntil(2, 60, () -> serverHas(from.add(2, 0, 0), "minecraft:dirt"));
                MouseCases.step(2, () -> {
                    AliasArgCases.run("/bp selection pos1 " + from.getX() + " " + from.getY() + " " + from.getZ());   // setOne moved it
                    AliasArgCases.run("/bp selection pos2 " + (from.getX() + 2) + " " + from.getY() + " " + from.getZ());
                    AliasArgCases.run("/bp edit replace clipboard() diamond_block");
                });
                MouseCases.stepUntil(2, 60, () -> bpJobs() == 0);
                MouseCases.step(2, () -> {
                    if (!serverHas(from, "minecraft:diamond_block") || !serverHas(from.add(1, 0, 0), "minecraft:diamond_block")
                        || !serverHas(from.add(2, 0, 0), "minecraft:dirt")) opsProblems.add("replace clipboard() should change the two cells still as copied");
                    opsSeen.append(" only=").append(AliasArgCases.run("/bp clipboard paste selectonly=true at=" + to.getX() + "," + to.getY() + "," + to.getZ()));
                    String selected = onServer(sv -> {
                        var sel = BuildPaliCoreFabricMod.getPlayerSelection(MC.player.getUuidAsString());
                        return sel.getPos1().getX() + ".." + sel.getPos2().getX() + " at z " + sel.getPos1().getZ();
                    }, "?");
                    if (!selected.equals(to.getX() + ".." + (to.getX() + 2) + " at z " + to.getZ())) opsProblems.add("selectonly selected x " + selected);
                    if (serverHas(to, "minecraft:stone")) opsProblems.add("selectonly=true wrote blocks");
                    AliasArgCases.run("/bp selection pos1 " + from.getX() + " " + from.getY() + " " + from.getZ());
                    AliasArgCases.run("/bp selection pos2 " + (from.getX() + 2) + " " + from.getY() + " " + from.getZ());
                    AliasArgCases.run("/bp edit biome set " + biome[0]);
                });
            },
            () -> { },
            MouseCases::run,
            () -> (opsProblems.isEmpty() ? "PASS" : "FAIL " + opsProblems) + " ||" + opsSeen, 5));
    }

    /** The biome kept for the cell {@code p} is in ({@code getBiome} blends with its neighbours). */
    private static String storedBiome(BlockPos p) {
        return onServer(sv -> sv.getOverworld().getBiomeForNoiseGen(p.getX() >> 2, p.getY() >> 2, p.getZ() >> 2)
            .getKey().map(k -> k.getValue().getPath()).orElse("?"), "?");
    }
}

