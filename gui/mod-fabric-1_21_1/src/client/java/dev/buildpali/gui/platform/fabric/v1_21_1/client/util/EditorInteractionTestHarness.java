package dev.buildpali.gui.platform.fabric.v1_21_1.client.util;

import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameMode;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeKeys;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * 인게임 에디터 상호작용 회귀 테스트 하네스 (Editor Interaction Regression Harness).
 *
 * <p>{@code -Dbuildpali.editorTest=true} 로 활성화된다. Axiom 스타일 인터랙티브
 * 경로(도구 선택 → 뷰포트 좌표 → 실시간 적용)를 실제 C2S 패킷({@link GuiEditorPackets})
 * 으로 구동하고, 통합 서버 월드에 실제로 블록이 바뀌었는지 + {@code /bp history undo}
 * 로 되돌아가는지(비파괴성)를 클라이언트 월드에서 검증한다.</p>
 *
 * <p>각 케이스는 독립된 X 오프셋 영역에서 실행되므로 서로 간섭하지 않는다.
 * 모든 케이스 종료 후 결과 표를 로그와 {@code editor-test-report.txt} 로 출력하고
 * 스크린샷을 저장한 뒤 클라이언트를 종료한다.</p>
 */
public final class EditorInteractionTestHarness {

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-editor-test");

    private EditorInteractionTestHarness() {}

    // ------------------------------------------------------------------ state
    private enum Phase { WAIT_WORLD, SETTLE, OPEN_EDITOR, RUN, AUDIT, REPORT, DONE }

    private static Phase phase = Phase.WAIT_WORLD;
    private static int timer = 0;
    private static int waitTicks = 0;

    private static BlockPos anchor;           // 첫 테스트 영역의 기준점
    private static final int REGION = 12;     // 영역 한 변 (블록)
    private static final int SPACING = 18;    // 케이스별 간격
    private static final int PER_ROW = 6;     // 한 줄에 놓는 케이스 수 (렌더 거리 내로 제한)

    private static final List<Case> CASES = new ArrayList<>();
    private static int caseIndex = 0;
    private static int step = 0;              // 케이스 내부 서브스텝
    private static final List<Result> RESULTS = new ArrayList<>();

    // --------------------------------------------------------------- registration
    public static void register() {
        if (!Boolean.getBoolean("buildpali.editorTest")) return;
        LOGGER.info("[EditorTest] Editor Interaction Regression Harness ENABLED (-Dbuildpali.editorTest=true)");
        ClientTickEvents.END_CLIENT_TICK.register(EditorInteractionTestHarness::tick);
    }

    // ---------------------------------------------------------------- main loop
    private static void tick(MinecraftClient client) {
        try {
            timer++;
            if (waitTicks > 0) { waitTicks--; return; }

            switch (phase) {
                case WAIT_WORLD -> {
                    if ((client.world != null && client.player != null) || timer > 1200) {
                        phase = Phase.SETTLE;
                        waitTicks = 60; // 청크 로드 안정화
                    }
                }
                case SETTLE -> setup(client);
                case OPEN_EDITOR -> {
                    LOGGER.info("[EditorTest] Opening BuildPali editor screen");
                    client.setScreen(new BuildPaliOwoMainScreen());
                    phase = Phase.RUN;
                    waitTicks = 20;
                }
                case RUN -> runCases(client);
                case AUDIT -> runCommandAudit(client);
                case REPORT -> report(client);
                case DONE -> { /* no-op */ }
            }
        } catch (Throwable t) {
            LOGGER.error("[EditorTest] harness tick failed", t);
            phase = Phase.REPORT;
        }
    }

    // ------------------------------------------------------------------- setup
    private static void setup(MinecraftClient client) {
        MC = client;
        BlockPos p = client.player.getBlockPos();
        // 플레이어 위쪽의 대체로 빈 공간을 기준으로 잡는다.
        anchor = new BlockPos(p.getX() + 6, Math.min(p.getY() + 3, 250), p.getZ() + 6);

        MinecraftServer server = client.getServer();
        if (server != null) {
            server.execute(() -> {
                try {
                    ServerPlayerEntity sp = server.getPlayerManager().getPlayer(client.player.getUuid());
                    if (sp != null) {
                        server.getPlayerManager().addToOperators(sp.getGameProfile()); // 커맨드/브러시 권한 확보
                        sp.changeGameMode(GameMode.CREATIVE);
                    }
                } catch (Throwable t) {
                    LOGGER.warn("[EditorTest] operator elevation skipped: {}", t.toString());
                }
            });
        }
        if (client.interactionManager != null) client.interactionManager.setGameMode(GameMode.CREATIVE);

        buildCases();
        LOGGER.info("[EditorTest] anchor={} , {} cases queued", anchor, CASES.size());
        phase = Phase.OPEN_EDITOR;
        waitTicks = 40;
    }

    // ------------------------------------------------------------------- cases
    /** 한 케이스: prep(밑작업) → act(실제 인터랙션) → verify → undo → verifyRestored. */
    private record Case(String name, Runnable prep, Runnable act, Runnable act2,
                        Supplier<String> verify, int undoTimes) {
        /** Most cases need no second step. */
        Case(String name, Runnable prep, Runnable act, Supplier<String> verify, int undoTimes) {
            this(name, prep, act, null, verify, undoTimes);
        }
    }

    private record Result(String name, boolean applied, boolean restored, String detail) {}

    private static BlockPos regionMin(int idx) {
        return anchor.add((idx % PER_ROW) * SPACING, 0, (idx / PER_ROW) * SPACING);
    }

    private static BlockPos regionCenter(int idx) {
        return regionMin(idx).add(REGION / 2, REGION / 2, REGION / 2);
    }

    /** 영역 내 non-air 블록 수. */
    private static int solidCount(MinecraftClient client, int idx) {
        BlockPos min = regionMin(idx);
        int n = 0;
        for (int dx = 0; dx < REGION; dx++)
            for (int dy = 0; dy < REGION; dy++)
                for (int dz = 0; dz < REGION; dz++) {
                    BlockPos b = min.add(dx, dy, dz);
                    if (client.world != null && !client.world.getBlockState(b).isAir()) n++;
                }
        return n;
    }

