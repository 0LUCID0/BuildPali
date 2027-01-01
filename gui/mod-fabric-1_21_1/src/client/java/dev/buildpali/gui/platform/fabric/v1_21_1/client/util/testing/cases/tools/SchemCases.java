package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.tools;

import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness;

import java.util.ArrayList;
import net.minecraft.inventory.Inventory;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtSizeTracker;

import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorScreenId;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorUiSurface;
import net.minecraft.util.math.BlockPos;
import java.io.File;
import java.nio.file.Files;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlueprintThumbnailTexture;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ClipboardGhostStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.NbtViewStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.SchematicListStore;
import net.minecraft.block.Blocks;
import net.minecraft.block.MapColor;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.Registries;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import java.util.List;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessFiles.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessLight.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessUi.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld.*;
import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.player.PlayerEntity;

/**
 * Editor harness cases: schematics and their browser, WorldEdit interop, block entities, NBT, objects and display
 * entities.
 * <p>Cases are defined here and run in {@link EditorInteractionTestHarness#RUN_ORDER}; order matters (an
 * undo reaches two steps past its own edits, and some cases consume what the one before left).</p>
 * <p>Parts: WorldEdit schematic interop · block entities kept through undo, copy, rotate, NBT and schematics ·
 * objects and display entities · schematic browser (thumbnails, folders, search, delete) and CLI round trip ·
 * entities panel and NBT editor
 */
public final class SchemCases {

    private SchemCases() {}

    public static long nbtVersionAtAsk = 0;
    public static String nbtStandId = "";
    public static boolean nbtSawDiamonds = false;

    /** BuildPali's blueprint library in the run's config folder. */
    public static Path schemDir() {
        return net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("buildpali").resolve("schematics");
    }

    /** schem.code_install: the stepper, and whether the code went out. */
    public static int installStep = 0;
    public static boolean installSent = false;

    /** schem.loadall_random_paste: the stepper's tick. */
    public static int poolStep = 0;

    /** The non-player entities in and around region {@code idx}, read on the server. */
    public static List<Entity> regionEntities(int idx) {
        return onServer(sv -> new ArrayList<>(sv.getOverworld().getOtherEntities(null,
            new Box(regionMin(idx)).expand(14), e -> !(e instanceof PlayerEntity))),
            List.<Entity>of());
    }

    /**
     * Slot 0 of the container at {@code pos} on the integrated server: "minecraft:diamond x5",
     * "empty", ... Runs on the server thread: World.getBlockEntity returns null off-thread.
     */
    public static String serverSlot0(BlockPos pos) {
        return onServer(server -> {
            var be = server.getOverworld().getBlockEntity(pos);
            if (!(be instanceof Inventory inv)) return "no container (" + be + ")";
            var stack = inv.getStack(0);
            return stack.isEmpty() ? "empty"
                    : Registries.ITEM.getId(stack.getItem()) + " x" + stack.getCount();
        }, "no server");
    }

    /** Puts 5 diamonds in slot 0 of the container at {@code pos} (vanilla /item, FIFO like runCommand). */
    public static void fillChest(BlockPos pos) {
        runRaw("item replace block " + xyz(pos).replace(',', ' ') + " container.0 with minecraft:diamond 5");
    }

    public static boolean folderSidebarOpened = false;

    /** display.place_remove_undo: its step and the display's id. */
    public static int dispPhase = 0;
    public static UUID dispId = null;

    /** Polls of {@code object.shape_keeps_field} before its check gives up waiting for the tilted cylinder. */
    public static int shapeObjectPolls = 0;
    /** The kept cylinder's centre block (its pivot: radius 4 has an odd width) from the region's corner. */
    private static final int[] SHAPE_PIVOT = {6, 6, 5};

    /** Every gold block in region {@code idx}, read on the server. */
    private static Set<BlockPos> regionGold(int idx) {
        BlockPos min = regionMin(idx);
        return onServer(sv -> {
            Set<BlockPos> out = new HashSet<>();
            for (int x = 0; x < REGION; x++) for (int y = 0; y < REGION; y++) for (int z = 0; z < REGION; z++) {
                BlockPos p = min.add(x, y, z);
                if (sv.getOverworld().getBlockState(p).isOf(Blocks.GOLD_BLOCK)) out.add(p);
            }
            return out;
        }, new HashSet<>());
    }

    /**
     * The oracle for {@code object.shape_keeps_field}, written from the geometry alone: a cylinder of radius 4 (block
     * centres within 4.5 of its axis) and 3 layers (-0.5..2.5 along the axis) from the pivot, its axis +Y turned 90
     * degrees about X (to +Z) and then 37 about Y, so it runs along (-sin 37, 0, cos 37).
     */
    private static Set<BlockPos> tiltedCylinder(int idx) {
        BlockPos c = regionMin(idx).add(SHAPE_PIVOT[0], SHAPE_PIVOT[1], SHAPE_PIVOT[2]);
        double r = Math.toRadians(37), ux = -Math.sin(r), uz = Math.cos(r);
        Set<BlockPos> out = new HashSet<>();
        for (int x = -8; x <= 8; x++) for (int y = -8; y <= 8; y++) for (int z = -8; z <= 8; z++) {
            double t = x * ux + z * uz;
            if (t < -0.5 || t > 2.5) continue;
            double rx = x - t * ux, rz = z - t * uz;
            if (rx * rx + y * y + rz * rz <= 4.5 * 4.5) out.add(c.add(x, y, z));
        }
        return out;
    }

    /** Whether schem.browser_thumbnail expanded the right sidebar (and must collapse it again). */
    public static boolean thumbSidebarOpened = false;

    /** Block count of the player's server-side clipboard (integrated server: same JVM). */
    public static int serverClipboardCount() {
        var cb = BuildPaliCoreFabricMod.getPlayerClipboard(MC.player.getUuidAsString());
        return cb == null ? 0 : cb.getBlockCount();
    }

