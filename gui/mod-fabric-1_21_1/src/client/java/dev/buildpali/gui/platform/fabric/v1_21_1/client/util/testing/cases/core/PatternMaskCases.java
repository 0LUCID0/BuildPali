package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.core;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessFiles;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessLight;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessUi;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld;

import dev.buildpali.gui.integration.GuiEditorPackets;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.LightType;
import net.minecraft.world.biome.BiomeKeys;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.StairsBlock;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.Direction;
import java.util.List;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessFiles.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessLight.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessUi.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld.*;
import dev.buildpali.core.logic.edit.BlockColors;
import dev.buildpali.core.logic.edit.PlatformBlockInfo;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Function;
import java.util.function.ToDoubleFunction;

/**
 * Editor harness cases: Pattern and mask syntax, FAWE extensions included.
 * <p>Cases are defined here and run in {@link EditorInteractionTestHarness#RUN_ORDER}; order matters (an
 * undo reaches two steps past its own edits, and some cases consume what the one before left).</p>
 * <p>Parts: WorldEdit masks (offset, gmask, surface, biome expressions) · WorldEdit patterns (states, random, tags) ·
 * FAWE commands (lay, recursive, stencil, blob, feature placer) · FAWE masks and patterns (adjacent, angle, cycle,
 * shade, biome) · gmask limiting set
 */
public final class PatternMaskCases {

    private PatternMaskCases() {}

    public static String weBiomeHere = "?";

    /** fawe.target_stencil_pull: the stepper's tick; gold the stencil laid {white side, black side}. */
    public static int faweStep = 0;
    public static int[] faweStencil = new int[2];
    /** fawe.blob_surface_command: the blob's size. */
    public static int faweBlob = 0;

    /** fawe.lay_recursive_placer_air: lay's check and the recursive brush's. */
    public static boolean faweLay = false, faweRecursive = false;

    /** pattern.biome_pattern_hotbar_mask: a block not in the hotbar, and the biomes at each stage. */
    public static String patBiomeOther = "sponge";
    public static String patBiomeBefore = "?/?";
    public static String patBiomeAfter = "?";
    public static String patBiomeUndone = "?";

    /** pattern.seed_repeats: the 8x8 floor's block ids after the first seed=7 run, x then z. */
    public static String[] seedFirstRun = new String[0];

    private static String[] seedFloor(BlockPos r) {
        return onServer(server -> {
            String[] ids = new String[64];
            for (int x = 0; x < 8; x++) {
                for (int z = 0; z < 8; z++) {
                    ids[x * 8 + z] = Registries.BLOCK.getId(
                        server.getOverworld().getBlockState(r.add(1 + x, 1, 1 + z)).getBlock()).getPath();
                }
            }
            return ids;
        }, new String[0]);
    }

    private static void seedRun(BlockPos r) {
        runCommand("edit set weight(50,stone),weight(50,dirt) seed=7");
        runCommand("edit replace chance(percent(50)) glass seed=7");
    }

    /** mask.tags_in_edit_and_palette: the block of one cell, as the server has it. */
    private static String tagCell(int x, int y, int z) {
        return onServer(server -> Registries.BLOCK.getId(
            server.getOverworld().getBlockState(regionMin(472).add(x, y, z)).getBlock()).getPath(), "?");
    }

    /** mask.tags_in_edit_and_palette: the blocks of one layer, all of them or those whose name ends with {@code end}. */
    private static int picture(int y, String end) {
        return onServer(server -> {
            int n = 0;
            for (BlockPos p : BlockPos.iterate(regionMin(472).add(0, y, 0), regionMin(472).add(REGION - 1, y, REGION - 1))) {
                String id = Registries.BLOCK.getId(server.getOverworld().getBlockState(p).getBlock()).getPath();
                if (!id.equals("air") && (end == null || id.endsWith(end))) n++;
            }
            return n;
        }, -1);
    }

    /** mask.brightness_rooms: the block light of one cell, as the server has it. */
    private static int roomLight(int x, int y, int z) {
        return onServer(server -> server.getOverworld().getLightLevel(LightType.BLOCK, regionMin(470).add(x, y, z)), -1);
    }

    /** mask.brightness_rooms: glowstone between two columns of the rooms. */
    private static int lamps(int fromX, int toX) {
        return onServer(server -> {
            int n = 0;
            for (BlockPos p : BlockPos.iterate(regionMin(470).add(fromX, 2, 2), regionMin(470).add(toX, 5, 6))) {
                if (server.getOverworld().getBlockState(p).isOf(Blocks.GLOWSTONE)) n++;
            }
            return n;
        }, -1);
    }

