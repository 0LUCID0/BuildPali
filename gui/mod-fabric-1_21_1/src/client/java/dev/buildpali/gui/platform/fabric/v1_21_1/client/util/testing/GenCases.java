package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing;

import dev.buildpali.gui.integration.GenCommandHelper;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import net.minecraft.util.math.BlockPos;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import net.minecraft.block.Blocks;
import net.minecraft.client.resource.language.I18n;
import net.minecraft.registry.Registries;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.Direction;
import java.util.List;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessFiles.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessLight.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessUi.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld.*;

/**
 * Editor harness cases: Generators (vanilla features, ores, recipes, terrain) and the biome panel.
 * <p>Cases are defined here and run in {@link EditorInteractionTestHarness#RUN_ORDER}; order matters (an
 * undo reaches two steps past its own edits, and some cases consume what the one before left).</p>
 */
final class GenCases {

    private GenCases() {}

    /** gen.vanilla_structure: snow blocks around the chunk before and after the igloo. */
    static final int[] iglooSnow = new int[2];
    /** gen.ores_in_stone: the box under region 148, and ore/dirt counts before, after, after undo. */
    static BlockPos[] oresBox = null;
    static final int[] oresCounts = new int[5];
    static int oresStep = 0;
    /** gen.ores_in_stone: stone, dirt and ore cells in its box before the case (natural terrain in a new world). */
    static final int[] oresBase = new int[3];

    static int countOres(BlockPos[] box) {
        return onServer(server -> {
            var world = server.getOverworld();
            int n = 0;
            for (BlockPos p : BlockPos.iterate(box[0], box[1])) {
                if (Registries.BLOCK.getId(world.getBlockState(p).getBlock()).getPath().endsWith("_ore")) n++;
            }
            return n;
        }, -1);
    }
    /** gen.heightmap_image_and_brush: the generated column heights, west to east. */
    static String heightmapColumns = "";

    /** Snow blocks (server side) in the 3×3 chunks around {@code pos}'s chunk, full height. */
    static int snowAroundChunk(BlockPos pos) {
        return onServer(server -> {
            var world = server.getOverworld();
            int cx = pos.getX() >> 4, cz = pos.getZ() >> 4, n = 0;
            BlockPos.Mutable at = new BlockPos.Mutable();
            for (int x = (cx - 1) << 4; x < (cx + 2) << 4; x++)
                for (int z = (cz - 1) << 4; z < (cz + 2) << 4; z++)
                    for (int y = world.getBottomY(); y < world.getTopY(); y++)
                        if (world.getBlockState(at.set(x, y, z)).isOf(Blocks.SNOW_BLOCK)) n++;
            return n;
        }, -1);
    }

    /** The way the player looked when gen.recipe_arch_wall built (arches and walls follow it). */
    static String recipeFacing = "north";

    /** biome.panel_picks_biome: ticks since it opened the panel. */
    static int biomeStep;

    static void add(List<Case> CASES) {
        // 바이옴 도구 — 바이옴 패널을 열면 빠른 도구의 바이옴 옵션이 열리고, "바이옴 ▾" 가 고르기 모달을 연다(스크린샷).
        //     거기서 사막을 누르면 도구가 사막으로 켜진다.
        CASES.add(new Case("biome.panel_picks_biome", 91,
            () -> biomeStep = 0,
            () -> {
                EditorState.get().deactivateActiveTool();
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) scr.activateRightPanel(DockablePanel.PanelType.BIOME);
            },
            () -> { },
            () -> {
                biomeStep++;
                if (biomeStep == 6) {
                    var open = findById(io.wispforest.owo.ui.core.Component.class, "biome.picker_open") instanceof io.wispforest.owo.ui.component.ButtonComponent b ? b : null;
                    if (open != null) open.onPress();
                }
                if (biomeStep == 16) {
                    screenshot("editor-test-biome-panel.png");
                    var cell = findById(io.wispforest.owo.ui.core.Component.class, "picker.minecraft:desert");
                    if (cell != null) cell.onMouseDown(5, 5, 0);
                }
                return biomeStep > 22;
            },
            () -> {
                var st = EditorState.get();
                boolean picked = "minecraft:desert".equals(st.biomeToolId) && "biome_paint".equals(st.activeTool);
                st.deactivateActiveTool();
                st.biomeToolId = "minecraft:plains";
                return picked
                    ? "PASS the biome panel opened the biome tool; its picker's desert armed the tool with minecraft:desert"
                    : "FAIL tool=" + st.activeTool + " biome=" + st.biomeToolId;
            }, 0));