    /**
     * True once {@code file} parses as complete gzip NBT. WorldEdit writes schematics on
     * its own task thread straight into the target file, so "exists" is not "written".
     */
    public static boolean nbtFileComplete(Path file) {
        if (!Files.isRegularFile(file)) return false;
        try {
            NbtIo.readCompressed(file, NbtSizeTracker.ofUnlimitedBytes());
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /** WorldEdit is a local jar in mc-run extras, not a dependency: a run without it (CI) cannot check interop. */
    static boolean worldEditInstalled() {
        return net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("worldedit");
    }

    /** Types a WorldEdit command; nothing without WorldEdit, where the we_compat pack would answer it with BuildPali's own. */
    static void worldEdit(String command) {
        if (worldEditInstalled()) runRaw(command);
    }

    public static Path worldEditSchematic(String name) {
        return net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir()
                .resolve("worldedit").resolve("schematics").resolve(name + ".schem");
    }

    public static void add(List<Case> CASES) {
        // 9v) WorldEdit 상호운용 — 진짜 WorldEdit 가 쓴 .schem(Sponge v3)을 BuildPali 가 읽는다.
        //     WE 로 금블록 3^3 + 모서리에 동쪽 계단을 만들고 //copy, //schem save.
        //     BuildPali 브라우저 목록에 떠야 하고, 불러와 붙여넣은 사본의 계단이 여전히 동쪽을 봐야 한다
        //     (블록 속성까지 보존되는지). WE 편집은 WE 의 //undo 로 되돌린다.
        //     WE 는 저장을 자기 작업 스레드에서 하므로, act2 는 파일이 끝까지 읽힐 때까지 기다린다.
        //     지난 실행의 파일이 게이트를 통과시키지 않도록 prep 에서 지우고, 클립보드도 비워
        //     불러오기가 실패하면 엉뚱한 옛 클립보드 대신 "아무것도 안 붙음"으로 드러나게 한다.
        CASES.add(new Case("schem.worldedit_interop", 36,
            () -> {
                try {
                    Files.deleteIfExists(worldEditSchematic("bp_we_probe"));
                } catch (Exception e) {
                    LOGGER.warn("[EditorTest] could not delete old probe schematic: {}", e.toString());
                }
                runCommand("clipboard clear");
            },
            () -> {
                BlockPos a = regionMin(36).add(1, 1, 1), b = regionMin(36).add(3, 3, 3);
                worldEdit("//pos1 " + xyz(a));
                worldEdit("//pos2 " + xyz(b));
                worldEdit("//set gold_block");
                worldEdit("//pos1 " + xyz(a));
                worldEdit("//pos2 " + xyz(a));
                worldEdit("//set oak_stairs[facing=east,half=bottom]");
                worldEdit("//pos1 " + xyz(a));
                worldEdit("//pos2 " + xyz(b));
                teleportLooking(regionMin(36).add(1, 1, 5), 0f, 0f);
                worldEdit("//copy");
                worldEdit("//schem save bp_we_probe -f");
            },
            () -> {
                GuiEditorPackets.schemList();
                GuiEditorPackets.schemLoad("bp_we_probe");
                GuiEditorPackets.pasteAt(regionMin(36).add(6, 1, 6));
                // where WorldEdit's own //paste would put it: as it lay from the player at //copy
                teleportLooking(regionMin(36).add(10, 1, 5), 0f, 0f);
                if (worldEditInstalled()) runCommand("schematic paste bp_we_probe");
                worldEdit("//undo 2");   // WE 쪽 원본 편집 정리 (붙여넣은 사본과 영역이 겹치지 않음)
            },
            () -> !worldEditInstalled() || nbtFileComplete(worldEditSchematic("bp_we_probe")),
            () -> {
                if (!worldEditInstalled()) return "SOFT WorldEdit is not installed in this run (it is a local jar; CI has none)";
                boolean listed = SchematicListStore
                        .getEntries().stream().anyMatch(e -> e.name().startsWith("bp_we_probe"));
                BlockPos stairPos = regionMin(36).add(6, 1, 6);
                var st = MC.world.getBlockState(stairPos);
                boolean isStair = Registries.BLOCK.getId(st.getBlock())
                        .toString().equals("minecraft:oak_stairs");
                boolean facesEast = isStair
                        && st.contains(Properties.HORIZONTAL_FACING)
                        && st.get(Properties.HORIZONTAL_FACING)
                              == Direction.EAST;
                int gold = 0;
                for (int dx = 0; dx < 3; dx++) for (int dy = 0; dy < 3; dy++) for (int dz = 0; dz < 3; dz++)
                    if (isBlock(regionMin(36).add(6 + dx, 1 + dy, 6 + dz), "minecraft:gold_block")) gold++;
                if (!listed) return "FAIL WorldEdit schematic not in the browser list (WE save failed, or folder not scanned)";
                boolean relative = "east/bottom".equals(stairState(regionMin(36).add(10, 1, 1)))
                        && isBlock(regionMin(36).add(12, 3, 3), "minecraft:gold_block");
                return (gold == 26 && isStair && facesEast && relative)
                    ? "PASS read a WorldEdit .schem: 26 gold + corner stair still facing east; schematic paste put it"
                        + " as far from the player as it lay from them at //copy"
                    : "FAIL relative=" + relative + " gold=" + gold + " isStair=" + isStair + " facesEast=" + facesEast;
            }, 2));

        // 9w') 반대 방향 상호운용 — BuildPali 가 내보낸 .schem 을 "진짜" WorldEdit 가 읽어 붙인다.
        //      /bp clipboard copy → /bp schematic export → //schem load → //paste: 복사할 때 선 자리 기준이
        //      .schem 의 Offset 으로 건너가, 빌드의 남쪽 두 칸에 서서 복사하고 다시 남쪽 두 칸에서 붙인다.
        //      계단 방향까지 WorldEdit 쪽에서 살아 있어야 한다. WorldEdit 의 붙여넣기는 BuildPali
        //      히스토리 밖이라, 확인 뒤 //undo 로 직접 걷어낸다(복원 검사가 그 뒤에 돈다).
        CASES.add(new Case("schem.export_to_worldedit", 47,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(47).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(47).add(2, 1, 1));
                GuiEditorPackets.op("set", "oak_stairs[facing=east,half=top]");
            },
            () -> {
                teleportLooking(regionMin(47).add(1, 1, 3), 0f, 0f);
                runCommand("clipboard copy");
                runCommand("schematic export bp_export_probe overwrite=true");
                worldEdit("//schem load bp_export_probe");
                teleportLooking(regionMin(47).add(6, 1, 8), 0f, 0f);
            },
            () -> worldEdit("//paste"),
            () -> {
                if (!worldEditInstalled()) return "SOFT WorldEdit is not installed in this run (it is a local jar; CI has none)";
                String a = stairState(regionMin(47).add(6, 1, 6));
                String b = stairState(regionMin(47).add(7, 1, 6));
                worldEdit("//undo");                    // WorldEdit's paste is not in BuildPali history
                return ("east/top".equals(a) && "east/top".equals(b))
                    ? "PASS WorldEdit loaded BuildPali's export and pasted both stairs east/top"
                    : "FAIL after //paste: " + a + ", " + b + " (expected east/top twice)";
            }, 1));

        // 9b) 블록 엔티티 — 상자 내용물이 되돌리기에서 살아나고, 지울 때 바닥에 쏟아지지 않는지.
        //     예전엔 블록 엔티티를 읽는 반사 호출이 1.21 시그니처와 안 맞아 늘 비어 있었고(되돌리면
        //     빈 상자), 지우면 바닐라가 내용물을 바닥에 뿌렸다. 내용을 되살리게 된 지금 뿌리면 복제다.
        //     상자 내용은 열기 전엔 클라에 동기화되지 않으니 통합 서버 쪽 블록 엔티티로 확인한다.
        CASES.add(new Case("blockentity.undo_keeps_chest", 48,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(48).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(48).add(1, 1, 1));
                GuiEditorPackets.op("set", "chest[facing=north]");
            },
            () -> {
                runRaw("item replace block " + xyz(regionMin(48).add(1, 1, 1)).replace(',', ' ')
                        + " container.0 with minecraft:diamond 5");
                GuiEditorPackets.op("set", "air");
            },
            () -> runCommand("history undo"),
            () -> {
                String slot = serverSlot0(regionMin(48).add(1, 1, 1));
                int drops = droppedItems(regionMin(48).add(1, 1, 1));
                return ("minecraft:diamond x5".equals(slot) && drops == 0)
                    ? "PASS undo restored the chest with its 5 diamonds; nothing spilled when it was cleared"
                    : "FAIL slot0=" + slot + " droppedItemEntities=" + drops + " (expected diamond x5, 0)";
            }, 1));

        CASES.add(new Case("blockentity.copy_paste_chest", 49,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(49).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(49).add(1, 1, 1));
                GuiEditorPackets.op("set", "chest[facing=north]");
            },
            () -> {
                runRaw("item replace block " + xyz(regionMin(49).add(1, 1, 1)).replace(',', ' ')
                        + " container.0 with minecraft:diamond 5");
                runCommand("clipboard copy");
            },
            () -> GuiEditorPackets.pasteAt(regionMin(49).add(4, 1, 1)),
            () -> {
                String src = serverSlot0(regionMin(49).add(1, 1, 1));
                String dst = serverSlot0(regionMin(49).add(4, 1, 1));
                return ("minecraft:diamond x5".equals(src) && "minecraft:diamond x5".equals(dst))
                    ? "PASS the pasted chest holds the copied 5 diamonds (source kept its own)"
                    : "FAIL source=" + src + " pasted=" + dst + " (expected diamond x5 both)";
            }, 2));

        // 9b') 상자 내용물이 다른 경로에서도 살아남는지 — 회전, .nbt, .schem, 진짜 WorldEdit.
        //      선택 변경은 /bp selection 명령으로(FIFO) — selectPos 패킷은 같은 틱의 명령보다 늦게 도착할 수 있다.
        //      상자 배치(작업 큐, 비동기)가 서버에 반영될 때까지 act2 를 게이트로 기다린다.
        CASES.add(new Case("blockentity.rotate_keeps_chest", 50,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(50).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(50).add(2, 1, 1));
                GuiEditorPackets.op("set", "gold_block");
            },
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(50).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(50).add(1, 1, 1));
                GuiEditorPackets.op("set", "chest[facing=north]");
            },
            () -> {
                fillChest(regionMin(50).add(1, 1, 1));
                runCommand("selection pos1 " + xyz(regionMin(50).add(1, 1, 1)).replace(',', ' '));
                runCommand("selection pos2 " + xyz(regionMin(50).add(2, 1, 1)).replace(',', ' '));
                runCommand("clipboard copy");
                runCommand("clipboard rotate 180");                        // chest cell 0 -> cell 1
                GuiEditorPackets.pasteAt(regionMin(50).add(5, 1, 1)); // packet: after the queued commands
            },
            () -> serverHas(regionMin(50).add(1, 1, 1), "minecraft:chest"),
            () -> {
                String moved = serverSlot0(regionMin(50).add(6, 1, 1));
                boolean goldSwapped = isBlock(regionMin(50).add(5, 1, 1), "minecraft:gold_block");
                return ("minecraft:diamond x5".equals(moved) && goldSwapped)
                    ? "PASS rotated 180: the chest moved a cell and took its 5 diamonds with it"
                    : "FAIL chest at +6: " + moved + ", gold at +5: " + goldSwapped + " (expected diamond x5, true)";
            }, 3));

        CASES.add(new Case("blockentity.nbt_keeps_chest", 51,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(51).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(51).add(1, 1, 1));
                GuiEditorPackets.op("set", "chest[facing=north]");
            },
            () -> {
                fillChest(regionMin(51).add(1, 1, 1));
                GuiEditorPackets.schemSaveSelection("harness_chest");  // browser save (packet, after the fill)
            },
            () -> {
                GuiEditorPackets.schemLoad("harness_chest.nbt");
                GuiEditorPackets.pasteAt(regionMin(51).add(4, 1, 1));
            },
            () -> {
                String pasted = serverSlot0(regionMin(51).add(4, 1, 1));
                return "minecraft:diamond x5".equals(pasted)
                    ? "PASS a chest saved to .nbt and loaded back still holds its 5 diamonds"
                    : "FAIL pasted chest: " + pasted + " (expected diamond x5)";
            }, 2));

        CASES.add(new Case("blockentity.schem_roundtrip_chest", 52,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(52).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(52).add(1, 1, 1));
                GuiEditorPackets.op("set", "chest[facing=north]");
            },
            () -> {
                fillChest(regionMin(52).add(1, 1, 1));
                runCommand("clipboard copy");
                runCommand("schematic export bp_chest_probe overwrite=true");
            },
            () -> {
                GuiEditorPackets.schemLoad("bp_chest_probe.schem");   // our reader, from WorldEdit's folder
                GuiEditorPackets.pasteAt(regionMin(52).add(4, 1, 1));
            },
            () -> {
                String pasted = serverSlot0(regionMin(52).add(4, 1, 1));
                return "minecraft:diamond x5".equals(pasted)
                    ? "PASS .schem export + import kept the chest's 5 diamonds (BlockEntities)"
                    : "FAIL pasted chest: " + pasted + " (expected diamond x5)";
            }, 2));

        CASES.add(new Case("blockentity.worldedit_reads_chest", 53,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(53).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(53).add(1, 1, 1));
                GuiEditorPackets.op("set", "chest[facing=north]");
            },
            () -> {
                fillChest(regionMin(53).add(1, 1, 1));
                runCommand("clipboard copy");
                runCommand("schematic export bp_chest_we overwrite=true");
                worldEdit("//schem load bp_chest_we");
                teleportLooking(regionMin(53).add(4, 1, 1), 0f, 0f);
            },
            () -> worldEdit("//paste"),
            () -> {
                if (!worldEditInstalled()) return "SOFT WorldEdit is not installed in this run (it is a local jar; CI has none)";
                String pasted = serverSlot0(regionMin(53).add(4, 1, 1));
                worldEdit("//undo");                     // WorldEdit's paste is not in BuildPali history
                return "minecraft:diamond x5".equals(pasted)
                    ? "PASS WorldEdit pasted BuildPali's exported chest with its 5 diamonds"
                    : "FAIL WorldEdit-pasted chest: " + pasted + " (expected diamond x5)";
            }, 1));

        // 객체 옮기기 — /bp object move 가 월드에 바로 쓰고(되돌리기 불가, 물리 켜짐) 블록 상태도 잃었다
        //     (스캔이 id 만 저장). 동쪽 계단 셋을 스캔해 +3 옮기면: 새 자리에 동쪽 계단, 옛 자리는 비고,
        //     되돌리기로 원래대로.
        CASES.add(new Case("object.move_keeps_state_and_undoes", 107,
            () -> {
                BlockPos r = regionMin(107);
                GuiEditorPackets.selectPos(1, r.add(4, 5, 5));   // 3x3: the segmenter skips objects under 8
                GuiEditorPackets.selectPos(2, r.add(6, 5, 7));
                GuiEditorPackets.op("set", "oak_stairs[facing=east]");
            },
            () -> teleportLooking(regionMin(107).add(5, 5, 6), 0f, 0f),
            () -> {
                // Scan radius 5 (minimum allowed) from (5,5,6) stays strictly inside region 107 (0..10, 0..10, 1..11).
                runCommand("object scan 5");
                runCommand("object move 0 0 3");
            },
            () -> {   // scan only once the stairs are there and the player stands by them
                BlockPos r = regionMin(107);
                for (int x = 4; x <= 6; x++) for (int z = 5; z <= 7; z++) if (!serverHas(r.add(x, 5, z), "minecraft:oak_stairs")) return false;
                return MC.player.getBlockPos().isWithinDistance(r.add(5, 5, 6), 1.5);
            },
            () -> {
                BlockPos r = regionMin(107);
                int movedEast = 0, oldLeft = 0;
                for (int x = 4; x <= 6; x++) for (int z = 5; z <= 10; z++) {
                    BlockPos q = r.add(x, 5, z);
                    boolean stairs = serverHas(q, "minecraft:oak_stairs");
                    if (z >= 8 && stairs && "east".equals(onServer(sv -> sv.getOverworld().getBlockState(q)
                            .get(Properties.HORIZONTAL_FACING).asString(), "?"))) movedEast++;
                    if (z <= 7 && stairs) oldLeft++;
                }
                boolean oldCleared = oldLeft == 0;
                return (movedEast == 9 && oldCleared)
                    ? "PASS the object moved +3 with its stairs still facing east; the old place is clear (undo checked next)"
                    : "FAIL eastStairsAtNewPlace=" + movedEast + " (want 9) stairsLeftBehind=" + oldLeft;
            }, 2));

        // 나무 나누기(CMD-OBJECT-01, 22, 23) — 잔디 위에 잎이 맞닿은 참나무 두 그루를 게임이 키우게 하고 선택을 스캔하면
        //     두 그루로 나뉘고 땅은 빠진다. 가까운 나무를 지우면 다른 나무와 땅은 그대로이고, 줄기 밑 흙은 잔디가 되며,
        //     되돌리기 한 번이면 처음과 같다. (시험 바닥은 공중에 떠 있어 지형 오브젝트가 된다.)
        CASES.add(new Case("object.scan_splits_a_wood", 420,
            () -> {
                woodPhase = 0;
                woodResult = "nothing happened";
                BlockPos r = regionMin(420);
                onServer(sv -> {
                    var w = sv.getOverworld();
                    for (BlockPos p : BlockPos.iterate(r, r.add(11, 1, 11))) {
                        w.setBlockState(p, (p.getY() == r.getY() ? Blocks.DIRT : Blocks.GRASS_BLOCK).getDefaultState());
                    }
                    for (int x : new int[] {3, 7}) {
                        sv.getCommandManager().executeWithPrefix(sv.getCommandSource(), "place feature minecraft:oak " + xyz(r.add(x, 2, 5)).replace(',', ' '));
                    }
                    return true;
                }, false);
                teleportLooking(r.add(0, 2, 5), 0f, 0f);
                GuiEditorPackets.selectPos(1, r);
                GuiEditorPackets.selectPos(2, r.add(11, 11, 11));
            },
            () -> { },
            () -> { },
            () -> {
                if (woodPhase == 0) {
                    woodBefore = woodStates();
                    runCommand("object scan");
                    runCommand("object use obj-2");   // sent before the scan is done: waits for it
                    woodPhase = 1;
                    woodWait = 20;
                    return false;
                }
                if (bpJobs() != 0 || --woodWait > 0) return false;
                if (woodPhase == 1) {   // nearest first, so the first tree is the one at x=3
                    woodUsed = onServer(sv -> dev.buildpali.core.platform.fabric.v1_21_1.object.VoxelObjectSessionManager.getInstance()
                        .getSelectedObjectId(MC.player.getUuidAsString()), "none");
                    String id = onServer(sv -> dev.buildpali.core.platform.fabric.v1_21_1.object.VoxelObjectSessionManager.getInstance()
                        .getObjects(MC.player.getUuidAsString()).entrySet().stream()
                        .filter(e -> e.getValue().objectType() == dev.buildpali.api.object.VoxelObjectType.TREE)
                        .map(java.util.Map.Entry::getKey).findFirst().orElse("none"), "none");
                    runCommand("object use " + id);
                    runCommand("object delete");
                    woodPhase = 2;
                    woodWait = 20;
                    return false;
                }
                if (woodPhase == 2) {
                    woodResult = woodAfterDelete();
                    GuiEditorPackets.op("undo");
                    woodPhase = 3;
                    woodWait = 20;
                    return false;
                }
                return true;
            },
            () -> {
                boolean back = woodStates().equals(woodBefore);
                int trees = onServer(sv -> woodTrees().size(), -1);
                BlockPos r = regionMin(420);
                onServer(sv -> {
                    for (BlockPos p : BlockPos.iterate(r, r.add(11, 11, 11))) sv.getOverworld().setBlockState(p, Blocks.AIR.getDefaultState());
                    return true;
                }, false);
                return woodResult == null && back && trees == 2 && "obj-2".equals(woodUsed)
                    ? "PASS two touching oaks were two objects; one was deleted alone, its dirt became grass, undo brought all back"
                    : "FAIL " + woodResult + "; object use sent with the scan chose " + woodUsed + " (want obj-2); undo restored the blocks=" + back + ", trees after undo=" + trees + " (want 2)";
            }, 0));

        // 종류로 고르고 지우기(CMD-OBJECT-26, 27, 28) — 자란 참나무 하나, 놓은 잎으로 만든 참나무 하나, 판자 집 한 채.
        //     나무를 고르면 자란 것만 골라지고 수종을 바꾸면 그 나무만 가문비가 된다. 나무를 지우면 만든 나무와 집은 남고,
        //     나무만 남기면 집만 없어진다. 명령마다 되돌리기 한 번이면 그 앞과 같다.
        CASES.add(new Case("object.acts_on_all_trees", 420,
            () -> {
                groupStep = 0;
                groupWait = 0;
                groupSeen.clear();
                BlockPos r = regionMin(420);
                onServer(sv -> {
                    var w = sv.getOverworld();
                    for (BlockPos p : BlockPos.iterate(r, r.add(11, 1, 11))) {
                        w.setBlockState(p, (p.getY() == r.getY() ? Blocks.DIRT : Blocks.GRASS_BLOCK).getDefaultState());
                    }
                    sv.getCommandManager().executeWithPrefix(sv.getCommandSource(), "place feature minecraft:oak " + xyz(r.add(2, 2, 2)).replace(',', ' '));
                    var leaves = Blocks.OAK_LEAVES.getDefaultState().with(net.minecraft.block.LeavesBlock.PERSISTENT, true)
                        .with(net.minecraft.block.LeavesBlock.DISTANCE, 1);
                    for (BlockPos p : BlockPos.iterate(r.add(1, 5, 7), r.add(3, 7, 9))) w.setBlockState(p, leaves);
                    for (int y = 2; y < 7; y++) w.setBlockState(r.add(2, y, 8), Blocks.OAK_LOG.getDefaultState());
                    for (BlockPos p : BlockPos.iterate(r.add(7, 2, 5), r.add(11, 5, 10))) {
                        boolean inside = p.getX() > r.getX() + 7 && p.getX() < r.getX() + 11 && p.getZ() > r.getZ() + 5 && p.getZ() < r.getZ() + 10
                            && p.getY() < r.getY() + 5;
                        if (!inside) w.setBlockState(p, Blocks.BRICKS.getDefaultState());
                    }
                    w.setBlockState(r.add(9, 3, 5), Blocks.GLASS.getDefaultState());
                    return true;
                }, false);
                teleportLooking(r.add(0, 2, 5), 0f, 0f);
                GuiEditorPackets.selectPos(1, r);
                GuiEditorPackets.selectPos(2, r.add(11, 11, 11));
            },
            () -> { },
            () -> { },
            () -> {
                if (bpJobs() != 0 || --groupWait > 0) return false;
                groupSeen.add(groupCounts());
                String[][] steps = {{"object scan", "object use tree", "object species spruce"}, {"UNDO"}, {"object delete tree"}, {"UNDO"},
                    {"object keep tree"}, {"UNDO"}, {"object delete tree made=all"}, {"UNDO"}};
                if (groupStep == steps.length) return true;
                for (String c : steps[groupStep]) {
                    if (c.equals("UNDO")) GuiEditorPackets.op("undo");
                    else runCommand(c);
                }
                groupStep++;
                groupWait = 20;
                return false;
            },
            () -> {
                BlockPos r = regionMin(420);
                onServer(sv -> {
                    for (BlockPos p : BlockPos.iterate(r, r.add(11, 11, 11))) sv.getOverworld().setBlockState(p, Blocks.AIR.getDefaultState());
                    return true;
                }, false);
                // {grown oak logs, grown spruce logs, built tree's logs, house blocks}
                String start = groupSeen.get(0);
                int grown = Integer.parseInt(start.split(" ")[0]);
                String house = start.split(" ")[3];
                List<String> want = List.of(start, "0 " + grown + " 5 " + house, start, "0 0 5 " + house, start, grown + " 0 5 0", start,
                    "0 0 0 " + house, start);
                return grown >= 4 && want.equals(groupSeen)
                    ? "PASS species, delete and keep took the grown tree, the built one only when asked, and one undo each brought all back"
                    : "FAIL seen " + groupSeen + " want " + want;
            }, 0));

        // 도형 오브젝트(CMD-OBJECT-19, 20) — object=true 로 남긴 원기둥(반지름 4, 길이 3)을 X로 90도, Y로 37도 돌리면
        //     블록을 옮기지 않고 도형을 다시 그려, 기울어진 축의 원기둥과 칸 하나까지 같다. 옵션이 없으면 아무것도
        //     안 놓이고, 전단 회전으로 블록을 옮기면 테두리 칸이 다르다. 되돌리기 세 번(놓기, 두 회전)이면 처음대로.
        CASES.add(new Case("object.shape_keeps_field", 378,
            () -> { shapeObjectPolls = 0; },
            () -> {
                BlockPos c = regionMin(378).add(SHAPE_PIVOT[0], SHAPE_PIVOT[1], SHAPE_PIVOT[2]);
                runCommand("generate cylinder gold_block 4 3 at=" + xyz(c) + " object=true");
                runCommand("object rotate 90 x");
                runCommand("object rotate 37");
            },
            () -> { },
            // the three edits run in the player's edit order: checked once the region's gold is the tilted cylinder,
            // or after ~10 s (2 ticks a poll) so a wrong result fails instead of waiting out the gate
            () -> bpJobs() == 0 && (regionGold(378).equals(tiltedCylinder(378)) || ++shapeObjectPolls > 100),
            () -> {
                Set<BlockPos> want = tiltedCylinder(378);
                Set<BlockPos> got = regionGold(378);
                BlockPos lo = regionMin(378), hi = lo.add(REGION - 1, REGION - 1, REGION - 1);
                if (!want.stream().allMatch(p -> p.getX() >= lo.getX() && p.getY() >= lo.getY() && p.getZ() >= lo.getZ()
                        && p.getX() <= hi.getX() && p.getY() <= hi.getY() && p.getZ() <= hi.getZ())) {
                    return "FAIL the expected cylinder leaves region 378";
                }
                Set<BlockPos> missing = new HashSet<>(want);
                missing.removeAll(got);
                Set<BlockPos> extra = new HashSet<>(got);
                extra.removeAll(want);
                return missing.isEmpty() && extra.isEmpty()
                    ? "PASS the kept cylinder, turned 90 about X then 37 about Y, is the tilted cylinder (" + got.size() + " blocks)"
                    : "FAIL gold=" + got.size() + " want=" + want.size() + " missing=" + missing.size() + " extra=" + extra.size();
            }, 3));

        // 디스플레이 엔티티 — Axiom 의 디스플레이 편집. 금 블록 디스플레이를 놓고 → 없애고 → 되돌리면
        //     다시 생긴다(엔티티도 되돌리기가 된다). 끝나면 치운다.
        CASES.add(new Case("display.place_remove_undo", 109,
            () -> {},
            () -> {
                dispPhase = 0;
                GuiEditorPackets.displaySpawn(regionMin(109).add(5, 2, 5), "block", "gold_block", 1.0f, 0);
            },
            () -> {},
            () -> {
                BlockPos at = regionMin(109).add(5, 2, 5);
                UUID id = onServer(sv -> sv.getOverworld().getEntitiesByClass(
                        DisplayEntity.BlockDisplayEntity.class,
                        new Box(at).expand(1.5), e -> true).stream()
                    .map(Entity::getUuid).findFirst().orElse(null), null);
                switch (dispPhase) {
                    case 0 -> { if (id != null) { dispId = id; GuiEditorPackets.displayDelete(id); dispPhase = 1; } }
                    case 1 -> { if (id == null) { GuiEditorPackets.op("undo"); dispPhase = 2; } }
                    case 2 -> { if (id != null) { dispPhase = 3; return true; } }
                    default -> { }
                }
                return false;
            },
            () -> {
                BlockPos at = regionMin(109).add(5, 2, 5);
                String block = onServer(sv -> sv.getOverworld().getEntitiesByClass(
                        DisplayEntity.BlockDisplayEntity.class,
                        new Box(at).expand(1.5), e -> true).stream()
                    .map(e -> e.writeNbt(new NbtCompound()).getCompound("block_state").getString("Name"))
                    .findFirst().orElse("(none)"), "?");
                // tidy up: the display isn't a block, the region check won't clear it
                onServer(sv -> {
                    sv.getOverworld().getEntitiesByClass(DisplayEntity.class,
                        new Box(at).expand(1.5), e -> true).forEach(Entity::discard);
                    return true;
                }, false);
                return (dispPhase == 3 && "minecraft:gold_block".equals(block))
                    ? "PASS placed a gold block display, removed it, and undo brought it back"
                    : "FAIL phase=" + dispPhase + " (0 never placed, 1 never removed, 2 undo didn't bring it back) block=" + block;
            }, 0));

        // FastAsyncWorldEdit 의 //schem loadall — 폴더의 블루프린트를 한꺼번에 들고, 붙여넣을 때마다 하나를 무작위로.
        //     금 하나·다이아 하나를 폴더에 저장하고 loadall 한 뒤, 클립보드 브러시로 5×3 바닥을 15번 찍으면 모두 금이나
        //     다이아가 되고 둘 다 나온다(모두 같을 확률 2^-14; 되돌리기 한도 20 안).
        CASES.add(new Case("schem.loadall_random_paste", 164,
            () -> {
                BlockPos r = regionMin(164);
                GuiEditorPackets.selectPos(1, r.add(3, 1, 3));
                GuiEditorPackets.selectPos(2, r.add(7, 1, 5));
                GuiEditorPackets.op("set", "stone");
                GuiEditorPackets.selectPos(1, r.add(1, 5, 10));
                GuiEditorPackets.selectPos(2, r.add(1, 5, 10));
                GuiEditorPackets.op("set", "gold_block");
                GuiEditorPackets.selectPos(1, r.add(3, 5, 10));
                GuiEditorPackets.selectPos(2, r.add(3, 5, 10));
                GuiEditorPackets.op("set", "diamond_block");
            },
            () -> poolStep = 0,
            () -> { },
            () -> {
                BlockPos r = regionMin(164);
                if (poolStep == 0) {
                    // the copies read the world: wait for the prep's blocks
                    if (!(serverHas(r.add(1, 5, 10), "minecraft:gold_block") && serverHas(r.add(3, 5, 10), "minecraft:diamond_block")
                            && serverHas(r.add(7, 1, 5), "minecraft:stone"))) return false;
                    runCommand("selection pos1 " + xyz(r.add(1, 5, 10)).replace(',', ' '));
                    runCommand("selection pos2 " + xyz(r.add(1, 5, 10)).replace(',', ' '));
                    runCommand("clipboard copy");
                    runCommand("schematic save bp_pool_probe/a");
                    runCommand("selection pos1 " + xyz(r.add(3, 5, 10)).replace(',', ' '));
                    runCommand("selection pos2 " + xyz(r.add(3, 5, 10)).replace(',', ' '));
                    runCommand("clipboard copy");
                    runCommand("schematic save bp_pool_probe/b");
                    runCommand("schematic loadall bp_pool_probe");
                    runRaw("item replace entity @s weapon.mainhand with minecraft:stick");
                    runCommand("tool brush clipboard");
                    teleportLooking(r.add(5, 4, 5), 0f, 90f);
                    poolStep = 1;
                    return false;
                }
                if (poolStep == 1) {
                    if (!(playerNear(r.add(5, 4, 5), 1.5) && MC.player.getMainHandStack().isOf(Items.STICK))) return false;
                    poolStep = 2;
                    return false;
                }
                int step = poolStep++ - 2;
                if (step % 4 == 0 && step / 4 < 15) rightClickBlock(r.add(3 + (step / 4) % 5, 1, 3 + (step / 4) / 5));
                return step >= 15 * 4 + 8;
            },
            () -> {
                BlockPos r = regionMin(164);
                int gold = countIn(new BlockPos[]{r.add(3, 1, 3), r.add(7, 1, 5)}, "minecraft:gold_block");
                int diamond = countIn(new BlockPos[]{r.add(3, 1, 3), r.add(7, 1, 5)}, "minecraft:diamond_block");
                runCommand("tool unbind");
                runRaw("item replace entity @s weapon.mainhand with minecraft:air");
                runCommand("schematic delete bp_pool_probe/a");
                runCommand("schematic delete bp_pool_probe/b");
                runCommand("schematic clear");
                poolStep = 0;
                return (gold + diamond == 15 && gold > 0 && diamond > 0)
                    ? "PASS loadall held both blueprints: 15 dabs pasted " + gold + " gold and " + diamond + " diamond"
                    : "FAIL gold " + gold + ", diamond " + diamond + " (want 15 in all, both)";
            }, 18));

        // Axiom 의 Clipboard Installation — 블루프린트 공유 코드. 금 하나를 복사해 /bp schematic code 로 코드를 받고(채팅),
        //     그 코드를 설치 패킷으로 보내면 블루프린트가 installed/ 에 생기고 클립보드가 된다.
        CASES.add(new Case("schem.code_install", 168,
            () -> {
                BlockPos a = regionMin(168).add(2, 2, 2);
                GuiEditorPackets.selectPos(1, a);
                GuiEditorPackets.selectPos(2, a);
                GuiEditorPackets.op("set", "gold_block");
            },
            () -> {
                installStep = 0;
                installSent = false;
                copiedCode = "";
                chatMark = CHAT.size();
            },
            () -> { },
            () -> {
                BlockPos a = regionMin(168).add(2, 2, 2);
                if (installStep == 0) {
                    if (!serverHas(a, "minecraft:gold_block")) return false;
                    runCommand("selection pos1 " + xyz(a).replace(',', ' '));
                    runCommand("selection pos2 " + xyz(a).replace(',', ' '));
                    runCommand("clipboard copy");
                    runCommand("schematic code bp_code_probe");
                    installStep = 1;
                    return false;
                }
                if (++installStep == 10) {
                    // the code the chat line offers to copy, sent the way the editor's install button sends it
                    installSent = copiedCode.startsWith("bpstruct1:bp_code_probe:") && GuiEditorPackets.installBlueprint(copiedCode);
                }
                return installStep > 30;
            },
            () -> {
                boolean ready = chatSince(chatMark, "bp_code_probe");
                boolean installed = Files.exists(schemDir().resolve("installed").resolve("bp_code_probe.nbt"));
                runCommand("schematic delete installed/bp_code_probe");
                installStep = 0;
                return (ready && installSent && installed)
                    ? "PASS schem code offered a click-to-copy code, and sending it put the blueprint in installed/"
                    : "FAIL code offered " + ready + ", copied " + copiedCode.length() + " chars, sent " + installSent + ", installed " + installed;
            }, 1));

        // FastAsyncWorldEdit 의 //schem move — 저장한 블루프린트를 폴더로 옮기면 파일이 그 폴더로 가고 맨 위에서는 사라진다.
        CASES.add(new Case("schem.move_to_folder", 152,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(152).add(5, 1, 5));
                GuiEditorPackets.selectPos(2, regionMin(152).add(5, 1, 5));
                GuiEditorPackets.op("set", "gold_block");
            },
            () -> {
                runCommand("clipboard copy");
                runCommand("schematic save bp_move_probe");
            },
            () -> runCommand("schematic move bp_move_probe bp_probe_dir"),
            () -> Files.exists(schemDir().resolve("bp_move_probe.nbt")),
            () -> {
                boolean moved = Files.exists(schemDir().resolve("bp_probe_dir").resolve("bp_move_probe.nbt"));
                boolean goneFromTop = !Files.exists(schemDir().resolve("bp_move_probe.nbt"));
                runCommand("schematic delete bp_probe_dir/bp_move_probe");
                return (moved && goneFromTop)
                    ? "PASS schem move put bp_move_probe into bp_probe_dir and it left the top folder"
                    : "FAIL in the folder " + moved + ", gone from the top " + goneFromTop;
            }, 1));

        // 9t) 블루프린트 썸네일 — 브라우저에서 고른 블루프린트의 아이소메트릭 그림.
        //     3x1x2 금 블루프린트: 보이는 픽셀은 전부 금의 지도색이고, 윗면·남면·동면이 서로 다른
        //     명암 3단으로 보여야 입체다(위에서 본 지도 그림이면 한 단뿐). 모서리는 투명.
        //     텍스처 가운데에도 같은 그림이 올라가 있어야 하고, 패널을 띄워 화면도 찍는다.
        CASES.add(new Case("schem.browser_thumbnail", 63,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(63).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(63).add(3, 1, 2));   // 3 x 1 x 2
                GuiEditorPackets.op("set", "gold_block");
            },
            () -> {},
            () -> {
                // save, list and load go out in order once the gold is really there (a cold first
                // case saved the cells before its set landed: an empty blueprint, a clear picture)
                GuiEditorPackets.schemSaveSelection("harness_thumb");
                GuiEditorPackets.schemList();
                SchematicListStore.setSelected("harness_thumb.nbt");
                GuiEditorPackets.schemLoad("harness_thumb.nbt");
                if (MC.currentScreen instanceof EditorUiSurface scr) {
                    thumbSidebarOpened = false;
                    scr.openScreen(EditorScreenId.IO.id);
                }
            },
            () -> isBlock(regionMin(63).add(1, 1, 1), "minecraft:gold_block")
                    && isBlock(regionMin(63).add(3, 1, 2), "minecraft:gold_block"),
            () -> {
                screenshot("editor-test-thumbnail.png");
                if (thumbSidebarOpened
                        && MC.currentScreen instanceof EditorUiSurface scr) {
                    scr.setRightCollapsed(true);
                }
                var t = SchematicListStore.getThumbnail();
                if (t == null || !"harness_thumb.nbt".equals(t.name())) return "FAIL no thumbnail for the picked blueprint: " + t;
                Set<Integer> gold = new HashSet<>();
                for (var b : MapColor.Brightness.values()) gold.add(MapColor.GOLD.getRenderColor(b));
                int shown = 0, off = 0, clear = 0;
                Set<Integer> shades = new HashSet<>();
                for (int px : t.pixels()) {
                    if ((px >>> 24) == 0) clear++;
                    else if (gold.contains(px)) { shown++; shades.add(px); }
                    else off++;
                }
                // what the panel shows: drawn here with the gold block's own texture (the preview
                // holds the whole blueprint), so texture detail — many colours, not 3 flat shades —
                // averaging gold, with the corners still clear
                var tex = MC.getTextureManager().getTexture(
                        BlueprintThumbnailTexture.ID);
                boolean textured = SchematicListStore.isTextured();
                int texColours = 0, texOpaque = 0;
                long sr = 0, sb = 0;
                boolean cornersClear = false;
                if (tex instanceof NativeImageBackedTexture nt && nt.getImage() != null) {
                    var img = nt.getImage();
                    Set<Integer> colours = new HashSet<>();
                    for (int yy = 0; yy < img.getHeight(); yy++) for (int xx = 0; xx < img.getWidth(); xx++) {
                        int c = img.getColor(xx, yy);
                        if ((c >>> 24) == 0) continue;
                        texOpaque++;
                        colours.add(c);
                        sr += c & 0xFF;
                        sb += (c >> 16) & 0xFF;
                    }
                    texColours = colours.size();
                    cornersClear = (img.getColor(0, 0) >>> 24) == 0
                            && (img.getColor(img.getWidth() - 1, img.getHeight() - 1) >>> 24) == 0;
                }
                long avgR = texOpaque == 0 ? 0 : sr / texOpaque, avgB = texOpaque == 0 ? 0 : sb / texOpaque;
                boolean goldTexture = textured && texColours > 8 && avgR > 150 && avgR > avgB + 60 && cornersClear;
                return (shown > 0 && off == 0 && clear > 0 && shades.size() == 3 && goldTexture)
                    ? "PASS isometric thumbnail: server picture " + shown + " gold pixels in 3 shades; panel picture drawn with"
                        + " the gold block texture (" + texColours + " colours, avg R" + avgR + "/B" + avgB + ")"
                    : "FAIL shown=" + shown + " otherColour=" + off + " transparent=" + clear + " shades=" + shades.size()
                        + " textured=" + textured + " texColours=" + texColours + " avgR=" + avgR + " avgB=" + avgB
                        + " cornersClear=" + cornersClear;
            }, 1));

        // 9t-rich) 복합 디오라마 썸네일(2D FBO + 3D 브라우저 모달):
        //     석재/석영 코너(Voxel AO), 참나무 잎(바이옴 틴트), 물에 잠긴 참나무 계단(waterlogged),
        //     인접 하늘색 색유리(반투명 내부 면 컬링), 상자(ENTITYBLOCK_ANIMATED)를 한 번에 검증한다.
        CASES.add(new Case("schem.rich_thumbnail", 232,
            () -> onServer(sv -> {
                var w = sv.getOverworld();
                BlockPos o = regionMin(232).add(2, 1, 2);
                for (int dx = 0; dx < 5; dx++) {
                    for (int dz = 0; dz < 5; dz++) {
                        w.setBlockState(o.add(dx, 0, dz), Blocks.STONE_BRICKS.getDefaultState());
                    }
                }
                for (int dy = 1; dy <= 2; dy++) {
                    for (int dz = 0; dz <= 2; dz++) w.setBlockState(o.add(0, dy, dz), Blocks.STONE_BRICKS.getDefaultState());
                    for (int dx = 1; dx <= 2; dx++) w.setBlockState(o.add(dx, dy, 0), Blocks.STONE_BRICKS.getDefaultState());
                }
                var quartz = Blocks.QUARTZ_STAIRS.getDefaultState().with(Properties.HORIZONTAL_FACING, Direction.SOUTH);
                w.setBlockState(o.add(1, 1, 1), quartz);
                w.setBlockState(o.add(1, 1, 2), quartz);
                w.setBlockState(o.add(2, 1, 2), Blocks.CHEST.getDefaultState().with(Properties.HORIZONTAL_FACING, Direction.SOUTH));
                w.setBlockState(o.add(4, 1, 1), Blocks.OAK_LOG.getDefaultState());
                var leaves = Blocks.OAK_LEAVES.getDefaultState().with(Properties.PERSISTENT, true);
                int[][] canopy = {{4,2,1},{3,2,1},{4,2,0},{4,2,2},{4,3,1},{3,3,1}};
                for (int[] p : canopy) w.setBlockState(o.add(p[0], p[1], p[2]), leaves);
                var waterStair = Blocks.OAK_STAIRS.getDefaultState()
                        .with(Properties.HORIZONTAL_FACING, Direction.NORTH)
                        .with(Properties.WATERLOGGED, true);
                for (int dx = 1; dx <= 3; dx++) w.setBlockState(o.add(dx, 1, 4), waterStair);
                var glass = Blocks.LIGHT_BLUE_STAINED_GLASS.getDefaultState();
                for (int dy = 1; dy <= 2; dy++) {
                    for (int dz = 3; dz <= 4; dz++) w.setBlockState(o.add(4, dy, dz), glass);
                }
                return true;
            }, false),
            () -> {
                BlockPos o = regionMin(232).add(2, 1, 2);
                GuiEditorPackets.selectPos(1, o);
                GuiEditorPackets.selectPos(2, o.add(4, 3, 4));
                GuiEditorPackets.schemSaveSelection("harness_rich");
                GuiEditorPackets.schemList();
            },
            () -> {
                SchematicListStore.setSelected("harness_rich.nbt");
                GuiEditorPackets.schemLoad("harness_rich.nbt");
                openScreen(EditorScreenId.SCHEMATIC_BROWSER.id);
            },
            () -> SchematicListStore.getEntries().stream().anyMatch(e -> "harness_rich.nbt".equals(e.name())),
            () -> {
                screenshot("editor-test-rich-3d.png");
                var t = SchematicListStore.getThumbnail();
                boolean textured = SchematicListStore.isTextured();
                boolean previewComplete = SchematicListStore.isPreviewComplete();
                int texColours = 0, texOpaque = 0, greenPx = 0, warmPx = 0, bluePx = 0, neutralPx = 0;
                boolean cornersClear = false;
                var tex = MC.getTextureManager().getTexture(BlueprintThumbnailTexture.ID);
                if (tex instanceof NativeImageBackedTexture nt && nt.getImage() != null) {
                    var img = nt.getImage();
                    try {
                        img.writeTo(new File("editor-test-rich-2d.png"));
                    } catch (IOException ignored) {}
                    Set<Integer> colours = new HashSet<>();
                    for (int yy = 0; yy < img.getHeight(); yy++) for (int xx = 0; xx < img.getWidth(); xx++) {
                        int c = img.getColor(xx, yy);
                        int a = c >>> 24;
                        if (a <= 16) continue;
                        texOpaque++;
                        colours.add(c);
                        int r = c & 0xFF, g = (c >> 8) & 0xFF, b = (c >> 16) & 0xFF;
                        if (g > r + 15 && g > b + 20) greenPx++;
                        else if (r > b + 25 && g > b + 10 && r >= g) warmPx++;
                        else if (b > r + 20 && b > g + 5) bluePx++;
                        else if (Math.abs(r - b) <= 20) neutralPx++;
                    }
                    texColours = colours.size();
                    cornersClear = (img.getColor(0, 0) >>> 24) == 0
                            && (img.getColor(img.getWidth() - 1, img.getHeight() - 1) >>> 24) == 0;
                }
                closeOverlay(EditorScreenId.SCHEMATIC_BROWSER.id);
                try { Files.deleteIfExists(schemDir().resolve("harness_rich.nbt")); } catch (IOException ignored) {}
                GuiEditorPackets.schemList();
                onServer(sv -> {
                    var w = sv.getOverworld();
                    BlockPos o = regionMin(232).add(2, 1, 2);
                    for (int dx = 0; dx < 5; dx++) for (int dy = 0; dy < 4; dy++) for (int dz = 0; dz < 5; dz++) {
                        w.setBlockState(o.add(dx, dy, dz), Blocks.AIR.getDefaultState());
                    }
                    return true;
                }, false);
                boolean thumbNamed = t != null && "harness_rich.nbt".equals(t.name());
                boolean ok = thumbNamed && textured && previewComplete && cornersClear
                        && texOpaque > 3000 && texColours >= 60
                        && greenPx >= 40 && warmPx >= 40 && bluePx >= 40 && neutralPx >= 200;
                return ok
                    ? "PASS rich 2D+3D thumbnail (" + texColours + " colours, opaque=" + texOpaque
                        + ", green=" + greenPx + ", warm=" + warmPx + ", blue=" + bluePx + ", neutral=" + neutralPx + ")"
                    : "FAIL thumbNamed=" + thumbNamed + " textured=" + textured + " previewComplete=" + previewComplete
                        + " cornersClear=" + cornersClear + " opaque=" + texOpaque + " colours=" + texColours
                        + " green=" + greenPx + " warm=" + warmPx + " blue=" + bluePx + " neutral=" + neutralPx;
            }, 0));

        // 9t') 블루프린트 폴더 + 검색 — Axiom 브라우저처럼. "harness_dir/nested_probe" 로 저장하면
        //      폴더가 생기고, 맨 위에는 폴더 줄만, 폴더 안에는 파일 줄이, 검색(대소문자 무시)은
        //      모든 폴더에서 찾는다. "../" 로 폴더 밖에 쓰려는 저장은 거절돼 파일이 어디에도 없다.
        //      저장은 금블록이 실제로 놓인 뒤에(차가운 첫 케이스에선 set 이 1초 넘게 걸려, 빈 칸을
        //      저장해 "빈 블루프린트"가 됐다).
        CASES.add(new Case("schem.browser_folders_search", 70,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(70).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(70).add(1, 1, 1));
                GuiEditorPackets.op("set", "gold_block");
            },
            () -> {},
            () -> {
                GuiEditorPackets.schemSaveSelection("harness_dir/nested_probe");
                GuiEditorPackets.schemSaveSelection("../escape_probe");
                GuiEditorPackets.schemList();
            },
            () -> isBlock(regionMin(70).add(1, 1, 1), "minecraft:gold_block"),
            () -> {
                var entries = SchematicListStore.getEntries();
                String nested = "harness_dir/nested_probe.nbt";
                var top = SchematicListStore.rows(entries, "", "");
                var inDir = SchematicListStore.rows(entries, "harness_dir/", "");
                var found = SchematicListStore.rows(entries, "", "NESTED_pro");
                boolean folderRow = top.stream().anyMatch(r -> r.folder() && r.path().equals("harness_dir/"));
                boolean notAtTop = top.stream().noneMatch(r -> !r.folder() && r.path().equals(nested));
                boolean fileInDir = inDir.stream().anyMatch(r -> !r.folder() && r.path().equals(nested)
                        && r.label().equals("nested_probe.nbt"));
                boolean searched = found.stream().anyMatch(r -> r.path().equals(nested));
                boolean escapeListed = entries.stream().anyMatch(e -> e.name().contains("escape_probe"));
                boolean escapeFile = new File("config/buildpali/escape_probe.nbt").exists()
                        || new File("config/escape_probe.nbt").exists();
                boolean ok = folderRow && notAtTop && fileInDir && searched && !escapeListed && !escapeFile;
                return ok
                    ? "PASS saved into a folder: folder row at the top, the file inside it, search finds it; ../ refused"
                    : "FAIL folderRow=" + folderRow + " notAtTop=" + notAtTop + " fileInDir=" + fileInDir
                        + " searched=" + searched + " escapeListed=" + escapeListed + " escapeFile=" + escapeFile;
            }, 1));

        // 9t'') 폴더 안에서 고르기 — 목록이 보여 준 경로 그대로 불러오면 미리보기가 뜨고, 패널은
        //       그 폴더를 연 채(경로 줄 + 상위 폴더 버튼 + 파일)로 그려진다. 화면을 찍어 눈으로 확인.
        CASES.add(new Case("schem.browser_folder_pick", 71,
            () -> {},
            () -> {
                String nested = "harness_dir/nested_probe.nbt";
                GuiEditorPackets.schemLoad(nested);
                // not marked as picked: on the harness's small window the picture would push the
                // folder rows below the fold of the screenshot
                SchematicListStore.setFolder("harness_dir/");
                if (MC.currentScreen instanceof EditorUiSurface scr) {
                    // activateRightPanel opens the dock (also one the layout hid); flipping the user's
                    // collapse here left it shut for the cases after
                    folderSidebarOpened = false;
                    scr.openScreen(EditorScreenId.IO.id);
                }
            },
            () -> {},
            () -> EditorState.get().clipboardPreviewActive
                    && ClipboardGhostStore.getBlocks().size() == 1,
            () -> {
                screenshot("editor-test-folders.png");
                var st = EditorState.get();
                boolean loaded = st.clipboardPreviewActive
                        && ClipboardGhostStore.getBlocks().size() == 1;
                var t = SchematicListStore.getThumbnail();
                boolean pictured = t != null && "harness_dir/nested_probe.nbt".equals(t.name());
                SchematicListStore.setFolder("");
                SchematicListStore.setSelected("");
                if (folderSidebarOpened
                        && MC.currentScreen instanceof EditorUiSurface scr) {
                    scr.setRightCollapsed(!scr.isRightCollapsed());
                }
                try {   // a name with a space, as WorldEdit's folder can hold (next case)
                    Path lib = Path.of("config", "buildpali", "schematics");
                    Files.copy(lib.resolve("harness_dir").resolve("nested_probe.nbt"),
                            lib.resolve("harness spaced.nbt"), StandardCopyOption.REPLACE_EXISTING);
                } catch (Exception e) {
                    LOGGER.warn("[EditorTest] spaced copy failed: {}", e.toString());
                }
                GuiEditorPackets.schemDelete("harness_dir/nested_probe.nbt");
                GuiEditorPackets.schemList();
                return (loaded && pictured)
                    ? "PASS picked inside the folder by its listed path: 1-block preview and its picture arrived"
                    : "FAIL loadedPreview=" + loaded + " thumbnailFor=" + (t == null ? null : t.name());
            }, 0));

        // 9t3) 이름에 공백이 있는 블루프린트 — WorldEdit 폴더 파일은 "my house.schem" 일 수 있다.
        //        서버가 이름을 첫 공백에서 잘라("my") 불러오지 못했다. 파일을 공백 이름으로 복사해
        //        목록에 뜬 이름 그대로 불러온다.
        CASES.add(new Case("schem.browser_spaced_name", 72,
            () -> {},
            () -> GuiEditorPackets.schemList(),
            () -> GuiEditorPackets.schemLoad("harness spaced.nbt"),
            () -> SchematicListStore.getEntries().stream()
                    .anyMatch(e -> e.name().equals("harness spaced.nbt")),
            () -> {
                var t = SchematicListStore.getThumbnail();
                boolean loaded = EditorState.get().clipboardPreviewActive
                        && t != null && "harness spaced.nbt".equals(t.name());
                GuiEditorPackets.schemDelete("harness spaced.nbt");
                GuiEditorPackets.schemList();
                return loaded
                    ? "PASS a blueprint named with a space loaded by its listed name"
                    : "FAIL preview=" + EditorState.get().clipboardPreviewActive
                        + " thumbnailFor=" + (t == null ? null : t.name()) + " (\"harness\" = the name was cut at the space)";
            }, 0));

        // 9j) 블루프린트 브라우저 왕복 — 패널 버튼이 실제로 보내는 순서 그대로:
        //     [저장] save_selection + list  →  [목록 항목 클릭] 목록에 뜬 이름 그대로 load  →  배치.
        //     예전 테스트는 copy 와 save 를 일부러 다른 틱에 나눠 보내 경쟁을 피했는데, 실제 버튼은
        //     같은 클릭에 보냈고(이전 클립보드가 저장됨), 목록 이름(.nbt)으로는 불러오지도 못했다.
        //     방향 있는 블록으로 저장해 .nbt 이 상태까지 보존하는지도 본다.
        CASES.add(new Case("schem.browser_roundtrip", 19,
            () -> { selRegion(19, 1, 3); GuiEditorPackets.op("set", "oak_stairs[facing=west,half=top]"); },
            () -> {
                GuiEditorPackets.schemSaveSelection("harness_probe");
                GuiEditorPackets.schemList();
            },
            () -> {
                String listed = SchematicListStore
                        .getEntries().stream().map(e -> e.name())
                        .filter(n -> n.startsWith("harness_probe")).findFirst().orElse("harness_probe");
                GuiEditorPackets.schemLoad(listed);
                GuiEditorPackets.pasteAt(regionMin(19).add(6, 1, 6));
            },
            () -> {
                boolean listed = SchematicListStore
                        .getEntries().stream().anyMatch(e -> e.name().startsWith("harness_probe"));
                if (!listed) return "FAIL probe not in the browser list (save failed)";
                int ok = 0;
                String sample = "";
                for (int dx = 0; dx < 4; dx++) for (int dy = 0; dy < 4; dy++) for (int dz = 0; dz < 4; dz++) {
                    String st = stairState(regionMin(19).add(6 + dx, 1 + dy, 6 + dz));
                    if ("west/top".equals(st)) ok++; else if (sample.isEmpty()) sample = st;
                }
                return ok == 64
                    ? "PASS saved, listed, loaded by its listed name and placed: 64 stairs still west/top"
                    : "FAIL placed " + ok + "/64 west/top (first other: " + sample + ")";
            }, 2));

        // 9j') 브라우저 삭제 — 채팅 명령이 아니라 패킷으로, 목록 이름 그대로.
        CASES.add(new Case("schem.browser_delete", 21,
            () -> {},
            () -> {
                GuiEditorPackets.schemDelete("harness_probe.nbt");
                GuiEditorPackets.schemList();
            },
            () -> {
                boolean still = SchematicListStore
                        .getEntries().stream().anyMatch(e -> e.name().startsWith("harness_probe"));
                return still ? "FAIL probe still listed after delete" : "PASS deleted via packet, gone from the list";
            }, 0));

        // 9z) CLI 스케매틱 — WorldEdit 식 흐름 /bp clipboard copy → /bp schematic save → clip clear → schem load.
        //     (dev 실행엔 3DIO 가 없어 예전엔 "schematic save <이름>" 자체가 없는 명령이었다.)
        //     통합 서버라 서버 쪽 클립보드를 직접 읽어 확인: clear 뒤 27 이면 load 가 된 것.
        CASES.add(new Case("schem.cli_roundtrip", 40,
            () -> { selRegion(40, 1, 2); GuiEditorPackets.op("set", "gold_block"); },
            () -> runCommand("clipboard copy"),
            () -> {
                runCommand("schematic save cli_probe");
                runCommand("clipboard clear");
                runCommand("schematic load cli_probe");
            },
            () -> {
                int n = serverClipboardCount();
                boolean file = Files.isRegularFile(net.fabricmc.loader.api.FabricLoader.getInstance()
                        .getConfigDir().resolve("buildpali").resolve("schematics").resolve("cli_probe.nbt"));
                return (file && n == 27)
                    ? "PASS /bp schematic save wrote cli_probe.nbt; load after clear restored 27 blocks"
                    : "FAIL file=" + file + " clipboardAfterLoad=" + n + " (expected true / 27)";
            }, 1));

        // 엔티티 패널 — Gemini 의 소환·세기·없애기 버튼은 없는 /bp entity·summon·kill 을 보냈다. 이제 패킷: 갑옷 거치대
        //     둘(하나는 팔과 고개 숙인 자세)과 블록 디스플레이 하나를 소환하고, 조준점 둘레에서 '디스플레이'만 없애면
        //     거치대 둘은 남고 자세가 맞아야 한다.
        CASES.add(new Case("entities.panel_ops", 194,
            () -> onServer(sv -> {
                BlockPos r = regionMin(194);
                for (var e : sv.getOverworld().getOtherEntities(null, new Box(r).expand(14),
                        e -> !(e instanceof PlayerEntity))) e.discard();
                return true;
            }, false),
            () -> {
                BlockPos r = regionMin(194);
                GuiEditorPackets.entitySummon("minecraft:armor_stand", r.add(3, 1, 3), "{ShowArms:1b,NoGravity:1b,Pose:{Head:[-30f,0f,0f]}}");
                GuiEditorPackets.entitySummon("minecraft:armor_stand", r.add(8, 1, 8), "{NoGravity:1b}");
                GuiEditorPackets.entitySummon("minecraft:block_display", r.add(5, 1, 5), "{block_state:{Name:\"minecraft:gold_block\"}}");
            },
            () -> GuiEditorPackets.entityRemove("displays", 6, regionMin(194).add(5, 1, 5), false),
            () -> regionEntities(194).size() == 3,
            () -> {
                var left = regionEntities(194);
                long stands = left.stream().filter(e -> e instanceof ArmorStandEntity).count();
                long displays = left.stream().filter(e -> e instanceof DisplayEntity).count();
                boolean posed = left.stream().anyMatch(e -> e instanceof ArmorStandEntity a
                    && a.shouldShowArms() && Math.abs(a.getHeadRotation().getPitch() + 30f) < 0.01f);
                onServer(sv -> {
                    for (var e : sv.getOverworld().getOtherEntities(null, new Box(regionMin(194)).expand(14),
                            e -> !(e instanceof PlayerEntity))) e.discard();
                    return true;
                }, false);
                return (stands == 2 && displays == 0 && posed)
                    ? "PASS summoned two armor stands and a block display from the panel; removing displays around"
                        + " the aimed block took only the display, and the posed stand has its arms and bowed head"
                    : "FAIL stands=" + stands + " displays=" + displays + " posed=" + posed;
            }, 0));

        // NBT 편집기 — Gemini 의 편집기는 빈 {} 로 열리고 [적용]은 토스트만 띄웠다. 이제 조준한 대상의 NBT 를
        //     서버에서 받아 열고, [적용]은 /data merge 처럼 합친다: 다이아 3개 든 상자에 이름을 붙이면 다이아는 그대로,
        //     갑옷 거치대에 Invisible:1b 를 합치면 투명해진다.
        CASES.add(new Case("nbt.editor_roundtrip", 195,
            () -> {
                BlockPos c = regionMin(195).add(5, 1, 5);
                nbtSawDiamonds = false;
                nbtStandId = onServer(sv -> {
                    var w = sv.getOverworld();
                    w.setBlockState(c, Blocks.CHEST.getDefaultState());
                    if (w.getBlockEntity(c) instanceof ChestBlockEntity chest) {
                        chest.setStack(0, new ItemStack(Items.DIAMOND, 3));
                    }
                    var stand = new ArmorStandEntity(w, c.getX() + 3.5, c.getY(), c.getZ() + 0.5);
                    stand.setNoGravity(true);
                    w.spawnEntity(stand);
                    return stand.getUuidAsString();
                }, "");
            },
            () -> {
                BlockPos c = regionMin(195).add(5, 1, 5);
                nbtVersionAtAsk = NbtViewStore.version();
                GuiEditorPackets.nbtEdit("block:" + c.getX() + "," + c.getY() + "," + c.getZ(), "");
            },
            () -> {
                BlockPos c = regionMin(195).add(5, 1, 5);
                nbtSawDiamonds = NbtViewStore.last().snbt().contains("minecraft:diamond");
                GuiEditorPackets.nbtEdit("block:" + c.getX() + "," + c.getY() + "," + c.getZ(), "{CustomName:'\"HarnessChest\"'}");
                GuiEditorPackets.nbtEdit("entity:" + nbtStandId, "{Invisible:1b}");
            },
            () -> NbtViewStore.version() > nbtVersionAtAsk,
            () -> {
                BlockPos c = regionMin(195).add(5, 1, 5);
                String[] got = onServer(sv -> {
                    var w = sv.getOverworld();
                    String name = "", items = "";
                    if (w.getBlockEntity(c) instanceof ChestBlockEntity chest) {
                        name = chest.getCustomName() == null ? "" : chest.getCustomName().getString();
                        items = chest.getStack(0).getCount() + "x" + Registries.ITEM.getId(chest.getStack(0).getItem()).getPath();
                        chest.clear();   // no items spilled when it goes
                    }
                    var stand = w.getEntity(UUID.fromString(nbtStandId));
                    String invisible = stand == null ? "gone" : String.valueOf(stand.isInvisible());
                    if (stand != null) stand.discard();
                    w.setBlockState(c, Blocks.AIR.getDefaultState());
                    return new String[]{name, items, invisible};
                }, new String[]{"?", "?", "?"});
                boolean ok = nbtSawDiamonds && "HarnessChest".equals(got[0]) && "3xdiamond".equals(got[1]) && "true".equals(got[2]);
                return (ok ? "PASS the editor got the chest's NBT (its diamonds), a merged name kept the 3 diamonds, and a"
                        + " merged Invisible:1b made the armor stand invisible"
                    : "FAIL sawDiamonds=" + nbtSawDiamonds + " name=" + got[0] + " items=" + got[1] + " invisible=" + got[2]);
            }, 0));
    }

    private static int groupStep, groupWait;
    private static final List<String> groupSeen = new ArrayList<>();

    /** Logs of the grown tree as oak and as spruce, logs of the built tree, and blocks of the house. */
    private static String groupCounts() {
        BlockPos r = regionMin(420);
        return onServer(sv -> {
            int[] n = new int[4];
            for (BlockPos p : BlockPos.iterate(r.add(0, 2, 0), r.add(11, 11, 11))) {
                var s = sv.getOverworld().getBlockState(p);
                boolean built = p.getZ() == r.getZ() + 8;
                if (s.isOf(Blocks.OAK_LOG)) n[built ? 2 : 0]++;
                else if (s.isOf(Blocks.SPRUCE_LOG)) n[1]++;
                else if (s.isOf(Blocks.BRICKS) || s.isOf(Blocks.GLASS)) n[3]++;
            }
            return n[0] + " " + n[1] + " " + n[2] + " " + n[3];
        }, "no answer");
    }

    private static int woodPhase, woodWait;
    private static String woodResult;
    private static String woodUsed;
    private static List<net.minecraft.block.BlockState> woodBefore = List.of();

    private static List<net.minecraft.block.BlockState> woodStates() {
        BlockPos r = regionMin(420);
        return onServer(sv -> {
            List<net.minecraft.block.BlockState> all = new ArrayList<>();
            for (BlockPos p : BlockPos.iterate(r, r.add(11, 11, 11))) all.add(sv.getOverworld().getBlockState(p));
            return all;
        }, List.of());
    }

    /** The player's objects that are trees (the case's floor hangs in the air, so it is an object too). */
    private static List<dev.buildpali.api.object.VoxelObject> woodTrees() {
        return dev.buildpali.core.platform.fabric.v1_21_1.object.VoxelObjectSessionManager.getInstance()
            .getObjectList(MC.player.getUuidAsString()).stream()
            .filter(o -> o.objectType() == dev.buildpali.api.object.VoxelObjectType.TREE).toList();
    }

    /** What is wrong once the tree at x=3 was deleted, or null: it is gone, the other stands, its foot is grass. */
    private static String woodAfterDelete() {
        BlockPos r = regionMin(420);
        return onServer(sv -> {
            var w = sv.getOverworld();
            var left = woodTrees();
            if (left.size() != 1) return "trees left=" + left.size() + " (want 1 of 2)";
            if (!left.get(0).name().startsWith("oak_tree")) return "the one left is " + left.get(0).name();
            int logs = 0, blocks = 0;
            for (BlockPos p : BlockPos.iterate(r.add(0, 2, 0), r.add(11, 11, 11))) {   // over the floor
                if (w.getBlockState(p).isAir()) continue;
                blocks++;
                if (w.getBlockState(p).isOf(Blocks.OAK_LOG)) {
                    logs++;
                    if (p.getX() != r.getX() + 7) return "a log of the deleted tree is left at " + p;
                }
            }
            if (logs < 4) return "the other tree has " + logs + " logs";
            if (blocks != left.get(0).blockCount()) return "blocks left=" + blocks + ", the other tree has " + left.get(0).blockCount();
            if (!w.getBlockState(r.add(3, 1, 5)).isOf(Blocks.GRASS_BLOCK)) return "under the deleted tree is " + w.getBlockState(r.add(3, 1, 5));
            return null;
        }, "the server did not answer");
    }
}