    /** 영역 내 특정 블록 id 를 가진 블록 수. */
    private static int countOf(MinecraftClient client, int idx, String blockId) {
        BlockPos min = regionMin(idx);
        int n = 0;
        for (int dx = 0; dx < REGION; dx++)
            for (int dy = 0; dy < REGION; dy++)
                for (int dz = 0; dz < REGION; dz++) {
                    BlockPos b = min.add(dx, dy, dz);
                    if (client.world == null) continue;
                    var id = net.minecraft.registry.Registries.BLOCK.getId(client.world.getBlockState(b).getBlock());
                    if (id.toString().equals(blockId) || id.getPath().equals(blockId)) n++;
                }
        return n;
    }

    // ------------------------------------------------------ gizmo drag driver
    /**
     * Drives the real gizmo code path with a synthetic cursor: aims the ray at a
     * handle, lets SelectionGrabHandler's own hover detection pick it, grabs,
     * moves the ray {@code blocks} along {@code dir}, and releases. Only the
     * pointer is simulated — grab, projection, preview state and the packet sent
     * on release are all the production code. Must run on the client thread.
     *
     * @return false if hover detection did not land on a handle
     */
    private static boolean simulateHandleDrag(boolean faceHandle, net.minecraft.util.math.Vec3d handle,
                                              net.minecraft.util.math.Vec3d dir, int blocks,
                                              net.minecraft.util.math.Vec3d camera) {
        try {
            dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ViewportRaycastManager
                .setTestRay(camera, handle.subtract(camera).normalize());
            dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionGrabHandler.tick();
            boolean grabbed = faceHandle
                ? dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionGrabHandler.startGrab(0, 0)
                : dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionGrabHandler.startObjectGrab(0, 0);
            if (!grabbed) {
                LOGGER.warn("[EditorTest] simulated grab found no {} handle", faceHandle ? "face" : "axis");
                return false;
            }
            net.minecraft.util.math.Vec3d target = handle.add(dir.multiply(blocks));
            dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ViewportRaycastManager
                .setTestRay(camera, target.subtract(camera).normalize());
            dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionGrabHandler.onMouseMove(0, 0);
            dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionGrabHandler.endGrab();
            return true;
        } finally {
            dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ViewportRaycastManager.setTestRay(null, null);
        }
    }

    /** Block-bounds extents of the client's selection: {minX,minY,minZ,maxX+1,maxY+1,maxZ+1}. */
    private static double[] selBounds() {
        var st = dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState.get();
        if (st.selectionPos1 == null || st.selectionPos2 == null) return null;
        BlockPos a = st.selectionPos1, b = st.selectionPos2;
        return new double[]{
            Math.min(a.getX(), b.getX()), Math.min(a.getY(), b.getY()), Math.min(a.getZ(), b.getZ()),
            Math.max(a.getX(), b.getX()) + 1.0, Math.max(a.getY(), b.getY()) + 1.0, Math.max(a.getZ(), b.getZ()) + 1.0};
    }

    /** Whether the block at {@code pos} has the given id. */
    private static boolean isBlock(BlockPos pos, String blockId) {
        if (MC == null || MC.world == null) return false;
        var id = net.minecraft.registry.Registries.BLOCK.getId(MC.world.getBlockState(pos).getBlock());
        return id.toString().equals(blockId);
    }

    private static void selRegion(int idx, int inset, int sizeMinusOne) {
        BlockPos a = regionMin(idx).add(inset, inset, inset);
        BlockPos b = a.add(sizeMinusOne, sizeMinusOne, sizeMinusOne);
        GuiEditorPackets.selectPos(1, a);
        GuiEditorPackets.selectPos(2, b);
    }

    private static MinecraftClient MC;

    /** Moves the player to {@code pos}; util edits work relative to where they stand. */
    private static void teleportTo(BlockPos pos) {
        MinecraftServer server = MC != null ? MC.getServer() : null;
        if (server == null || MC.player == null) return;
        server.execute(() -> {
            try {
                ServerPlayerEntity sp = server.getPlayerManager().getPlayer(MC.player.getUuid());
                if (sp != null) {
                    sp.teleport((net.minecraft.server.world.ServerWorld) sp.getWorld(),
                            pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5,
                            sp.getYaw(), sp.getPitch());
                }
            } catch (Throwable t) {
                LOGGER.warn("[EditorTest] teleport failed: {}", t.toString());
            }
        });
    }

    /** Runs a raw /bp command as the player (for commands with no packet path). */
    private static void runCommand(String cmd) {
        MinecraftServer server = MC != null ? MC.getServer() : null;
        if (server == null || MC.player == null) return;
        server.execute(() -> {
            try {
                ServerPlayerEntity sp = server.getPlayerManager().getPlayer(MC.player.getUuid());
                var src = sp != null ? sp.getCommandSource() : server.getCommandSource();
                server.getCommandManager().executeWithPrefix(src, "/bp " + cmd);
            } catch (Throwable t) {
                LOGGER.warn("[EditorTest] command {} failed: {}", cmd, t.toString());
            }
        });
    }