        // WorldEdit 의 /feature — 바닐라 지형 요소(여기선 minecraft:oak)가 풀 블록 위에 실제 나무로 서고,
        //     되돌리기 한 번에 사라진다(오버레이에만 생성해 세션으로 쓰므로). 광석은 청크에 직접 써서 거부된다.
        CASES.add(new Case("gen.vanilla_feature", 130,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(130).add(6, 0, 6));
                GuiEditorPackets.selectPos(2, regionMin(130).add(6, 0, 6));
                GuiEditorPackets.op("set", "grass_block");
            },
            () -> {
                runCommand("gen feature minecraft:ore_iron " + xyz(regionMin(130).add(6, 1, 6)).replace(',', ' '));
                runCommand("gen feature minecraft:oak " + xyz(regionMin(130).add(6, 1, 6)).replace(',', ' '));
            },
            () -> {
                int logs = countOf(MC, 130, "minecraft:oak_log");
                int leaves = countOf(MC, 130, "minecraft:oak_leaves");
                boolean trunk = serverHas(regionMin(130).add(6, 1, 6), "minecraft:oak_log");
                return (trunk && logs >= 3 && leaves >= 20)
                    ? "PASS minecraft:oak grew on the grass block: " + logs + " logs, " + leaves + " leaves"
                    : "FAIL trunk at origin=" + trunk + " logs=" + logs + " leaves=" + leaves;
            }, 2));

        // WorldEdit 의 /structure — 바닐라 구조물(이글루)이 이 청크의 지표에 생기고, 되돌리기로 전부 사라진다.
        //     이글루는 케이스 영역 밖(지표)에 생기므로 청크 주변의 눈 블록 수로 확인한다.
        CASES.add(new Case("gen.vanilla_structure", 131,
            () -> iglooSnow[0] = snowAroundChunk(regionMin(131)),
            () -> runCommand("gen structure minecraft:igloo " + xyz(regionMin(131).add(6, 1, 6)).replace(',', ' ')),
            () -> {
                iglooSnow[1] = snowAroundChunk(regionMin(131));
                runCommand("history undo");
            },
            () -> snowAroundChunk(regionMin(131)) > iglooSnow[0],
            () -> {
                int now = snowAroundChunk(regionMin(131));
                int added = iglooSnow[1] - iglooSnow[0];
                return (added >= 20 && now == iglooSnow[0])
                    ? "PASS minecraft:igloo placed " + added + " snow blocks; undo took every one away"
                    : "FAIL snow before " + iglooSnow[0] + ", after place " + iglooSnow[1] + ", after undo " + now;
            }, 0));

        // WorldEdit 의 //flora 와 //forest — flora 는 없는 엔진 명령으로 가서 아무것도 안 했고 forest 는 명령조차
        //     없었다. 잔디 띠(z 1-4)에 flora 100% 면 잔디 기둥 40개 모두에 풀이나 꽃이 서고, 다른 잔디 띠(z 6-10)에
        //     forest oak 40% 면 참나무가 자란다.
        CASES.add(new Case("gen.flora_and_forest", 154,
            () -> {
                BlockPos r = regionMin(154);
                GuiEditorPackets.selectPos(1, r.add(1, 1, 1));
                GuiEditorPackets.selectPos(2, r.add(10, 1, 10));
                GuiEditorPackets.op("set", "grass_block");
            },
            () -> {
                BlockPos r = regionMin(154);
                runCommand("sel pos1 " + xyz(r.add(1, 1, 1)).replace(',', ' '));
                runCommand("sel pos2 " + xyz(r.add(10, 4, 4)).replace(',', ' '));
                runCommand("edit flora 100");
                runCommand("sel pos1 " + xyz(r.add(1, 1, 6)).replace(',', ' '));
                runCommand("sel pos2 " + xyz(r.add(10, 11, 10)).replace(',', ' '));
                runCommand("edit forest oak 40");
            },
            () -> {
                BlockPos r = regionMin(154);
                int plants = 0;
                for (int x = 1; x <= 10; x++) for (int z = 1; z <= 4; z++) {
                    BlockPos p = r.add(x, 2, z);
                    if (serverHas(p, "minecraft:short_grass") || serverHas(p, "minecraft:poppy") || serverHas(p, "minecraft:dandelion")) plants++;
                }
                int logs = countIn(new BlockPos[]{r, r.add(REGION - 1, REGION - 1, REGION - 1)}, "minecraft:oak_log");
                return (plants == 40 && logs > 0)
                    ? "PASS flora put a plant on all 40 grass columns; forest grew oak trees (" + logs + " logs)"
                    : "FAIL flora plants " + plants + "/40, oak logs " + logs;
            }, 4));

        // WorldEdit 의 /pumpkins — 없는 엔진 명령으로 가서 아무것도 안 했다. 잔디 바닥 가운데 서서 shape pumpkins 5 30
        //     이면 바닥 위에 호박이 생긴다.
        CASES.add(new Case("gen.pumpkins", 155,
            () -> {
                BlockPos r = regionMin(155);
                GuiEditorPackets.selectPos(1, r.add(1, 1, 1));
                GuiEditorPackets.selectPos(2, r.add(10, 1, 10));
                GuiEditorPackets.op("set", "grass_block");
            },
            () -> teleportLooking(regionMin(155).add(5, 2, 5), 0f, 90f),
            () -> runCommand("shape pumpkins 5 30"),
            () -> playerNear(regionMin(155).add(5, 2, 5), 1.5),
            () -> {
                BlockPos r = regionMin(155);
                int pumpkins = countIn(new BlockPos[]{r.add(1, 2, 1), r.add(10, 2, 10)}, "minecraft:pumpkin");
                return pumpkins > 0
                    ? "PASS pumpkin patches grew on the grass (" + pumpkins + " pumpkins)"
                    : "FAIL no pumpkins on the grass";
            }, 2));

        // FastAsyncWorldEdit 의 //img — 그림을 콘크리트·양털·테라코타로. 빨강·파랑/흰색·투명 2×2 그림을 벽으로 세우면
        //     블록은 셋(투명은 비움)이고 각각 빨강·파랑·흰 계열이다.
        CASES.add(new Case("gen.image_in_blocks", 159,
            HarnessFiles::writeColourPng,
            () -> teleportLooking(regionMin(159).add(5, 3, 2), 0f, 0f),
            () -> runCommand("gen image bp_test_colour 2 wall"),
            () -> playerNear(regionMin(159).add(5, 3, 2), 1.5),
            () -> {
                BlockPos r = regionMin(159);
                int red = 0, blue = 0, white = 0, other = 0;
                for (BlockPos p : BlockPos.iterate(r, r.add(REGION - 1, REGION - 1, REGION - 1))) {
                    if (MC.world == null) break;
                    String id = Registries.BLOCK.getId(MC.world.getBlockState(p).getBlock()).getPath();
                    if (id.equals("air")) continue;
                    if (id.startsWith("red_")) red++;
                    else if (id.startsWith("blue_") || id.startsWith("light_blue_")) blue++;
                    else if (id.startsWith("white_")) white++;
                    else other++;
                }
                return (red == 1 && blue == 1 && white == 1 && other == 0)
                    ? "PASS the 2x2 picture stands as a wall: one red, one blue, one white block, the see-through pixel left empty"
                    : "FAIL red " + red + ", blue " + blue + ", white " + white + ", other " + other;
            }, 1));

        // FastAsyncWorldEdit 의 //ores — 떠 있는 케이스 영역 높이(y≈250)는 광석대 밖이라, 영역 148 아래 y 0~15 에
        //     돌 상자(가운데 y 8 은 흙 층)를 만들고 gen ores: 광석이 생기되 흙은 광석이 되지 않는다(마스크). 되돌리기
        //     셋(광석, 흙, 돌)으로 그 자리는 다시 비어야 한다.
        CASES.add(new Case("gen.ores_in_stone", 148,
            () -> {
                BlockPos r = regionMin(148);
                oresBox = new BlockPos[]{new BlockPos(r.getX(), 0, r.getZ()), new BlockPos(r.getX() + 15, 15, r.getZ() + 15)};
                oresStep = 0;
                // y 0..15 is natural deepslate/stone (with ores) unless an earlier run left the box empty: the undos
                // must bring back what was there, not an empty box
                oresBase[0] = countIn(oresBox, "minecraft:stone");
                oresBase[1] = countIn(oresBox, "minecraft:dirt");
                oresBase[2] = countOres(oresBox);
                runCommand("sel pos1 " + xyz(oresBox[0]).replace(',', ' '));
                runCommand("sel pos2 " + xyz(oresBox[1]).replace(',', ' '));
                runCommand("edit set stone");
                runCommand("sel pos1 " + oresBox[0].getX() + " 8 " + oresBox[0].getZ());
                runCommand("sel pos2 " + oresBox[1].getX() + " 8 " + oresBox[1].getZ());
                runCommand("edit set dirt");
            },
            () -> {},
            () -> {},
            () -> {
                switch (oresStep) {
                    case 0 -> {
                        if (countIn(oresBox, "minecraft:dirt") != 256 || countIn(oresBox, "minecraft:stone") != 3840) return false;
                        runCommand("sel pos1 " + xyz(oresBox[0]).replace(',', ' '));
                        runCommand("sel pos2 " + xyz(oresBox[1]).replace(',', ' '));
                        runCommand("gen ores");
                        oresStep = 1;
                    }
                    case 1 -> {
                        oresCounts[1] = countOres(oresBox);
                        if (oresCounts[1] == 0) return false;
                        oresCounts[4] = countIn(oresBox, "minecraft:dirt");
                        runCommand("history undo block");   // "auto" would take the sel pos1/pos2 changes too
                        oresStep = 2;
                    }
                    case 2 -> {
                        if (countOres(oresBox) != 0) return false;
                        runCommand("history undo block 2");
                        oresStep = 3;
                    }
                    case 3 -> { return countIn(oresBox, "minecraft:stone") == oresBase[0] && countIn(oresBox, "minecraft:dirt") == oresBase[1]; }
                    default -> { return true; }
                }
                return false;
            },
            () -> {
                boolean dirtKept = oresCounts[4] == 256;
                boolean cleared = countIn(oresBox, "minecraft:stone") == oresBase[0] && countIn(oresBox, "minecraft:dirt") == oresBase[1]
                    && countOres(oresBox) == oresBase[2];
                return (oresCounts[1] > 0 && dirtKept && cleared)
                    ? "PASS gen ores put " + oresCounts[1] + " ore blocks in the stone, none in the dirt layer; the three undos put the box back as it was (stone " + oresBase[0] + ", ores " + oresBase[2] + ")"
                    : "FAIL ores " + oresCounts[1] + ", dirt after ores " + oresCounts[4] + "/256, box restored " + cleared + " (step " + oresStep
                        + "; stone " + countIn(oresBox, "minecraft:stone") + "/" + oresBase[0] + ", dirt " + countIn(oresBox, "minecraft:dirt") + "/" + oresBase[1]
                        + ", ores " + countOres(oresBox) + "/" + oresBase[2] + ")";
            }, 0));

        // 이미지 높이맵 — gen heightmap 은 아무 모듈에도 없는 "heightmap" 셰이프 명령으로 가서 아무 일도 안 했다.
        //     x 로 25/50/75/100% 회색인 4×1 PNG 로: gen heightmap 은 4×4 선택에 높이 1,2,3,4 기둥을, 높이맵
        //     브러시(반경 4, 세기 4)는 돌 바닥의 가운데를 2, 동쪽 끝을 4 올린다.
        CASES.add(new Case("gen.heightmap_image_and_brush", 144,
            () -> {
                writeGradientPng();
                BlockPos r = regionMin(144);
                GuiEditorPackets.selectPos(1, r.add(2, 1, 1));
                GuiEditorPackets.selectPos(2, r.add(10, 1, 11));
                GuiEditorPackets.op("set", "stone");
            },
            () -> {
                BlockPos r = regionMin(144);
                runCommand("sel pos1 " + xyz(r.add(0, 5, 0)).replace(',', ' '));
                runCommand("sel pos2 " + xyz(r.add(3, 5, 3)).replace(',', ' '));
                runCommand("gen heightmap bp_test_grad gold_block 4");
            },
            () -> {
                BlockPos r = regionMin(144);
                heightmapColumns = "";
                for (int x = 0; x <= 3; x++) {
                    int n = 0;
                    for (int y = 5; y <= 9; y++) if (serverHas(r.add(x, y, 1), "minecraft:gold_block")) n++;
                    heightmapColumns += n;
                }
                GuiEditorPackets.configureBrush("heightmap", "bp_test_grad|raise", 4, 4, "");
                GuiEditorPackets.applyBrush(r.add(6, 1, 6), "");
            },
            () -> serverHas(regionMin(144).add(3, 8, 1), "minecraft:gold_block"),
            () -> {
                BlockPos r = regionMin(144);
                boolean centre = serverHas(r.add(6, 3, 6), "minecraft:stone") && !serverHas(r.add(6, 4, 6), "minecraft:stone");
                boolean east = serverHas(r.add(10, 5, 6), "minecraft:stone");
                return ("1234".equals(heightmapColumns) && centre && east)
                    ? "PASS gen heightmap built columns 1,2,3,4 from the grey steps; the brush raised the floor 2 at its centre, 4 at the white edge"
                    : "FAIL columns " + heightmapColumns + " (want 1234), brush centre +2 " + centre + ", east +4 " + east;
            }, 3));

        // 레시피 구조물 — Gemini 의 버튼은 없는 gen cylinder / torus / spiral / wall -p 를 보냈다. 이제 /bp gen
        //     recipe: 조준한 블록 위에 3x3 받침·머리와 한 칸 기둥몸의 기둥, 가운데 기둥을 돌며 재료의 계단(참나무
        //     판자 → 참나무 계단)이 네 방향을 보는 나선 계단.
        CASES.add(new Case("gen.recipe_pillar_spiral", 198,
            () -> {},
            () -> {
                BlockPos r = regionMin(198);
                GenCommandHelper.sendRecipeCommand("pillar", 6, 0, "minecraft:stone_bricks", r.add(2, 0, 2));
                GenCommandHelper.sendRecipeCommand("spiral", 2, 6, "minecraft:oak_planks", r.add(8, 0, 3));
            },
            () -> {
                BlockPos r = regionMin(198);
                boolean base = serverHas(r.add(1, 1, 1), "minecraft:stone_bricks") && serverHas(r.add(3, 1, 3), "minecraft:stone_bricks");
                boolean shaft = serverHas(r.add(2, 3, 2), "minecraft:stone_bricks") && !serverHas(r.add(3, 3, 2), "minecraft:stone_bricks");
                boolean capital = serverHas(r.add(1, 6, 3), "minecraft:stone_bricks");
                boolean column = serverHas(r.add(8, 1, 3), "minecraft:oak_planks") && serverHas(r.add(8, 6, 3), "minecraft:oak_planks");
                String facings = onServer(server -> {
                    var w = server.getOverworld();
                    java.util.Set<String> out = new java.util.TreeSet<>();
                    for (BlockPos q : BlockPos.iterate(r.add(6, 1, 1), r.add(10, 6, 5))) {
                        var st = w.getBlockState(q);
                        if (st.isOf(net.minecraft.block.Blocks.OAK_STAIRS)) {
                            out.add(st.get(net.minecraft.state.property.Properties.HORIZONTAL_FACING).asString());
                        }
                    }
                    return String.join(",", out);
                }, "");
                boolean turns = facings.split(",").length == 4;
                return (base && shaft && capital && column && turns)
                    ? "PASS a pillar with its 3x3 base and capital on a one-block shaft; a spiral round an oak column whose"
                        + " oak stairs face " + facings
                    : "FAIL base=" + base + " shaft=" + shaft + " capital=" + capital + " column=" + column + " stairs=" + facings;
            }, 2));

        // 아치와 성벽은 보는 방향을 따른다: 아치는 가로질러(다리 둘, 아래는 비어 있고, 꼭대기 쐐기돌), 성벽은
        //     앞으로 다섯 칸, 한 칸 걸러 총안.
        CASES.add(new Case("gen.recipe_arch_wall", 199,
            () -> {},
            () -> {
                BlockPos r = regionMin(199);
                recipeFacing = MC.player.getHorizontalFacing().asString();
                GenCommandHelper.sendRecipeCommand("arch", 7, 0, "minecraft:stone_bricks", r.add(6, 0, 6));
                GenCommandHelper.sendRecipeCommand("wall", 5, 0, "minecraft:cobblestone", r.add(6, 0, 6));
            },
            () -> {
                BlockPos c = regionMin(199).add(6, 1, 6);
                net.minecraft.util.math.Direction f = net.minecraft.util.math.Direction.byName(recipeFacing);
                if (f == null) return "FAIL facing " + recipeFacing;
                net.minecraft.util.math.Direction right = f.rotateYClockwise();
                boolean legs = serverHas(c.offset(right, 3), "minecraft:stone_bricks")
                    && serverHas(c.offset(right, -3).up(2), "minecraft:stone_bricks");
                boolean open = serverHas(c.offset(right, 1).up(2), "minecraft:air") && serverHas(c.offset(right, -1), "minecraft:air");
                boolean keystone = serverHas(c.up(6), "minecraft:stone_bricks");
                boolean wall = serverHas(c.offset(f, 4).up(3), "minecraft:cobblestone") && serverHas(c.offset(f, 1), "minecraft:cobblestone");
                boolean merlons = serverHas(c.offset(f, 2).up(4), "minecraft:cobblestone")
                    && serverHas(c.offset(f, 1).up(4), "minecraft:air") && serverHas(c.offset(f, 4).up(4), "minecraft:cobblestone");
                boolean notBehind = serverHas(c.offset(f, -1), "minecraft:air");
                return (legs && open && keystone && wall && merlons && notBehind)
                    ? "PASS facing " + recipeFacing + ": an arch across it on two legs, open underneath, keystone on top; a wall"
                        + " five blocks ahead with merlons on every other block"
                    : "FAIL facing=" + recipeFacing + " legs=" + legs + " open=" + open + " keystone=" + keystone
                        + " wall=" + wall + " merlons=" + merlons + " notBehind=" + notBehind;
            }, 2));
    }
}