    public static void add(List<Case> CASES) {
        // seed= — 같은 시드로 다시 하면 무작위 패턴(weight)과 chance 마스크가 같은 칸에 같은 블록을 낸다(위치 시드 결정성).
        //     8x8 바닥을 seed=7 로 칠하고 chance(percent(50)) 로 반을 유리로 바꾼 뒤, 비우고 똑같이 다시 해 칸마다 비교한다.
        CASES.add(new Case("pattern.seed_repeats", 377,
            () -> runCommand("mask set none"),
            () -> {
                BlockPos r = regionMin(377);
                runCommand("selection pos1 " + xyz(r.add(1, 1, 1)).replace(',', ' '));
                runCommand("selection pos2 " + xyz(r.add(8, 1, 8)).replace(',', ' '));
                seedRun(r);
            },
            () -> {
                BlockPos r = regionMin(377);
                seedFirstRun = seedFloor(r);
                runCommand("edit set air");
                seedRun(r);
            },
            // the first run has ended when its last edit, the glass, is in: a first edit after start-up takes seconds
            () -> java.util.Arrays.asList(seedFloor(regionMin(377))).contains("glass"),
            () -> {
                String[] second = seedFloor(regionMin(377));
                java.util.Map<String, Integer> kinds = new java.util.TreeMap<>();
                for (String id : second) kinds.merge(id, 1, Integer::sum);
                boolean same = seedFirstRun.length == 64 && java.util.Arrays.equals(seedFirstRun, second);
                boolean mixed = kinds.getOrDefault("stone", 0) > 0 && kinds.getOrDefault("dirt", 0) > 0
                    && kinds.getOrDefault("glass", 0) > 0;
                return same && mixed
                    ? "PASS seed=7 twice: the same block in every one of 64 cells " + kinds
                    : "FAIL same=" + same + " mixed=" + mixed + " second run " + kinds;
            }, 5));

        // brightness(): two closed rooms, one with a lamp. Lamps go where it was dark before the edit, so the edit's own
        // light must neither stop it halfway through the dark room nor let it into the lit one.
        CASES.add(new Case("mask.brightness_rooms", 470,
            () -> {
                BlockPos r = regionMin(470);
                runCommand("mask set none");
                runCommand("edit set stone box=" + xyz(r.add(1, 1, 1)) + ".." + xyz(r.add(11, 6, 7)));
                runCommand("edit set air box=" + xyz(r.add(2, 2, 2)) + ".." + xyz(r.add(5, 5, 6)));
                runCommand("edit set air box=" + xyz(r.add(7, 2, 2)) + ".." + xyz(r.add(10, 5, 6)));
                runCommand("edit set glowstone box=" + xyz(r.add(4, 2, 4)) + ".." + xyz(r.add(4, 2, 4)));
            },
            () -> {
                BlockPos r = regionMin(470);
                runCommand("selection pos1 " + xyz(r.add(1, 1, 1)).replace(',', ' '));
                runCommand("selection pos2 " + xyz(r.add(11, 6, 7)).replace(',', ' '));
            },
            () -> runCommand("edit replace air()&brightness(0..0) glowstone"),
            // the light of the setup has arrived: the far corner of the lit room is lit, the other room is not
            () -> roomLight(2, 5, 2) > 0 && roomLight(7, 2, 2) == 0,
            () -> {
                int lit = lamps(2, 5), dark = lamps(7, 10);
                return lit == 1 && dark == 80
                    ? "PASS 80 lamps in the dark room, only its own in the lit one"
                    : "FAIL lamps: lit room " + lit + " (1), dark room " + dark + " (80)";
            }, 5));

        // Tags as masks, in an edit and in palette=: four rows of log, wool, planks, stone, one mask each. A tag the game
        // does not have is refused by name in both places, and so is a palette that asks about a place.
        CASES.add(new Case("mask.tags_in_edit_and_palette", 472,
            () -> {
                HarnessFiles.writeBetweenPng();
                BlockPos r = regionMin(472);
                teleportLooking(r.add(5, 12, 0), -90f, 0f);   // a picture runs ahead and to your right: facing east, both stay inside the region
                runCommand("mask set none");
                String[] row = {"oak_log", "white_wool", "oak_planks", "stone"};
                for (int x = 0; x < 4; x++) {
                    runCommand("edit set " + row[x] + " box=" + xyz(r.add(1 + x, 1, 1)) + ".." + xyz(r.add(1 + x, 1, 4)));
                }
            },
            () -> {
                chatMark = CHAT.size();
                BlockPos r = regionMin(472);
                String[] masks = {"#logs", "#minecraft:logs", "#wool|#planks", "#no_such_tag"};
                for (int z = 0; z < 4; z++) {
                    runCommand("edit replace " + masks[z] + " gold_block box=" + xyz(r.add(1, 1, 1 + z)) + ".." + xyz(r.add(4, 1, 1 + z)));
                }
                String[] palettes = {"#no_such_tag", "stone|surface()", "#wool|#planks"};   // the one that paints comes last
                for (int i = 0; i < 3; i++) {
                    runCommand("generate image bp_test_between palette=" + palettes[i] + " at=" + xyz(r.add(2, 3 + 3 * i, 2)));
                }
            },
            () -> { },
            () -> picture(9, null) > 0,
            () -> {
                StringBuilder rows = new StringBuilder();
                for (int z = 1; z <= 4; z++) {
                    for (int x = 1; x <= 4; x++) rows.append(tagCell(x, 1, z).equals("gold_block") ? 'g' : '.');
                    rows.append(' ');
                }
                int noTag = 0;
                boolean place;
                synchronized (CHAT) {
                    for (String line : CHAT.subList(Math.min(chatMark, CHAT.size()), CHAT.size())) {
                        if (line.contains("tag: #no_such_tag") || line.contains("태그: #no_such_tag")) noTag++;
                    }
                    place = chatSince(chatMark, "'stone|surface()'");
                }
                int painted = picture(9, null), fromTags = picture(9, "_wool") + picture(9, "_planks");
                int refused = picture(3, null) + picture(6, null);
                return rows.toString().equals("g... g... .gg. .... ") && noTag == 2 && place && refused == 0
                    && painted == 64 && fromTags == 64
                    ? "PASS each tag's blocks only; the unknown tag and the mask about a place are refused with the reason"
                    : "FAIL rows " + rows + "(g... g... .gg. ....), unknown tag told " + noTag + " (2), place told " + place
                        + ", refused pictures placed " + refused + ", painted " + painted + " from the tags " + fromTags + " (64)";
            }, 8));

        // WorldEdit 마스크 문법 — above(stone) 은 "돌 위의 블록". 예전엔 블록 이름 ">stone" 으로 읽혀
        //     아무것도 안 맞았다(gmask 로 걸면 set 이 아무 일도 안 함). 돌 위 세 칸만 금이 돼야 한다.
        CASES.add(new Case("mask.we_offset_gmask", 120,
            () -> {
                BlockPos r = regionMin(120);
                GuiEditorPackets.selectPos(1, r.add(1, 1, 1));
                GuiEditorPackets.selectPos(2, r.add(3, 1, 1));
                GuiEditorPackets.op("set", "stone");
                GuiEditorPackets.selectPos(1, r.add(5, 1, 1));
                GuiEditorPackets.selectPos(2, r.add(7, 1, 1));
                GuiEditorPackets.op("set", "dirt");
            },
            () -> {
                BlockPos r = regionMin(120);
                runCommand("mask set above(stone)");
                runCommand("selection pos1 " + xyz(r.add(1, 2, 1)).replace(',', ' '));
                runCommand("selection pos2 " + xyz(r.add(7, 2, 1)).replace(',', ' '));
                runCommand("edit set gold_block");
                runCommand("mask set none");
            },
            () -> {},
            () -> serverHas(regionMin(120).add(1, 2, 1), "minecraft:gold_block"),
            () -> {
                BlockPos r = regionMin(120);
                int goldAboveStone = 0, goldElsewhere = 0;
                for (int x = 1; x <= 7; x++) {
                    boolean gold = serverHas(r.add(x, 2, 1), "minecraft:gold_block");
                    if (x <= 3 && gold) goldAboveStone++;
                    if (x > 3 && gold) goldElsewhere++;
                }
                return (goldAboveStone == 3 && goldElsewhere == 0)
                    ? "PASS mask above(stone): set turned exactly the 3 cells above stone gold (none above dirt)"
                    : "FAIL gold above stone " + goldAboveStone + "/3, elsewhere " + goldElsewhere + " (0/3 = above(stone) not applied)";
            }, 3));

        // & = AND, 그리고 surface() 가 실제로 월드를 본다. "surface()&stone" 을 전역 마스크로 걸고
        //     3×3×3 돌 정육면체에 금을 set 하면 겉 26칸만 금, 가운데는 돌. 예전엔 이 마스크가 오류라
        //     gmask 없이 27칸 전부가 금이 됐고, surface 는 월드에 안 묶여 늘 통과였다.
        CASES.add(new Case("mask.we_space_and_surface", 121,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(121).add(2, 1, 2));
                GuiEditorPackets.selectPos(2, regionMin(121).add(4, 3, 4));
                GuiEditorPackets.op("set", "stone");
            },
            () -> {
                BlockPos r = regionMin(121);
                runCommand("mask set surface()&stone");
                runCommand("selection pos1 " + xyz(r.add(2, 1, 2)).replace(',', ' '));
                runCommand("selection pos2 " + xyz(r.add(4, 3, 4)).replace(',', ' '));
                runCommand("edit set gold_block");
                runCommand("mask set none");
            },
            () -> {},
            () -> serverHas(regionMin(121).add(2, 1, 2), "minecraft:gold_block"),
            () -> {
                BlockPos r = regionMin(121);
                int gold = 0;
                for (int x = 2; x <= 4; x++) for (int y = 1; y <= 3; y++) for (int z = 2; z <= 4; z++) {
                    if (serverHas(r.add(x, y, z), "minecraft:gold_block")) gold++;
                }
                boolean coreStone = serverHas(r.add(3, 2, 3), "minecraft:stone");
                return (gold == 26 && coreStone)
                    ? "PASS mask 'surface()&stone': the 26 outer blocks turned gold, the enclosed centre stayed stone"
                    : "FAIL gold=" + gold + "/26 centreStone=" + coreStone + " (27 = the mask was ignored)";
            }, 2));

        // WorldEdit 패턴 — ^[facing=north] 는 방향만 바꾸고(종류·위아래 그대로, 공기 칸은 건드리지 않음),
        //     *oak_log 는 축이 제각각인 참나무 원목, ##wool 은 양털 태그에서 아무 양털. 예전엔 셋 다
        //     "Block not found" 였다.
        CASES.add(new Case("pattern.we_state_random_tag", 122,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(122).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(122).add(1, 1, 1));
                GuiEditorPackets.op("set", "spruce_stairs[facing=east,half=top]");
            },
            () -> {
                BlockPos r = regionMin(122);
                runCommand("selection pos1 " + xyz(r.add(1, 1, 1)).replace(',', ' '));
                runCommand("selection pos2 " + xyz(r.add(3, 1, 1)).replace(',', ' '));
                runCommand("edit set keep([facing=north])");
                runCommand("selection pos1 " + xyz(r.add(1, 3, 1)).replace(',', ' '));
                runCommand("selection pos2 " + xyz(r.add(10, 3, 3)).replace(',', ' '));
                runCommand("edit set anystate(oak_log)");
                runCommand("selection pos1 " + xyz(r.add(1, 5, 1)).replace(',', ' '));
                runCommand("selection pos2 " + xyz(r.add(10, 5, 1)).replace(',', ' '));
                runCommand("edit set #wool");
            },
            () -> {},
            () -> onServer(sv -> Registries.BLOCK.getId(sv.getOverworld()
                .getBlockState(regionMin(122).add(10, 5, 1)).getBlock()).getPath().endsWith("_wool"), false),
            () -> {
                BlockPos r = regionMin(122);
                String stair = onServer(sv -> {
                    var st = sv.getOverworld().getBlockState(r.add(1, 1, 1));
                    return Registries.BLOCK.getId(st.getBlock()).getPath()
                        + (st.contains(Properties.HORIZONTAL_FACING)
                            ? "/" + st.get(Properties.HORIZONTAL_FACING).asString()
                              + "/" + st.get(Properties.BLOCK_HALF).asString() : "");
                }, "?");
                boolean airKept = onServer(sv -> sv.getOverworld().getBlockState(r.add(2, 1, 1)).isAir()
                    && sv.getOverworld().getBlockState(r.add(3, 1, 1)).isAir(), false);
                Set<String> axes = new HashSet<>();
                int logs = onServer(sv -> {
                    int n = 0;
                    for (int x = 1; x <= 10; x++) for (int z = 1; z <= 3; z++) {
                        var st = sv.getOverworld().getBlockState(r.add(x, 3, z));
                        if (st.isOf(Blocks.OAK_LOG)) {
                            n++;
                            axes.add(st.get(Properties.AXIS).asString());
                        }
                    }
                    return n;
                }, -1);
                Set<String> wools = new HashSet<>();
                int wool = onServer(sv -> {
                    int n = 0;
                    for (int x = 1; x <= 10; x++) {
                        var st = sv.getOverworld().getBlockState(r.add(x, 5, 1));
                        if (st.isIn(BlockTags.WOOL)) {
                            n++;
                            wools.add(Registries.BLOCK.getId(st.getBlock()).getPath());
                        }
                    }
                    return n;
                }, -1);
                boolean ok = "spruce_stairs/north/top".equals(stair) && airKept && logs == 30 && axes.size() >= 2
                    && wool == 10 && wools.size() >= 2;
                return ok
                    ? "PASS ^[facing=north] turned the stair north (still spruce, still top) and left air alone;"
                        + " *oak_log gave axes " + axes + "; ##wool gave " + wools.size() + " kinds of wool"
                    : "FAIL stair=" + stair + " airKept=" + airKept + " logs=" + logs + "/30 axes=" + axes
                        + " wool=" + wool + "/10 kinds=" + wools.size();
            }, 4));

        // 바이옴 · 수식 · 블록 상태 마스크 — $<여기 바이옴> 은 맞고 다른 바이옴은 안 맞고, =y>N 은 그 높이
        //     위만, oak_stairs[facing=north] 는 북쪽 계단만. 예전엔 셋 다 블록 이름으로 읽혀 아무것도 안 맞았다.
        CASES.add(new Case("mask.we_biome_expr_state", 123,
            () -> {
                BlockPos r = regionMin(123);
                GuiEditorPackets.selectPos(1, r.add(7, 1, 1));
                GuiEditorPackets.selectPos(2, r.add(7, 1, 1));
                GuiEditorPackets.op("set", "oak_stairs[facing=north,half=bottom]");
                GuiEditorPackets.selectPos(1, r.add(8, 1, 1));
                GuiEditorPackets.selectPos(2, r.add(8, 1, 1));
                GuiEditorPackets.op("set", "oak_stairs[facing=south,half=bottom]");
            },
            () -> {
                BlockPos r = regionMin(123);
                String here = onServer(sv -> sv.getOverworld().getBiome(r.add(1, 1, 1)).getKey()
                    .map(k -> k.getValue().toString()).orElse("minecraft:plains"), "minecraft:plains");
                String other = "minecraft:the_void".equals(here) ? "minecraft:desert" : "minecraft:the_void";
                weBiomeHere = here;
                runCommand("mask set biome(" + here + ")");
                runCommand("selection pos1 " + xyz(r.add(1, 1, 1)).replace(',', ' '));
                runCommand("selection pos2 " + xyz(r.add(3, 1, 1)).replace(',', ' '));
                runCommand("edit set gold_block");
                runCommand("mask set biome(" + other + ")");
                runCommand("selection pos1 " + xyz(r.add(1, 2, 1)).replace(',', ' '));
                runCommand("selection pos2 " + xyz(r.add(3, 2, 1)).replace(',', ' '));
                runCommand("edit set gold_block");
                runCommand("mask set expr(y>" + (r.getY() + 1) + ")");
                runCommand("selection pos1 " + xyz(r.add(5, 1, 1)).replace(',', ' '));
                runCommand("selection pos2 " + xyz(r.add(5, 3, 1)).replace(',', ' '));
                runCommand("edit set gold_block");
                runCommand("mask set none");
                runCommand("selection pos1 " + xyz(r.add(7, 1, 1)).replace(',', ' '));
                runCommand("selection pos2 " + xyz(r.add(8, 1, 1)).replace(',', ' '));
                runCommand("edit replace oak_stairs[facing=north] gold_block");
            },
            () -> {},
            () -> serverHas(regionMin(123).add(7, 1, 1), "minecraft:gold_block"),
            () -> {
                BlockPos r = regionMin(123);
                int biomeGold = 0, otherGold = 0;
                for (int x = 1; x <= 3; x++) {
                    if (serverHas(r.add(x, 1, 1), "minecraft:gold_block")) biomeGold++;
                    if (serverHas(r.add(x, 2, 1), "minecraft:gold_block")) otherGold++;
                }
                boolean exprLow = !serverHas(r.add(5, 1, 1), "minecraft:gold_block");
                boolean exprHigh = serverHas(r.add(5, 2, 1), "minecraft:gold_block") && serverHas(r.add(5, 3, 1), "minecraft:gold_block");
                boolean northGold = serverHas(r.add(7, 1, 1), "minecraft:gold_block");
                boolean southKept = serverHas(r.add(8, 1, 1), "minecraft:oak_stairs");
                boolean ok = biomeGold == 3 && otherGold == 0 && exprLow && exprHigh && northGold && southKept;
                return ok
                    ? "PASS $" + weBiomeHere + " matched here and another biome didn't; expr(y>N) kept the low cell;"
                        + " oak_stairs[facing=north] replaced only the north stair"
                    : "FAIL biome here=" + weBiomeHere + " gold " + biomeGold + "/3, other biome gold " + otherGold
                        + "; expr low untouched=" + exprLow + " high gold=" + exprHigh
                        + "; north->gold=" + northGold + " south kept=" + southKept;
            }, 5));

        // FastAsyncWorldEdit 의 //lay 와 recursive 브러시 — 3층 돌 덩어리에 edit surface grass_block 은 맨 윗층만 풀로;
        //     recursive 브러시(금)는 이어진 돌 32개를 전부 금으로 바꾸고, 붙어 있는 흙 한 칸은 그대로 둔다.
        CASES.add(new Case("fawe.lay_and_recursive", 146,
            () -> {
                BlockPos r = regionMin(146);
                GuiEditorPackets.selectPos(1, r.add(1, 1, 1));
                GuiEditorPackets.selectPos(2, r.add(4, 3, 4));
                GuiEditorPackets.op("set", "stone");
                GuiEditorPackets.selectPos(1, r.add(5, 1, 1));
                GuiEditorPackets.selectPos(2, r.add(5, 1, 1));
                GuiEditorPackets.op("set", "dirt");
            },
            () -> {
                BlockPos r = regionMin(146);
                runCommand("selection pos1 " + xyz(r.add(1, 1, 1)).replace(',', ' '));
                runCommand("selection pos2 " + xyz(r.add(4, 3, 4)).replace(',', ' '));
                runCommand("edit surface grass_block");
            },
            () -> {
                BlockPos r = regionMin(146);
                faweLay = serverHas(r.add(2, 3, 2), "minecraft:grass_block") && serverHas(r.add(2, 2, 2), "minecraft:stone");
                GuiEditorPackets.configureBrush("recursive", "gold_block", 6, 1, "");
                GuiEditorPackets.applyBrush(r.add(4, 1, 1), "");
            },
            // what the brush needs in place: the lay done, the dirt beside the block, nothing still running.
            // (It used to wait for the brush's own gold, which cannot be there yet, so it just timed out.)
            () -> {
                BlockPos r = regionMin(146);
                return bpJobs() == 0 && serverHas(r.add(2, 3, 2), "minecraft:grass_block")
                    && serverHas(r.add(2, 2, 2), "minecraft:stone") && serverHas(r.add(5, 1, 1), "minecraft:dirt");
            },
            () -> {
                BlockPos r = regionMin(146);
                int stoneLeft = countOf(MC, 146, "minecraft:stone");
                boolean dirtKept = serverHas(r.add(5, 1, 1), "minecraft:dirt");
                faweRecursive = stoneLeft == 0 && dirtKept;
                return (faweLay && faweRecursive)
                    ? "PASS lay turned just the top layer to grass; the recursive brush turned all 32 connected stone gold and left the dirt"
                    : "FAIL lay " + faweLay + ", recursive (stone left " + stoneLeft + ", dirt kept " + dirtKept + ")";
            }, 3));

        // FastAsyncWorldEdit 의 //target face·stencil·pull 브러시 — tool target face 뒤 돌 윗면을 우클릭한 금 구 브러시는
        //     돌이 아니라 그 위 칸을 가운데로 칠해 돌이 남는다. stencil(흰 쪽만, -w) 은 동쪽 반의 바닥만 칠하고, pull 은
        //     플레이어 쪽으로 블록을 한 칸 끌어온다.
        CASES.add(new Case("fawe.target_stencil_pull", 151,
            () -> {
                writeGradientPng();
                faweStep = 0;
                faweStencil = new int[2];
                BlockPos r = regionMin(151);
                GuiEditorPackets.selectPos(1, r.add(1, 1, 1));
                GuiEditorPackets.selectPos(2, r.add(9, 1, 9));
                GuiEditorPackets.op("set", "stone");
            },
            () -> {
                runRaw("item replace entity @s weapon.mainhand with minecraft:stick");
                runCommand("tool brush stencil gold_block bp_test_grad 4 onlywhite=true");
                teleportLooking(regionMin(151).add(5, 3, 5), 0f, 90f);
            },
            () -> {},
            () -> {
                BlockPos r = regionMin(151);
                if (faweStep == 0 && !(playerNear(r.add(5, 1, 5), 4.5) && MC.player.getMainHandStack().isOf(Items.STICK))) return false;
                switch (faweStep++) {
                    case 0 -> rightClickBlock(r.add(5, 1, 5));                                        // stencil on the floor
                    case 12 -> {
                        for (int x = 1; x <= 9; x++) for (int z = 1; z <= 9; z++)
                            if (serverHas(r.add(x, 1, z), "minecraft:gold_block")) faweStencil[x >= 4 ? 0 : 1]++;
                        runCommand("tool brush sphere diamond_block 1");
                        runCommand("tool target face");
                    }
                    case 24 -> rightClickBlock(r.add(3, 1, 6));                                        // lands on the cell above
                    case 36 -> { runCommand("tool target block"); runCommand("tool brush pull 2"); }
                    case 48 -> rightClickBlock(r.add(7, 1, 6));                                        // pulled toward the player
                    default -> {}
                }
                return faweStep > 60;
            },
            () -> {
                BlockPos r = regionMin(151);
                boolean faceHit = serverHas(r.add(3, 3, 6), "minecraft:diamond_block") && serverHas(r.add(3, 0, 6), "minecraft:air");
                boolean pulled = !serverHas(r.add(7, 2, 6), "minecraft:air") && serverHas(r.add(7, 1, 6), "minecraft:air");
                runCommand("tool unbind");
                runRaw("item replace entity @s weapon.mainhand with minecraft:air");
                return (faweStencil[0] > 0 && faweStencil[1] == 0 && faceHit && pulled)
                    ? "PASS stencil -w gilded only the white side (" + faweStencil[0] + " blocks, none west); target face centred the sphere above the clicked stone; pull lifted the floor a step toward the player"
                    : "FAIL stencil east " + faweStencil[0] + " west " + faweStencil[1] + ", target face " + faceHit + ", pull " + pulled;
            }, 4));

        // FastAsyncWorldEdit 의 마스크 — angle(): 45도 계단(기둥 5개, 폭 3)에 replace angle(40..50) 금이면 가운데 줄
        //     안쪽 기둥 3개(9블록)만 금(가장자리는 옆이 비어 가파르다). touching(gold_block): 금이 가운데인 돌 3×3 판에
        //     replace 하면 옆 4칸만 다이아(모서리는 대각선이라 그대로). axis(y): 구 브러시에 마스크를 걸면 클릭한 층만(원판).
        CASES.add(new Case("mask.fawe_adjacent_angle_yaxis", 178,
            () -> { },
            () -> {
                BlockPos r = regionMin(178);
                for (int x = 1; x <= 5; x++) {
                    runCommand("selection pos1 " + (r.getX() + x) + " " + (r.getY() + 1) + " " + (r.getZ() + 1));
                    runCommand("selection pos2 " + (r.getX() + x) + " " + (r.getY() + x) + " " + (r.getZ() + 3));
                    runCommand("edit set stone");
                }
                runCommand("selection pos1 " + (r.getX() + 8) + " " + (r.getY() + 1) + " " + (r.getZ() + 8));
                runCommand("selection pos2 " + (r.getX() + 10) + " " + (r.getY() + 1) + " " + (r.getZ() + 10));
                runCommand("edit set stone");
                setOne(r.add(9, 1, 9), "gold_block");
                setOne(r.add(8, 6, 4), "stone");
                extraStep = 0;
            },
            () -> { },
            () -> {
                BlockPos r = regionMin(178);
                int step = extraStep++;
                if (step == 0) {
                    if (!(serverHas(r.add(5, 5, 3), "minecraft:stone") && serverHas(r.add(9, 1, 9), "minecraft:gold_block")
                            && serverHas(r.add(8, 6, 4), "minecraft:stone"))) {
                        extraStep = 0;
                        return false;
                    }
                    runCommand("selection pos1 " + (r.getX() + 1) + " " + (r.getY() + 1) + " " + (r.getZ() + 1));
                    runCommand("selection pos2 " + (r.getX() + 5) + " " + (r.getY() + 5) + " " + (r.getZ() + 3));
                    runCommand("edit replace angle(40..50) gold_block");
                    runCommand("selection pos1 " + (r.getX() + 8) + " " + (r.getY() + 1) + " " + (r.getZ() + 8));
                    runCommand("selection pos2 " + (r.getX() + 10) + " " + (r.getY() + 1) + " " + (r.getZ() + 10));
                    runCommand("edit replace touching(gold_block) diamond_block");
                    runRaw("item replace entity @s weapon.mainhand with minecraft:stick");
                    runCommand("tool brush sphere gold_block 2");
                    runCommand("tool mask axis(y)");
                    teleportLooking(r.add(8, 10, 4), 0f, 90f);
                }
                if (step == 12) rightClickBlock(r.add(8, 6, 4));
                return step > 40;
            },
            () -> {
                BlockPos r = regionMin(178);
                int rampGold = onServer(sv -> {
                    int n = 0;
                    for (int x = 1; x <= 5; x++)
                        for (int y = 1; y <= 5; y++)
                            for (int z = 1; z <= 3; z++)
                                if (sv.getOverworld().getBlockState(r.add(x, y, z)).isOf(Blocks.GOLD_BLOCK)) n++;
                    return n;
                }, -1);
                boolean rampRight = rampGold == 9 && serverHas(r.add(3, 3, 2), "minecraft:gold_block")
                    && serverHas(r.add(3, 3, 1), "minecraft:stone") && serverHas(r.add(1, 1, 2), "minecraft:stone")
                    && serverHas(r.add(5, 5, 2), "minecraft:stone");
                boolean adjacent = serverHas(r.add(8, 1, 9), "minecraft:diamond_block") && serverHas(r.add(10, 1, 9), "minecraft:diamond_block")
                    && serverHas(r.add(9, 1, 8), "minecraft:diamond_block") && serverHas(r.add(9, 1, 10), "minecraft:diamond_block")
                    && serverHas(r.add(8, 1, 8), "minecraft:stone") && serverHas(r.add(10, 1, 10), "minecraft:stone")
                    && serverHas(r.add(9, 1, 9), "minecraft:gold_block");
                boolean disc = serverHas(r.add(10, 6, 4), "minecraft:gold_block") && serverHas(r.add(8, 6, 6), "minecraft:gold_block")
                    && serverHas(r.add(8, 7, 4), "minecraft:air") && serverHas(r.add(8, 5, 4), "minecraft:air");
                runCommand("tool unbind");
                runRaw("item replace entity @s weapon.mainhand with minecraft:air");
                extraStep = 0;
                return (rampRight && adjacent && disc)
                    ? "PASS angle(40..50) turned the 9 blocks of the ramp's 45-degree middle gold; touching(gold_block) the 4 side cells"
                        + " (not the corners) diamond; axis(y) kept the sphere brush to the clicked layer"
                    : "FAIL angle ramp gold " + rampGold + "/9 right " + rampRight + ", touching " + adjacent + ", axis(y) disc " + disc;
            }, 11));

        // FastAsyncWorldEdit 의 패턴 — #linear2d 로 x+z 짝홀 줄무늬(금/다이아)를 칠하고 #mask 로 금→에메랄드, 다이아→청금석.
        //     동쪽 참나무 계단 줄 위에 #offset[#existing][0][-1][0] 이면 계단이 상태째 복사되고, 아래 줄에
        //     #typeswap[oak][spruce] 면 가문비 계단(동쪽 그대로). 핫바에 금·다이아를 두고 #hotbar 면 그 둘만.
        CASES.add(new Case("pattern.fawe_cycle_offset_typeswap", 179,
            () -> { },
            () -> {
                BlockPos r = regionMin(179);
                runRaw("item replace entity @s hotbar.0 with minecraft:gold_block");
                runRaw("item replace entity @s hotbar.1 with minecraft:diamond_block");
                runCommand("selection pos1 " + (r.getX() + 1) + " " + (r.getY() + 1) + " " + (r.getZ() + 1));
                runCommand("selection pos2 " + (r.getX() + 6) + " " + (r.getY() + 1) + " " + (r.getZ() + 1));
                runCommand("edit set cycle2d(gold_block,diamond_block)");
                runCommand("edit set if(gold_block,emerald_block,lapis_block)");
                runCommand("selection pos1 " + (r.getX() + 1) + " " + (r.getY() + 3) + " " + (r.getZ() + 5));
                runCommand("selection pos2 " + (r.getX() + 4) + " " + (r.getY() + 3) + " " + (r.getZ() + 5));
                runCommand("edit set oak_stairs[facing=east]");
                runCommand("selection pos1 " + (r.getX() + 1) + " " + (r.getY() + 4) + " " + (r.getZ() + 5));
                runCommand("selection pos2 " + (r.getX() + 4) + " " + (r.getY() + 4) + " " + (r.getZ() + 5));
                runCommand("edit set offset(0,-1,0,existing())");
                runCommand("selection pos1 " + (r.getX() + 1) + " " + (r.getY() + 3) + " " + (r.getZ() + 5));
                runCommand("selection pos2 " + (r.getX() + 4) + " " + (r.getY() + 3) + " " + (r.getZ() + 5));
                runCommand("edit set typeswap(oak,spruce)");
                runCommand("selection pos1 " + (r.getX() + 8) + " " + (r.getY() + 1) + " " + (r.getZ() + 8));
                runCommand("selection pos2 " + (r.getX() + 10) + " " + (r.getY() + 1) + " " + (r.getZ() + 10));
                runCommand("edit set hotbar()");
                extraStep = 0;
            },
            () -> { },
            () -> {
                BlockPos r = regionMin(179);
                // the last job's block, then a moment for the rest
                if (extraStep == 0 && serverHas(r.add(10, 1, 10), "minecraft:air")) return false;
                return ++extraStep > 10;
            },
            () -> {
                BlockPos r = regionMin(179);
                int stripesRight = onServer(sv -> {
                    int n = 0;
                    for (int x = 1; x <= 6; x++) {
                        BlockPos p = r.add(x, 1, 1);
                        boolean even = Math.floorMod(p.getX() + p.getZ(), 2) == 0;
                        var bs = sv.getOverworld().getBlockState(p);
                        if (bs.isOf(even ? Blocks.EMERALD_BLOCK : Blocks.LAPIS_BLOCK)) n++;
                    }
                    return n;
                }, -1);
                String stairs = onServer(sv -> {
                    StringBuilder sb = new StringBuilder();
                    for (int x = 1; x <= 4; x++) {
                        var low = sv.getOverworld().getBlockState(r.add(x, 3, 5));
                        var high = sv.getOverworld().getBlockState(r.add(x, 4, 5));
                        boolean lowOk = low.isOf(Blocks.SPRUCE_STAIRS)
                            && low.get(StairsBlock.FACING) == Direction.EAST;
                        boolean highOk = high.isOf(Blocks.OAK_STAIRS)
                            && high.get(StairsBlock.FACING) == Direction.EAST;
                        sb.append(lowOk ? 'S' : '.').append(highOk ? 'O' : '.');
                    }
                    return sb.toString();
                }, "?");
                // the player's hotbar holds whatever earlier runs left too: every cell must be one of its blocks
                String hotbarCells = onServer(sv -> {
                    var sp = sv.getPlayerManager().getPlayer(MC.player.getUuid());
                    Set<Block> held = new HashSet<>();
                    for (int s = 0; sp != null && s < 9; s++) {
                        if (sp.getInventory().getStack(s).getItem() instanceof BlockItem bi) held.add(bi.getBlock());
                    }
                    if (!held.contains(Blocks.GOLD_BLOCK) || !held.contains(Blocks.DIAMOND_BLOCK)) {
                        return "hotbar lacks gold/diamond";
                    }
                    int n = 0;
                    for (int x = 8; x <= 10; x++)
                        for (int z = 8; z <= 10; z++)
                            if (held.contains(sv.getOverworld().getBlockState(r.add(x, 1, z)).getBlock())) n++;
                    return n + "/9 of " + held.size() + " hotbar blocks";
                }, "?");
                int hotbar = hotbarCells.startsWith("9/9") ? 9 : 0;
                runRaw("item replace entity @s hotbar.0 with minecraft:air");
                runRaw("item replace entity @s hotbar.1 with minecraft:air");
                extraStep = 0;
                boolean ok = stripesRight == 6 && stairs.equals("SOSOSOSO") && hotbar == 9;
                return (ok ? "PASS " : "FAIL ") + "#linear2d + #mask stripes right " + stripesRight + "/6; stairs (S spruce below, O oak"
                    + " copied above, all east) " + stairs + "; #hotbar cells from the hotbar " + hotbarCells;
            }, 6));

        // FastAsyncWorldEdit 의 색 패턴·바이옴 패턴·반경 마스크 — 돌 판의 한 줄에 #darken 이면 텍스처 색(윗면)이 돌보다 어두운 블록,
        //     다른 줄에 #lighten 이면 밝은 블록(가운데 줄은 돌 그대로). edit set $desert 면 블록은 그대로 바이옴만 사막.
        //     구 브러시에 마스크 radius(2..3) 이면 껍질만: 클릭한 블록과 바로 옆은 그대로, 2~3칸 떨어진 곳만 금.
        // the other hand's block, and the first corner's with its states; fullcube() leaves stairs out
        CASES.add(new Case("pattern.offhand_and_pos1", 432,
            () -> { },
            () -> {
                BlockPos r = regionMin(432);
                runRaw("item replace entity @s weapon.offhand with minecraft:gold_block");
                setOne(r.add(1, 1, 1), "oak_stairs[facing=east,half=top]");
                select(r.add(1, 1, 3), r.add(3, 1, 3));
                runCommand("edit set offhand()");
                select(r.add(1, 1, 1), r.add(1, 1, 2));
                runCommand("edit set pos1([facing=west])");
                select(r.add(1, 1, 2), r.add(1, 1, 3));
                runCommand("edit set diamond_block mask=fullcube()");
                extraStep = 0;
            },
            () -> { },
            () -> extraStep++ > 20 && bpJobs() == 0,
            () -> {
                BlockPos r = regionMin(432);
                runRaw("item replace entity @s weapon.offhand with minecraft:air");
                String got = onServer(sv -> {
                    var w = sv.getOverworld();
                    return w.getBlockState(r.add(1, 1, 2)) + " " + w.getBlockState(r.add(1, 1, 3)) + " " + w.getBlockState(r.add(2, 1, 3));
                }, "");
                boolean ok = got.startsWith("Block{minecraft:oak_stairs}") && got.contains("facing=west") && got.contains("half=top")
                    && got.endsWith("Block{minecraft:diamond_block} Block{minecraft:gold_block}");
                return (ok ? "PASS " : "FAIL ") + got;
            }, 4));

        CASES.add(new Case("pattern.fawe_shade_biome_radius", 180,
            () -> { },
            () -> {
                BlockPos r = regionMin(180);
                runCommand("selection pos1 " + (r.getX() + 1) + " " + (r.getY() + 1) + " " + (r.getZ() + 1));
                runCommand("selection pos2 " + (r.getX() + 3) + " " + (r.getY() + 1) + " " + (r.getZ() + 3));
                runCommand("edit set stone");
                runCommand("selection pos1 " + (r.getX() + 1) + " " + (r.getY() + 1) + " " + (r.getZ() + 1));
                runCommand("selection pos2 " + (r.getX() + 1) + " " + (r.getY() + 1) + " " + (r.getZ() + 3));
                runCommand("edit set darken()");
                runCommand("selection pos1 " + (r.getX() + 3) + " " + (r.getY() + 1) + " " + (r.getZ() + 1));
                runCommand("selection pos2 " + (r.getX() + 3) + " " + (r.getY() + 1) + " " + (r.getZ() + 3));
                runCommand("edit set lighten()");
                runCommand("selection pos1 " + (r.getX() + 6) + " " + (r.getY() + 1) + " " + (r.getZ() + 6));
                runCommand("selection pos2 " + (r.getX() + 8) + " " + (r.getY() + 2) + " " + (r.getZ() + 8));
                runCommand("edit set stone");
                runCommand("edit set biome(desert)");
                setOne(r.add(5, 8, 3), "stone");
                extraStep = 0;
            },
            () -> { },
            () -> {
                BlockPos r = regionMin(180);
                int step = extraStep++;
                if (step == 0) {
                    boolean ready = bpJobs() == 0 && serverHas(r.add(5, 8, 3), "minecraft:stone")
                        && serverHas(r.add(7, 1, 7), "minecraft:stone")
                        && onServer(sv -> sv.getOverworld().getBiome(r.add(7, 1, 7)).matchesKey(BiomeKeys.DESERT), false);
                    if (!ready) {
                        extraStep = 0;
                        return false;
                    }
                    runRaw("item replace entity @s weapon.mainhand with minecraft:stick");
                    runCommand("tool brush sphere gold_block 3");
                    runCommand("tool mask radius(2..3)");
                    teleportLooking(r.add(5, 12, 3), 0f, 90f);   // within reach: 6 blocks up the click never landed
                }
                if (step == 12) rightClickBlock(r.add(5, 8, 3));
                return step > 40;
            },
            () -> {
                BlockPos r = regionMin(180);
                String shades = onServer(sv -> {
                    var w = sv.getOverworld();
                    // the colour the patterns pick by: the block's top face in this player's pack
                    String me = MinecraftClient.getInstance().player.getUuidAsString();
                    ToDoubleFunction<BlockState> lum = st -> BlockColors.luminance(
                        PlatformBlockInfo.get().colorOf(Registries.BLOCK.getId(st.getBlock()).toString(), me));
                    double stone = lum.applyAsDouble(Blocks.STONE.getDefaultState());
                    int dark = 0, light = 0, kept = 0;
                    String darkId = "", lightId = "";
                    for (int z = 1; z <= 3; z++) {
                        var d = w.getBlockState(r.add(1, 1, z));
                        var l = w.getBlockState(r.add(3, 1, z));
                        if (!d.isOf(Blocks.STONE) && !d.isAir() && lum.applyAsDouble(d) < stone) dark++;
                        if (!l.isOf(Blocks.STONE) && !l.isAir() && lum.applyAsDouble(l) > stone) light++;
                        if (w.getBlockState(r.add(2, 1, z)).isOf(Blocks.STONE)) kept++;
                        darkId = Registries.BLOCK.getId(d.getBlock()).getPath();
                        lightId = Registries.BLOCK.getId(l.getBlock()).getPath();
                    }
                    return dark + "/" + light + "/" + kept + " (" + darkId + ", " + lightId + ")";
                }, "?");
                boolean desert = onServer(sv -> sv.getOverworld().getBiome(r.add(7, 1, 7)).matchesKey(BiomeKeys.DESERT)
                    && sv.getOverworld().getBlockState(r.add(7, 1, 7)).isOf(Blocks.STONE), false);
                boolean shell = serverHas(r.add(7, 8, 3), "minecraft:gold_block") && serverHas(r.add(5, 8, 6), "minecraft:gold_block")
                    && serverHas(r.add(6, 8, 3), "minecraft:air") && serverHas(r.add(5, 8, 3), "minecraft:stone");
                runCommand("tool unbind");
                runRaw("item replace entity @s weapon.mainhand with minecraft:air");
                extraStep = 0;
                boolean ok = shades.startsWith("3/3/3") && desert && shell;
                if (!ok) LOGGER.info("[EditorTest]   shade/biome/radius detail: {}", shades);
                return (ok ? "PASS " : "FAIL ") + "#darken/#lighten/control rows " + shades + "; edit set $desert set the biome and kept"
                    + " the stone " + desert + "; radius(2..3) brush shell " + shell;
            }, 7));

        // FastAsyncWorldEdit 의 $biome 패턴(어디서나)과 hotbar() 마스크 — replace stone $mushroom_fields 면 돌이 있는 칸만
        //     바이옴이 바뀌고(흙 칸은 그대로) 블록은 그대로, history undo 한 번에 바이옴이 돌아온다. 핫바 첫 칸에 돌을
        //     두고 replace hotbar() gold_block 이면 돌만 금(핫바에 없는 옆 블록은 그대로).
        CASES.add(new Case("pattern.biome_pattern_hotbar_mask", 181,
            () -> { },
            () -> {
                BlockPos r = regionMin(181);
                runRaw("item replace entity @s hotbar.0 with minecraft:stone");
                // a block the hotbar hasn't: the test player's hotbar keeps blocks from earlier runs
                patBiomeOther = onServer(sv -> {
                    var sp = sv.getPlayerManager().getPlayer(MC.player.getUuid());
                    Set<Block> held = new HashSet<>();
                    for (int s = 1; sp != null && s < 9; s++) {
                        if (sp.getInventory().getStack(s).getItem() instanceof BlockItem bi) held.add(bi.getBlock());
                    }
                    for (var b : new Block[]{Blocks.SPONGE, Blocks.PRISMARINE,
                            Blocks.PURPUR_BLOCK, Blocks.END_STONE}) {
                        if (!held.contains(b)) return Registries.BLOCK.getId(b).getPath();
                    }
                    return "sponge";
                }, "sponge");
                setOne(r.add(2, 1, 2), "stone");
                setOne(r.add(9, 1, 9), "dirt");
                setOne(r.add(2, 1, 6), "stone");
                setOne(r.add(4, 1, 6), patBiomeOther);
                extraStep = 0;
            },
            () -> { },
            () -> {
                BlockPos r = regionMin(181);
                // the cell's own biome: getBiome(pos) samples with vanilla's jitter and can land on a neighbour cell
                Function<BlockPos, String> biomeAt = p -> onServer(sv -> sv.getOverworld()
                    .getBiomeForNoiseGen(p.getX() >> 2, p.getY() >> 2, p.getZ() >> 2)
                    .getKey().map(k -> k.getValue().getPath()).orElse("?"), "?");
                switch (extraStep) {
                    case 0 -> {
                        if (!serverHas(r.add(4, 1, 6), "minecraft:" + patBiomeOther)) return false;
                        patBiomeBefore = biomeAt.apply(r.add(2, 1, 2)) + "/" + biomeAt.apply(r.add(9, 1, 9));
                        runCommand("selection pos1 " + (r.getX() + 1) + " " + (r.getY() + 1) + " " + (r.getZ() + 1));
                        runCommand("selection pos2 " + (r.getX() + 10) + " " + (r.getY() + 1) + " " + (r.getZ() + 10));
                        runCommand("edit replace stone biome(mushroom_fields)");
                        perfWait = 0;
                        extraStep = 1;
                    }
                    case 1 -> {
                        // painted when the replace's job ends, on the server thread
                        if (!biomeAt.apply(r.add(2, 1, 2)).equals("mushroom_fields") && ++perfWait < 60) return false;
                        patBiomeAfter = biomeAt.apply(r.add(2, 1, 2)) + "/" + biomeAt.apply(r.add(9, 1, 9))
                            + "/" + (serverHas(r.add(2, 1, 2), "minecraft:stone") ? "stone" : "changed");
                        runCommand("history undo block 1");   // the edit history, not the selection's
                        perfWait = 0;
                        extraStep = 2;
                    }
                    case 2 -> {
                        if (biomeAt.apply(r.add(2, 1, 2)).equals("mushroom_fields") && ++perfWait < 60) return false;
                        patBiomeUndone = biomeAt.apply(r.add(2, 1, 2));
                        runCommand("selection pos1 " + (r.getX() + 1) + " " + (r.getY() + 1) + " " + (r.getZ() + 6));
                        runCommand("selection pos2 " + (r.getX() + 5) + " " + (r.getY() + 1) + " " + (r.getZ() + 6));
                        runCommand("edit replace hotbar() gold_block");
                        perfWait = 0;
                        extraStep = 3;
                    }
                    default -> {
                        return serverHas(r.add(2, 1, 6), "minecraft:gold_block") || ++perfWait > 60;
                    }
                }
                return false;
            },
            () -> {
                BlockPos r = regionMin(181);
                String[] before = patBiomeBefore.split("/");
                boolean painted = patBiomeAfter.equals("mushroom_fields/" + before[1] + "/stone") && !before[0].equals("mushroom_fields");
                boolean undone = patBiomeUndone.equals(before[0]);
                boolean hotbar = serverHas(r.add(2, 1, 6), "minecraft:gold_block") && serverHas(r.add(4, 1, 6), "minecraft:" + patBiomeOther);
                runRaw("item replace entity @s hotbar.0 with minecraft:air");
                extraStep = 0;
                boolean ok = painted && undone && hotbar;
                return (ok ? "PASS " : "FAIL ") + "biomes before (stone/dirt cells) " + patBiomeBefore + ", after $mushroom_fields " + patBiomeAfter
                    + ", after one undo " + patBiomeUndone + "; hotbar() replaced the stone and kept the " + patBiomeOther + " " + hotbar;
            }, 7));

        // FastAsyncWorldEdit 의 //blob·surface 브러시·command 브러시 — gen blob 은 반경 4 근처의 뭉툭한 덩어리를 만들고,
        //     표면 브러시(금)는 3³ 돌 덩어리의 겉 26칸만 금으로(가운데 돌 그대로), command 브러시는 클릭한 블록 위에
        //     /setblock 으로 다이아를 놓는다.
        CASES.add(new Case("fawe.blob_surface_command", 149,
            () -> {
                BlockPos r = regionMin(149);
                GuiEditorPackets.selectPos(1, r.add(8, 1, 8));
                GuiEditorPackets.selectPos(2, r.add(10, 3, 10));
                GuiEditorPackets.op("set", "stone");
            },
            () -> {
                BlockPos c = regionMin(149).add(3, 5, 3);
                runCommand("generate blob sponge 2.5 1.0 0.3 at=" + c.getX() + "," + c.getY() + "," + c.getZ());
            },
            () -> {
                BlockPos r = regionMin(149);
                faweBlob = countOf(MC, 149, "minecraft:sponge");
                GuiEditorPackets.configureBrush("surface", "gold_block", 2, 1, "");
                GuiEditorPackets.applyBrush(r.add(9, 2, 9), "");
            },
            // what the brush needs: the blob made and the stone cube standing. (It used to wait for the brush's own
            // gold, which cannot be there until the brush has run, so it spent its 20 s gate and went anyway.)
            () -> bpJobs() == 0 && serverHas(regionMin(149).add(9, 2, 9), "minecraft:stone"),
            () -> {
                BlockPos r = regionMin(149);
                boolean centreStone = serverHas(r.add(9, 2, 9), "minecraft:stone");
                int gold = countOf(MC, 149, "minecraft:gold_block");
                return (faweBlob >= 20 && faweBlob <= 200 && centreStone && gold == 26)
                    ? "PASS gen blob made a " + faweBlob + "-block lump; the surface brush gilded the 26 outside blocks, the centre stayed stone"
                    : "FAIL blob " + faweBlob + " (want 20-200), centre stone " + centreStone + ", gold " + gold + " (want 26)";
            }, 3));

        // FastAsyncWorldEdit 의 featureplacer — featureplacer oak 를 든 채 풀 윗면을 우클릭하면 그 앞(위)에 나무가 선다.
        CASES.add(new Case("fawe.featureplacer", 147,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(147).add(6, 1, 6));
                GuiEditorPackets.selectPos(2, regionMin(147).add(6, 1, 6));
                GuiEditorPackets.op("set", "grass_block");
            },
            () -> {
                holdStickWithTool("feature minecraft:oak");
                teleportLooking(regionMin(147).add(6, 3, 3), 0f, 45f);
            },
            () -> rightClickBlock(regionMin(147).add(6, 1, 6)),
            () -> serverHas(regionMin(147).add(6, 1, 6), "minecraft:grass_block") && playerNear(regionMin(147).add(6, 1, 6), 4.5)
                    && MC.player.getMainHandStack().isOf(Items.STICK),
            () -> {
                BlockPos r = regionMin(147);
                int logs = countOf(MC, 147, "minecraft:oak_log");
                boolean trunk = serverHas(r.add(6, 2, 6), "minecraft:oak_log");
                dropToolStick();
                return (trunk && logs >= 3)
                    ? "PASS featureplacer oak: a right click on the grass grew a tree (" + logs + " logs) in front of the clicked face"
                    : "FAIL trunk " + trunk + " logs " + logs;
            }, 3));

        // 9g) 전역 마스크 — /bp mask set stone 이면 set 이 돌만 바꿔야 한다(WorldEdit //gmask).
        CASES.add(new Case("mask.gmask_limits_set", 62,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(62).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(62).add(1, 1, 1));
                GuiEditorPackets.op("set", "stone");
            },
            () -> {
                runCommand("mask set stone");
                runCommand("selection pos1 " + xyz(regionMin(62).add(1, 1, 1)).replace(',', ' '));
                runCommand("selection pos2 " + xyz(regionMin(62).add(3, 1, 1)).replace(',', ' '));
                GuiEditorPackets.op("set", "gold_block");                 // packet: after the commands
            },
            () -> {
                boolean stoneToGold = isBlock(regionMin(62).add(1, 1, 1), "minecraft:gold_block");
                boolean airKept = MC.world.getBlockState(regionMin(62).add(2, 1, 1)).isAir()
                        && MC.world.getBlockState(regionMin(62).add(3, 1, 1)).isAir();
                runCommand("mask set none");                                  // clear it again
                return (stoneToGold && airKept)
                    ? "PASS with gmask stone, set changed only the stone cell"
                    : "FAIL stoneToGold=" + stoneToGold + " airKept=" + airKept + " (air filled = gmask ignored)";
            }, 2));
    }

    private static void select(BlockPos a, BlockPos b) {
        runCommand("selection pos1 " + a.getX() + " " + a.getY() + " " + a.getZ());
        runCommand("selection pos2 " + b.getX() + " " + b.getY() + " " + b.getZ());
    }
}