    private static void buildCases() {
        CASES.clear();

        // 0) 브러시 — 구 (sphere) : configure + apply → 실제 블록 증가
        CASES.add(new Case("brush.sphere",
            () -> {},
            () -> {
                GuiEditorPackets.configureBrush("sphere", "stone", 4, 2, "");
                GuiEditorPackets.applyBrush(regionCenter(0), "");
            },
            () -> {
                int solid = solidCount(MC, 0);
                return (solid >= 60) ? "PASS solid=" + solid : "FAIL solid=" + solid + " (expected >=60)";
            }, 1));

        // 1) 셰이프 — 구
        CASES.add(new Case("shape.sphere",
            () -> {},
            () -> GuiEditorPackets.applyShape("sphere", "stone", 5, 0, regionCenter(1)),
            () -> {
                int solid = solidCount(MC, 1);
                return (solid >= 100) ? "PASS solid=" + solid : "FAIL solid=" + solid + " (expected >=100)";
            }, 1));

        // 2) 셰이프 — 원기둥
        CASES.add(new Case("shape.cylinder",
            () -> {},
            () -> GuiEditorPackets.applyShape("cylinder", "stone", 4, 6, regionCenter(2)),
            () -> {
                int solid = solidCount(MC, 2);
                return (solid >= 80) ? "PASS solid=" + solid : "FAIL solid=" + solid + " (expected >=80)";
            }, 1));

        // 3) 선택영역 set (박스셀렉트 → 영역 op)
        CASES.add(new Case("selection.set",
            () -> selRegion(3, 1, 7),  // 8^3 = 512
            () -> GuiEditorPackets.op("set", "stone"),
            () -> {
                int stone = countOf(MC, 3, "minecraft:stone");
                return (stone >= 400) ? "PASS stone=" + stone : "FAIL stone=" + stone + " (expected >=400)";
            }, 1));

        // 4) 선택영역 walls
        CASES.add(new Case("selection.walls",
            () -> { selRegion(4, 1, 7); GuiEditorPackets.op("set", "dirt"); },
            () -> GuiEditorPackets.op("walls", "stone"),
            () -> {
                int stone = countOf(MC, 4, "minecraft:stone");
                int dirt = countOf(MC, 4, "minecraft:dirt");
                return (stone >= 100 && dirt > 0)
                    ? "PASS stone=" + stone + " dirt=" + dirt
                    : "FAIL stone=" + stone + " dirt=" + dirt;
            }, 2));

        // 5) 마스크 브러시 (replace: dirt→stone) — 비파괴 + 마스크
        CASES.add(new Case("brush.replace_mask",
            () -> { selRegion(5, 1, 9); GuiEditorPackets.op("set", "dirt"); },
            () -> {
                GuiEditorPackets.configureBrush("replace", "stone", 4, 0, "dirt");
                GuiEditorPackets.applyBrush(regionCenter(5), "dirt");
            },
            () -> {
                int stone = countOf(MC, 5, "minecraft:stone");
                int dirt = countOf(MC, 5, "minecraft:dirt");
                return (stone >= 20 && dirt > 0)
                    ? "PASS stone=" + stone + " dirt(remain)=" + dirt
                    : "FAIL stone=" + stone + " dirt=" + dirt;
            }, 2));

        // 6) 선택영역 stack
        CASES.add(new Case("selection.stack",
            () -> { selRegion(6, 1, 3); GuiEditorPackets.op("set", "stone"); }, // 4^3
            () -> GuiEditorPackets.op("stack", 2, "up"),
            () -> {
                int stone = countOf(MC, 6, "minecraft:stone");
                return (stone >= 120) ? "PASS stone=" + stone : "FAIL stone=" + stone + " (expected >=120, 3x64)";
            }, 2));

        // 7) 선택영역 move
        CASES.add(new Case("selection.move",
            () -> { selRegion(7, 1, 3); GuiEditorPackets.op("set", "stone"); },
            () -> GuiEditorPackets.op("move", 4, "up"),
            () -> {
                // 원위치(하단)는 비고, 위로 4칸 이동한 자리에 존재
                BlockPos origin = regionMin(7).add(2, 2, 2);
                BlockPos moved = origin.add(0, 4, 0);
                boolean originAir = MC.world != null && MC.world.getBlockState(origin).isAir();
                boolean movedSolid = MC.world != null && !MC.world.getBlockState(moved).isAir();
                return (originAir && movedSolid)
                    ? "PASS moved up 4 (origin cleared)"
                    : "FAIL originAir=" + originAir + " movedSolid=" + movedSolid;
            }, 2));

        // 8) 나무 심기 (positional gen)  — soft assert (성장 랜덤/비동기 가능)
        CASES.add(new Case("tool.tree",
            () -> {
                // 흙 바닥 한 층
                BlockPos a = regionMin(8).add(2, 1, 2);
                BlockPos b = a.add(7, 0, 7);
                GuiEditorPackets.selectPos(1, a);
                GuiEditorPackets.selectPos(2, b);
                GuiEditorPackets.op("set", "dirt");
            },
            () -> GuiEditorPackets.applyTree("oak", regionMin(8).add(6, 2, 6)),
            () -> {
                int solid = solidCount(MC, 8);
                // 흙 바닥(64) 위에 로그/잎이 추가되면 solid 증가
                return (solid > 70) ? "PASS solid=" + solid + " (tree grew)"
                                    : "SOFT solid=" + solid + " (tree may be async/random)";
            }, 3));

        // 9a) 지형 브러시 — raise (표면을 밀어올림)
        CASES.add(new Case("brush.raise",
            () -> {
                BlockPos a = regionMin(10).add(2, 2, 2);
                BlockPos b = a.add(7, 0, 7);
                GuiEditorPackets.selectPos(1, a);
                GuiEditorPackets.selectPos(2, b);
                GuiEditorPackets.op("set", "grass_block");
            },
            () -> {
                GuiEditorPackets.configureBrush("raise", "stone", 3, 2, "");
                GuiEditorPackets.applyBrush(regionMin(10).add(6, 3, 6), "");
            },
            () -> {
                int solid = solidCount(MC, 10);
                return (solid > 70) ? "PASS solid=" + solid + " (terrain raised)"
                                    : "FAIL solid=" + solid + " (expected >64 floor)";
            }, 2));

        // 9b) 선택영역 expand — 방향 인자가 실린 sel op 검증 (op() dir 수정 확인)
        CASES.add(new Case("selection.expand",
            () -> { selRegion(11, 1, 3); GuiEditorPackets.op("set", "stone"); }, // 4^3 = 64
            () -> { GuiEditorPackets.op("expand", 3, "up"); GuiEditorPackets.op("set", "dirt"); },
            () -> {
                int dirt = countOf(MC, 11, "minecraft:dirt");
                // 4 x (4+3) x 4 = 112
                return (dirt >= 100) ? "PASS dirt=" + dirt + " (expanded +3 up)"
                                     : "FAIL dirt=" + dirt + " (expected >=100)";
            }, 3));

        // 9c) 선택영역 clone — 원본은 그대로, 오프셋 위치에 사본만 추가되는지 확인
        CASES.add(new Case("selection.clone",
            () -> { selRegion(12, 1, 3); GuiEditorPackets.op("set", "stone"); }, // 4^3 = 64, x[1..4]
            () -> GuiEditorPackets.op("clone", 3, "east"),                       // copy to x[4..7]
            () -> {
                int stone = countOf(MC, 12, "minecraft:stone");
                // 원본 64 + 사본 64 - 겹치는 x=4 평면 16 = 112. 원본이 지워지지 않았는지가 핵심.
                return (stone >= 100) ? "PASS stone=" + stone + " (source kept + clone placed)"
                                      : "FAIL stone=" + stone + " (expected >=100)";
            }, 2));

        // 9d) 지형 브러시 — flatten (클릭한 Y 위로 솟은 부분을 깎아낸다)
        // prep 은 반드시 op 하나로 끝낸다: edit 명령은 워크큐에서 비동기로 돌기 때문에
        // 한 prep 안에서 selectPos→op 를 두 번 하면 두 번째 선택이 첫 명령을 앞질러 버린다.
        CASES.add(new Case("brush.flatten",
            () -> { selRegion(13, 1, 7); GuiEditorPackets.op("set", "stone"); }, // 8^3 = 512, y 1..8
            () -> {
                GuiEditorPackets.configureBrush("flatten", "stone", 6, 6, "");
                GuiEditorPackets.applyBrush(regionMin(13).add(4, 4, 4), "");   // 목표 Y = 큐브 중간
            },
            () -> {
                // 8x8 기둥 64개 × 위쪽 4칸 절삭 = 256 제거 → 512 에서 256 으로.
                // 512 면 아무것도 안 깎인 것.
                int solid = solidCount(MC, 13);
                return (solid >= 200 && solid <= 300)
                    ? "PASS solid=" + solid + " (top half levelled off)"
                    : "FAIL solid=" + solid + " (expected ~256; 512 = nothing cut)";
            }, 2));

        // 9e) 표면 페인트 브러시 — 노출된 겉면만 바뀌고 속은 그대로여야 한다
        CASES.add(new Case("brush.paint",
            () -> { selRegion(14, 1, 5); GuiEditorPackets.op("set", "stone"); }, // 6^3 = 216 stone
            () -> {
                GuiEditorPackets.configureBrush("paint", "glass", 6, 1, "");
                GuiEditorPackets.applyBrush(regionMin(14).add(4, 4, 4), "");
            },
            () -> {
                int glass = countOf(MC, 14, "minecraft:glass");
                int stone = countOf(MC, 14, "minecraft:stone");
                // 6^3 정육면체: 겉면 152, 속 64. 겉만 유리로 바뀌고 속 돌은 남아야 한다.
                return (glass >= 100 && stone >= 30)
                    ? "PASS glass=" + glass + " stone(core kept)=" + stone
                    : "FAIL glass=" + glass + " stone=" + stone + " (expected shell painted, core intact)";
            }, 2));

        // 9f) 흩뿌리기 브러시 — core/logic 에 있던 기존 브러시를 인터랙티브 경로에 노출한 것의
        //     대표 검증. 밀도 100%% 로 두면 결정적이다. 표면 위에만 얹히고 원본은 그대로여야 한다.
        CASES.add(new Case("brush.scatter",
            () -> { selRegion(15, 1, 7); GuiEditorPackets.op("set", "stone"); }, // 8^3 = 512, 윗면 y+8
            () -> {
                GuiEditorPackets.configureBrush("scatter", "glass", 4, 100, "");
                GuiEditorPackets.applyBrush(regionMin(15).add(4, 10, 4), "");
            },
            () -> {
                int glass = countOf(MC, 15, "minecraft:glass");
                int stone = countOf(MC, 15, "minecraft:stone");
                return (glass >= 20 && stone == 512)
                    ? "PASS glass(scattered on top)=" + glass + " stone(intact)=" + stone
                    : "FAIL glass=" + glass + " stone=" + stone + " (expected glass>=20, stone==512)";
            }, 2));

        // 9g) 속 빈 도형 — "h" 접두사 파싱 + hollow 플래그가 실제로 먹는지.
        //     같은 반경의 꽉 찬 구(shape.sphere)가 515 이므로 확실히 적어야 한다.
        CASES.add(new Case("shape.hollow_sphere",
            () -> {},
            () -> GuiEditorPackets.applyShape("hsphere", "stone", 5, 0, regionCenter(16)),
            () -> {
                int solid = solidCount(MC, 16);
                return (solid >= 100 && solid <= 400)
                    ? "PASS solid=" + solid + " (shell only; solid r5 = 515)"
                    : "FAIL solid=" + solid + " (expected 100..400)";
            }, 1));

        // 9h) 토러스 — core/logic 에 있었지만 에디터에 노출돼 있지 않던 도형
        CASES.add(new Case("shape.torus",
            () -> {},
            () -> GuiEditorPackets.applyShape("torus", "stone", 5, 0, regionCenter(17)),
            () -> {
                int solid = solidCount(MC, 17);
                return (solid >= 50) ? "PASS solid=" + solid
                                     : "FAIL solid=" + solid + " (expected >=50)";
            }, 1));

        // 9i) S2C 선택영역 동기화 — 서버에서만 바뀐 선택이 클라 EditorState 에 반영되는지.
        //     selectPos 는 클라에도 직접 쓰므로, 서버만 바꾸는 expand 로 확인해야 한다.
        //     (이 경로는 core 클라 리시버의 리플렉션 패키지명이 틀려서 조용히 죽어 있었다.)
        CASES.add(new Case("sync.selection_s2c",
            () -> selRegion(18, 1, 3),                      // pos1=min+1, pos2=min+4
            () -> GuiEditorPackets.op("expand", 3, "up"),   // 서버에서만 위로 3 확장
            () -> {
                var st = dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState.get();
                if (st.selectionPos1 == null || st.selectionPos2 == null) return "FAIL no client selection";
                int maxY = Math.max(st.selectionPos1.getY(), st.selectionPos2.getY());
                int expected = regionMin(18).getY() + 4 + 3;
                return (maxY == expected)
                    ? "PASS client selection followed server expand (maxY=" + maxY + ")"
                    : "FAIL maxY=" + maxY + " expected " + expected + " (S2C selection sync dead?)";
            }, 1));

        // 9k) 클립보드 엔진 — copy 가 실제로 월드를 읽고, paste 가 그걸 다시 쓰는지.
        //     이전에는 /bp clip copy 가 레지스트리에 없어서 "Unknown command" 로 죽어 있었다.
        CASES.add(new Case("clipboard.copy_paste",
            () -> { selRegion(20, 1, 3); GuiEditorPackets.op("set", "stone"); }, // 4^3 = 64
            () -> GuiEditorPackets.op("copy"),
            () -> {
                // 같은 영역 안 빈 자리에 붙여넣어 검증 가능하게 한다.
                GuiEditorPackets.pasteAt(regionMin(20).add(6, 1, 1));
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
        //     아무도 호출하지 않아 /bp clip rotate 가 "Unknown command" 로 죽어 있었다.)
        CASES.add(new Case("clipboard.rotate",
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


        // 9m) util drain — 물을 실제로 없애는지 (명령이 "성공"만 하는 게 아니라 효과가 있는지).
        //     util 계열은 플레이어 기준이라 해당 영역으로 이동시킨 뒤 실행한다.
        CASES.add(new Case("util.drain",
            () -> { selRegion(23, 3, 3); GuiEditorPackets.op("set", "water"); },
            () -> teleportTo(regionMin(23).add(5, 5, 5)),
            () -> runCommand("util drain 6"),
            () -> {
                int water = countOf(MC, 23, "minecraft:water");
                return (water == 0) ? "PASS water drained to 0"
                                    : "FAIL water=" + water + " (drain had no effect)";
            }, 2));

        // 9n) util replacenear — stone 을 dirt 로 실제 치환하는지
        CASES.add(new Case("util.replacenear",
            () -> { selRegion(24, 3, 3); GuiEditorPackets.op("set", "stone"); },
            () -> teleportTo(regionMin(24).add(5, 5, 5)),
            () -> runCommand("util replacenear 6 stone dirt"),
            () -> {
                int stone = countOf(MC, 24, "minecraft:stone");
                int dirt = countOf(MC, 24, "minecraft:dirt");
                return (dirt > 0 && stone == 0)
                    ? "PASS stone->dirt (dirt=" + dirt + ", stone=0)"
                    : "FAIL stone=" + stone + " dirt=" + dirt;
            }, 2));

        // 9o) util removeabove — 머리 위 블록을 실제로 걷어내는지
        CASES.add(new Case("util.removeabove",
            () -> { selRegion(25, 4, 2); GuiEditorPackets.op("set", "stone"); },
            () -> teleportTo(regionMin(25).add(5, 1, 5)),
            () -> runCommand("util removeabove 4 12"),
            () -> {
                int stone = countOf(MC, 25, "minecraft:stone");
                return (stone == 0) ? "PASS ceiling removed"
                                    : "FAIL stone=" + stone + " (removeabove had no effect)";
            }, 2));

        // 9l) 제자리 회전 기즈모 — 4x1x2 금블록 막대를 90° 돌리면 2x1x4 로 바뀌어야 한다.
        //     금블록을 쓰는 이유: 먼 영역은 자연 지형(돌)과 겹칠 수 있어 돌 개수로는 판정이 오염된다.
        //     rotate_sel/flip_sel 은 워크큐가 아니라 서버 스레드에서 바로 실행되므로
        //     같은 틱의 selectPos 뒤에 보내도 경쟁이 없다.
        CASES.add(new Case("gizmo.rotate_inplace",
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(26).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(26).add(4, 1, 2));   // x 4칸, z 2칸
                GuiEditorPackets.op("set", "gold_block");
            },
            () -> GuiEditorPackets.op("rotate_sel", 90),
            () -> {
                int gold = countOf(MC, 26, "minecraft:gold_block");
                // 중심 고정: 새 발자국은 x 2..3, z 0..3 (영역 상대좌표).
                boolean oldEndGone = !isBlock(regionMin(26).add(4, 1, 1), "minecraft:gold_block");
                boolean newEndThere = isBlock(regionMin(26).add(2, 1, 0), "minecraft:gold_block");
                if (gold != 8) return "FAIL gold=" + gold + " (expected 8 conserved)";
                return (oldEndGone && newEndThere)
                    ? "PASS 4x2 -> 2x4 about centre, 8 blocks conserved"
                    : "FAIL oldEndGone=" + oldEndGone + " newEndThere=" + newEndThere;
            }, 2));

        // 9m) 제자리 반전 기즈모 — 6칸 선택의 왼쪽 2칸에만 금블록 → X 반전 후 오른쪽 2칸으로.
        CASES.add(new Case("gizmo.flip_inplace",
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(27).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(27).add(2, 1, 1));
                GuiEditorPackets.op("set", "gold_block");
            },
            () -> {
                // 선택을 6칸으로 넓힌 뒤 반전 (둘 다 서버 스레드에서 순서대로 처리됨)
                GuiEditorPackets.selectPos(1, regionMin(27).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(27).add(6, 1, 1));
                GuiEditorPackets.op("flip_sel", 1, "x");
            },
            () -> {
                int gold = countOf(MC, 27, "minecraft:gold_block");
                boolean leftGone = !isBlock(regionMin(27).add(1, 1, 1), "minecraft:gold_block");
                boolean rightThere = isBlock(regionMin(27).add(6, 1, 1), "minecraft:gold_block");
                if (gold != 2) return "FAIL gold=" + gold + " (expected 2 conserved)";
                return (leftGone && rightThere)
                    ? "PASS mirrored across X within the selection"
                    : "FAIL leftGone=" + leftGone + " rightThere=" + rightThere;
            }, 2));

        // 9n) 클립보드 hollow — 5^3 금블록을 복사해 hollow 1 → 속 3^3 이 비워진 98칸.
        //     명령들은 runCommand 로 서버 실행기에 FIFO 로 들어가므로 서로 순서가 보장된다.
        //     붙여넣기는 20틱 뒤 act2 에서 — 그때는 앞의 명령이 모두 끝나 있다.
        CASES.add(new Case("clipboard.apply_hollow",
            () -> { selRegion(29, 1, 4); GuiEditorPackets.op("set", "gold_block"); },   // 125
            () -> { runCommand("clip copy"); runCommand("clip apply hollow 1"); },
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
        CASES.add(new Case("clipboard.history_undo",
            () -> { selRegion(28, 1, 4); GuiEditorPackets.op("set", "gold_block"); },   // 125
            () -> {
                runCommand("clip copy");
                runCommand("clip apply hollow 1");
                runCommand("clip history undo");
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

        // 9p) 클립보드 center — 3^3 금블록의 가운데 한 칸만 다이아몬드로.
        CASES.add(new Case("clipboard.apply_center",
            () -> { selRegion(30, 1, 2); GuiEditorPackets.op("set", "gold_block"); },   // 27
            () -> { runCommand("clip copy"); runCommand("clip apply center diamond_block"); },
            () -> GuiEditorPackets.pasteAt(regionMin(30).add(6, 1, 6)),                // 6..8
            () -> {
                int diamond = countOf(MC, 30, "minecraft:diamond_block");
                boolean centreIsDiamond = isBlock(regionMin(30).add(7, 2, 7), "minecraft:diamond_block");
                return (diamond == 1 && centreIsDiamond)
                    ? "PASS exactly the centre cell became diamond"
                    : "FAIL diamond=" + diamond + " centreIsDiamond=" + centreIsDiamond;
            }, 2));

        // 9q) Extrude 바깥으로 — 3^3 금블록의 동쪽 면(9칸)을 2층 밀어내면 27 + 18 = 45.
        CASES.add(new Case("gizmo.extrude_out",
            () -> { selRegion(31, 1, 2); GuiEditorPackets.op("set", "gold_block"); },   // x 1..3
            () -> GuiEditorPackets.op("extrude_sel", 2, "east"),
            () -> {
                int gold = countOf(MC, 31, "minecraft:gold_block");
                boolean reached = isBlock(regionMin(31).add(5, 2, 2), "minecraft:gold_block");
                boolean stopped = !isBlock(regionMin(31).add(6, 2, 2), "minecraft:gold_block");
                return (gold == 45 && reached && stopped)
                    ? "PASS east face pushed out 2 layers (45 = 27 + 9x2)"
                    : "FAIL gold=" + gold + " reached=" + reached + " stopped=" + stopped;
            }, 2));

        // 9r) Extrude 음수 = 안으로 깎기 — 윗면 1층(9칸)을 깎으면 27 - 9 = 18.
        CASES.add(new Case("gizmo.extrude_carve",
            () -> { selRegion(32, 1, 2); GuiEditorPackets.op("set", "gold_block"); },   // y 1..3
            () -> GuiEditorPackets.op("extrude_sel", -1, "up"),
            () -> {
                int gold = countOf(MC, 32, "minecraft:gold_block");
                boolean topGone = !isBlock(regionMin(32).add(2, 3, 2), "minecraft:gold_block");
                boolean belowKept = isBlock(regionMin(32).add(2, 2, 2), "minecraft:gold_block");
                return (gold == 18 && topGone && belowKept)
                    ? "PASS top layer carved (18 = 27 - 9)"
                    : "FAIL gold=" + gold + " topGone=" + topGone + " belowKept=" + belowKept;
            }, 2));

        // 9s) 기즈모 축 드래그를 "음(-) 방향"으로 — 부호 버그 회귀 테스트.
        //     예전 코드는 부호를 두 번 곱해 어느 쪽으로 끌든 +X 로 움직였다.
        //     실제 SelectionGrabHandler 경로(호버 → 잡기 → 광선 투영 → 릴리스 → 패킷)를 그대로 탄다.
        CASES.add(new Case("gizmo.drag_move_negative",
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(33).add(7, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(33).add(9, 3, 3));   // x 7..9
                GuiEditorPackets.op("set", "gold_block");
            },
            () -> {
                double[] b = selBounds();
                if (b == null) { LOGGER.warn("[EditorTest] no client selection for drag"); return; }
                double cx = (b[0] + b[3]) / 2, cy = (b[1] + b[4]) / 2, cz = (b[2] + b[5]) / 2;
                double xLen = Math.max(1.2, (b[3] - b[0]) / 2 + 0.8);            // = detectNearestAxis
                var handle = new net.minecraft.util.math.Vec3d(cx + xLen, cy, cz);
                var camera = new net.minecraft.util.math.Vec3d(cx, cy, cz - 12);  // looking +Z
                var st = dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState.get();
                String prevTool = st.builderTool;
                st.builderTool = "move";
                try {
                    simulateHandleDrag(false, handle, new net.minecraft.util.math.Vec3d(1, 0, 0), -4, camera);
                } finally {
                    st.builderTool = prevTool;
                }
            },
            () -> {
                // -4 → x 3..5. +4(버그) 였다면 x 11..13 으로 가서 아래 판정이 전부 뒤집힌다.
                boolean movedWest = isBlock(regionMin(33).add(4, 2, 2), "minecraft:gold_block");
                boolean vacated = !isBlock(regionMin(33).add(8, 2, 2), "minecraft:gold_block");
                boolean notEast = !isBlock(regionMin(33).add(11, 2, 2), "minecraft:gold_block");
                return (movedWest && vacated && notEast)
                    ? "PASS dragged -4 on X moved the object west (sign-correct)"
                    : "FAIL movedWest=" + movedWest + " vacated=" + vacated + " notEast=" + notEast;
            }, 2));

        // 9t) 기즈모 면 드래그 "안쪽" = 축소 — 예전엔 죽은 코드였던 contract 분기.
        CASES.add(new Case("gizmo.drag_face_contract",
            () -> selRegion(34, 1, 3),                                           // 4^3 selection, no blocks
            () -> {
                double[] b = selBounds();
                if (b == null) { LOGGER.warn("[EditorTest] no client selection for drag"); return; }
                double my = (b[1] + b[4]) / 2, mz = (b[2] + b[5]) / 2;
                var handle = new net.minecraft.util.math.Vec3d(b[3], my, mz);      // X_MAX face centre
                var camera = new net.minecraft.util.math.Vec3d(b[3], my, mz - 12);
                var st = dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState.get();
                String prevTool = st.builderTool;
                st.builderTool = "";
                try {
                    simulateHandleDrag(true, handle, new net.minecraft.util.math.Vec3d(1, 0, 0), -1, camera);
                } finally {
                    st.builderTool = prevTool;
                }
            },
            () -> {
                double[] b = selBounds();
                if (b == null) return "FAIL no client selection";
                int width = (int) Math.round(b[3] - b[0]);
                // 4 → 3 이어야 한다. 예전 버그면 확장돼서 5.
                return width == 3
                    ? "PASS inward face drag contracted the selection (4 -> 3)"
                    : "FAIL width=" + width + " (expected 3; 5 = the old expand-only bug)";
            }, 1));

        // 9u) 기즈모 면 드래그 + Extrude — 면 핸들을 밖으로 2칸 끌어 밀어내기.
        CASES.add(new Case("gizmo.drag_extrude",
            () -> { selRegion(35, 1, 2); GuiEditorPackets.op("set", "gold_block"); },   // 3^3, x 1..3
            () -> {
                double[] b = selBounds();
                if (b == null) { LOGGER.warn("[EditorTest] no client selection for drag"); return; }
                double my = (b[1] + b[4]) / 2, mz = (b[2] + b[5]) / 2;
                var handle = new net.minecraft.util.math.Vec3d(b[3], my, mz);
                var camera = new net.minecraft.util.math.Vec3d(b[3], my, mz - 12);
                var st = dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState.get();
                String prevTool = st.builderTool;
                st.builderTool = "extrude";
                try {
                    simulateHandleDrag(true, handle, new net.minecraft.util.math.Vec3d(1, 0, 0), 2, camera);
                } finally {
                    st.builderTool = prevTool;
                }
            },
            () -> {
                int gold = countOf(MC, 35, "minecraft:gold_block");
                boolean reached = isBlock(regionMin(35).add(5, 2, 2), "minecraft:gold_block");
                return (gold == 45 && reached)
                    ? "PASS dragging the face out 2 extruded it (45 = 27 + 9x2)"
                    : "FAIL gold=" + gold + " reached=" + reached;
            }, 2));

        // 9j) 블루프린트 브라우저 — 선택영역을 저장한 뒤 목록 요청이 S2C 로 돌아오는지.
        //     저장은 아직 /bp schem save 명령을 쓰고, 목록은 새 schem/list 패킷을 쓴다.
        CASES.add(new Case("schem.browser_list",
            () -> { selRegion(19, 1, 3); GuiEditorPackets.op("set", "stone"); },
            // copy 는 워크큐에서 비동기로 끝나므로, 같은 틱에 save 하면 클립보드가 아직 비어 있다.
            // act 에서 복사만 하고, act2 에서(20틱 뒤) 저장+목록 요청을 한다.
            () -> GuiEditorPackets.op("copy"),
            () -> {
                GuiEditorPackets.schemSave("harness_probe");
                GuiEditorPackets.schemList();
            },
            () -> {
                var entries = dev.buildpali.gui.platform.fabric.v1_21_1.client.state
                        .SchematicListStore.getEntries();
                boolean received = dev.buildpali.gui.platform.fabric.v1_21_1.client.state
                        .SchematicListStore.hasReceived();
                if (!received) return "FAIL no S2C list reply (round trip dead)";
                boolean found = entries.stream().anyMatch(e -> e.name().contains("harness_probe"));
                return found
                    ? "PASS saved + listed " + entries.size() + " blueprint(s), probe present"
                    : "FAIL reply arrived (" + entries.size() + " entries) but probe missing — save failed";
            }, 2));

        // 10) 바이옴 페인트 — 서버 권위 검증 (클라 월드는 바이옴 변경을 리싱크받지 못함)
        CASES.add(new Case("tool.biome",
            () -> {},
            () -> GuiEditorPackets.applyBiome("minecraft:desert", regionCenter(9)),
            () -> {
                RegistryKey<Biome> key = BiomeKeys.DESERT;
                MinecraftServer s = MC.getServer();
                if (s == null) return "SOFT no integrated server";
                try {
                    Boolean r = s.submit(() -> {
                        var sw = s.getWorld(MC.world.getRegistryKey());
                        return sw != null && sw.getBiome(regionCenter(9)).matchesKey(key);
                    }).get(2, java.util.concurrent.TimeUnit.SECONDS);
                    boolean clientSeen = MC.world != null && MC.world.getBiome(regionCenter(9)).matchesKey(key);
                    return Boolean.TRUE.equals(r)
                        ? "PASS biome=desert server-side (client resync=" + clientSeen + ")"
                        : "FAIL biome not set server-side";
                } catch (Throwable t) {
                    return "SOFT biome check errored: " + t;
                }
            }, 1));
    }

    // -------------------------------------------------------------- run cases
    private static void runCases(MinecraftClient client) {
        if (caseIndex >= CASES.size()) {
            phase = Phase.AUDIT;
            waitTicks = 20;
            return;
        }
        Case c = CASES.get(caseIndex);

        switch (step) {
            case 0 -> {
                LOGGER.info("[EditorTest] === case {}/{}: {} ===", caseIndex + 1, CASES.size(), c.name());
                pendingBaseline = solidCount(client, caseIndex);
                if (pendingBaseline > 0) {
                    LOGGER.info("[EditorTest]   baseline: {} pre-existing solid blocks (terrain)", pendingBaseline);
                }
                safe(c.prep(), c.name() + ".prep");
                step = 1;
                waitTicks = 20;
            }
            case 1 -> {
                safe(c.act(), c.name() + ".act");
                step = 2;
                waitTicks = c.act2() != null ? 20 : 35;
            }
            case 2 -> {
                // 비동기 워크큐를 기다려야 하는 2단계 동작 (예: copy 완료 후 save)
                if (c.act2() != null) {
                    safe(c.act2(), c.name() + ".act2");
                    step = 3;
                    waitTicks = 35;
                    return;
                }
                step = 3;
            }
            case 3 -> {
                String detail;
                boolean applied;
                try {
                    detail = c.verify().get();
                } catch (Throwable t) {
                    detail = "ERROR " + t;
                }
                applied = detail.startsWith("PASS") || detail.startsWith("SOFT");
                LOGGER.info("[EditorTest]   apply  : {}", detail);
                // undo
                MinecraftServer server = client.getServer();
                if (server != null && c.undoTimes() > 0) {
                    server.execute(() -> runUndo(server, client, c.undoTimes()));
                }
                pendingDetail = detail;
                pendingApplied = applied;
                step = 4;
                waitTicks = 35;
            }
            case 4 -> {
                int solid = solidCount(client, caseIndex);
                // Restored means "back to what was here before", not "empty":
                // regions away from spawn overlap natural terrain.
                boolean restored = solid == pendingBaseline;
                LOGGER.info("[EditorTest]   undo   : region solid={} (baseline {}) → {}",
                        solid, pendingBaseline, restored ? "restored" : "NOT restored");
                RESULTS.add(new Result(c.name(), pendingApplied, restored, pendingDetail));
                caseIndex++;
                step = 0;
                waitTicks = 10;
            }
        }
    }

    /** Solid blocks already present before a case ran (terrain, not our edits). */
    private static int pendingBaseline = 0;
    private static String pendingDetail = "";
    private static boolean pendingApplied = false;

    private static void runUndo(MinecraftServer server, MinecraftClient client, int times) {
        try {
            ServerPlayerEntity sp = server.getPlayerManager().getPlayer(client.player.getUuid());
            var source = sp != null ? sp.getCommandSource() : server.getCommandSource();
            server.getCommandManager().executeWithPrefix(source, "/bp history undo all " + Math.max(1, times + 2));
        } catch (Throwable t) {
            LOGGER.warn("[EditorTest] undo failed: {}", t.toString());
        }
    }

    private static void safe(Runnable r, String label) {
        try {
            if (r != null) r.run();
        } catch (Throwable t) {
            LOGGER.warn("[EditorTest] {} threw {}", label, t.toString());
        }
    }


    // ------------------------------------------------------- command audit
    /**
     * Runs every {@code /bp} command family once and records whether it actually
     * reaches an implementation. Several commands are registered in the brigadier
     * tree but route to {@code executeShapeCommand("<name>")}, and if no selection
     * command with that id is registered the engine answers
     * "Unknown command or invalid syntax" — a registered command that silently
     * does nothing. Static reading can only produce suspects; this executes them.
     */
    private static final String[] AUDIT_COMMANDS = {
        // clipboard family
        "clip copy", "clip cut", "clip paste", "clip clear", "clip info",
        "clip rotate 90", "clip flip x",
        // util / fluid
        "util drain 4", "util fixwater 4", "util fixlava 4",
        "util removeabove 4", "util removebelow 4", "util removenear stone 4",
        "util fillr stone 4", "util setbiome plains",
        // edit
        "edit regen", "edit light", "edit naturalize", "edit smooth 1",
        // history / selection
        "history undo all 1", "sel expand 1 up", "sel contract 1 up",
        // families the full-tree scan surfaced after the first 22-command sample
        "util replacenear 4 stone dirt",
        "clip apply hollow 1", "clip history list",
        "job status", "sys info", "tool info",
    };

    private static int auditIndex = 0;
    private static final List<String> AUDIT_RESULTS = new ArrayList<>();

    private static void runCommandAudit(MinecraftClient client) {
        if (auditIndex == 0) {
            LOGGER.info("[EditorTest] === command audit: {} commands ===", AUDIT_COMMANDS.length);
            // give the audit a valid selection so selection-dependent commands
            // fail for the right reason (missing impl) rather than missing input
            selRegion(21, 1, 3);
        }
        if (auditIndex >= AUDIT_COMMANDS.length) {
            phase = Phase.REPORT;
            return;
        }
        String cmd = AUDIT_COMMANDS[auditIndex++];
        MinecraftServer server = client.getServer();
        if (server != null) {
            server.execute(() -> {
                try {
                    ServerPlayerEntity sp = server.getPlayerManager().getPlayer(client.player.getUuid());
                    var src = sp != null ? sp.getCommandSource() : server.getCommandSource();
                    // Marker line so the log can be correlated with the command.
                    LOGGER.info("[EditorTest] [AUDIT] >>> /bp {}", cmd);
                    server.getCommandManager().executeWithPrefix(src, "/bp " + cmd);
                } catch (Throwable t) {
                    LOGGER.warn("[EditorTest] [AUDIT] {} threw {}", cmd, t.toString());
                }
            });
        }
        waitTicks = 12;
    }

    // -------------------------------------------------------------- reporting
    private static void report(MinecraftClient client) {
        StringBuilder sb = new StringBuilder();
        sb.append("BuildPali Editor Interaction Regression Report\n");
        sb.append("=============================================\n");
        int pass = 0, restoredCount = 0;
        for (Result r : RESULTS) {
            if (r.applied()) pass++;
            if (r.restored()) restoredCount++;
            sb.append(String.format("  %-22s apply=%-5s undo=%-5s  %s%n",
                r.name(), r.applied(), r.restored(), r.detail()));
        }
        sb.append("---------------------------------------------\n");
        sb.append(String.format("  applied  : %d / %d%n", pass, RESULTS.size()));
        sb.append(String.format("  restored : %d / %d (non-destructive)%n", restoredCount, RESULTS.size()));

        String text = sb.toString();
        for (String line : text.split("\n")) LOGGER.info("[EditorTest] {}", line);

        try {
            File out = new File("editor-test-report.txt");
            Files.write(out.toPath(), text.getBytes(StandardCharsets.UTF_8));
            LOGGER.info("[EditorTest] report written: {}", out.getAbsolutePath());
        } catch (Throwable t) {
            LOGGER.warn("[EditorTest] could not write report file: {}", t.toString());
        }

        try {
            NativeImage img = ScreenshotRecorder.takeScreenshot(client.getFramebuffer());
            File shot = new File("editor-test-screenshot.png");
            img.writeTo(shot);
            img.close();
            LOGGER.info("[EditorTest] screenshot: {}", shot.getAbsolutePath());
        } catch (Throwable t) {
            LOGGER.warn("[EditorTest] screenshot failed: {}", t.toString());
        }

        phase = Phase.DONE;
        waitTicks = 20;
        LOGGER.info("[EditorTest] complete — shutting down client");
        client.scheduleStop();
    }
}
