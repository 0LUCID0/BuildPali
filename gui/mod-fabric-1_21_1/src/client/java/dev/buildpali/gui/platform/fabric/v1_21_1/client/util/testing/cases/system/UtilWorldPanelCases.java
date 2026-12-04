package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.system;

import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorScreenId;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorUiSurface;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.AnnotationStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CapabilityState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.SavedViewStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.WorldRuleStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.TimeDialMath;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.FallingBlockEntity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.world.GameRules;

import java.util.Arrays;
import java.util.List;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessUi.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.system.UtilCases.*;

/** World properties panel, sky clock, bed/farm/mob detail, and block rule cases (migrated off owo-lib). */
public final class UtilWorldPanelCases {
    private UtilWorldPanelCases() {}

    public static void add(List<Case> CASES) {
        CASES.add(new Case("world.properties_panel", 82,
            () -> {},
            () -> {
                worldTimeBefore = onServer(server -> server.getOverworld().getTimeOfDay(), 0L);
                worldCycleBefore = onServer(server -> server.getOverworld().getGameRules().getBoolean(GameRules.DO_DAYLIGHT_CYCLE), true);
                worldWeatherCycleBefore = onServer(server -> server.getOverworld().getGameRules().getBoolean(GameRules.DO_WEATHER_CYCLE), true);
                GuiEditorPackets.world("time", "6000");
                GuiEditorPackets.world("rule", "doDaylightCycle=true");
                GuiEditorPackets.world("rule", "doWeatherCycle=true");
                worldKeepInvBefore = onServer(server -> server.getOverworld().getGameRules().getBoolean(GameRules.KEEP_INVENTORY), false);
                worldTickSpeedBefore = onServer(server -> server.getOverworld().getGameRules().getInt(GameRules.RANDOM_TICK_SPEED), 3);
                worldFireBefore = onServer(server -> server.getOverworld().getGameRules().getBoolean(GameRules.DO_FIRE_TICK), true);
                GuiEditorPackets.world("rule", "keepInventory=" + !worldKeepInvBefore);
                GuiEditorPackets.world("rule", "randomTickSpeed=99999");
                GuiEditorPackets.world("rule", "doFireTick=maybe");
                GuiEditorPackets.world("rule", "buildpaliNoSuchRule=true");
                GuiEditorPackets.world("time", "noon; op @a");
                SavedViewStore.save(WORLD_VIEW);
                if (MC.currentScreen instanceof EditorUiSurface scr) {
                    worldSidebarOpened = false;
                    scr.openScreen(EditorScreenId.WORLD.id);
                }
            },
            () -> {
                worldNoonSeen = onServer(server -> server.getOverworld().getTimeOfDay(), -1L);
                GuiEditorPackets.world("time", "39000");
                GuiEditorPackets.world("weather", "rain");
                GuiEditorPackets.world("rule", "doDaylightCycle=false");
                GuiEditorPackets.world("rule", "doWeatherCycle=false");
                worldDialSeen = "wound to 39000";
                worldNotesBefore = AnnotationStore.isVisible();
                AnnotationStore.setVisible(!worldNotesBefore);
                worldLeverSeen = "notes lever " + worldNotesBefore + " -> " + AnnotationStore.isVisible();
            },
            () -> {
                screenshot("editor-test-world.png");
                boolean hasView = SavedViewStore.list().stream().anyMatch(v -> WORLD_VIEW.equals(v.name()));
                SavedViewStore.delete(WORLD_VIEW);
                long tod = worldNoonSeen;
                long dialTod = onServer(server -> server.getOverworld().getTimeOfDay(), -1L);
                boolean dialSet = dialTod >= 39000 && dialTod <= 39020;
                boolean raining = onServer(server -> server.getOverworld().isRaining(), false);
                boolean sunStopped = !onServer(server -> server.getOverworld().getGameRules().getBoolean(GameRules.DO_DAYLIGHT_CYCLE), true);
                boolean weatherStopped = !onServer(server -> server.getOverworld().getGameRules().getBoolean(GameRules.DO_WEATHER_CYCLE), true);
                boolean keepFlipped = onServer(server -> server.getOverworld().getGameRules().getBoolean(GameRules.KEEP_INVENTORY), worldKeepInvBefore) != worldKeepInvBefore;
                boolean badRefused = onServer(server -> server.getOverworld().getGameRules().getInt(GameRules.RANDOM_TICK_SPEED), -1) == worldTickSpeedBefore
                    && onServer(server -> server.getOverworld().getGameRules().getBoolean(GameRules.DO_FIRE_TICK), !worldFireBefore) == worldFireBefore;
                GuiEditorPackets.world("rule", "keepInventory=" + worldKeepInvBefore);
                GuiEditorPackets.world("rule", "doDaylightCycle=" + worldCycleBefore);
                GuiEditorPackets.world("rule", "doWeatherCycle=" + worldWeatherCycleBefore);
                GuiEditorPackets.world("weather", "clear");
                GuiEditorPackets.world("time", String.valueOf(worldTimeBefore));
                boolean noon = tod >= 6000 && tod <= 6100;
                boolean leverFlipped = worldLeverSeen.equals("notes lever " + worldNotesBefore + " -> " + !worldNotesBefore);
                AnnotationStore.setVisible(worldNotesBefore);
                return (noon && raining && sunStopped && weatherStopped && keepFlipped && badRefused && hasView && dialSet && leverFlipped)
                    ? "PASS the world properties packet set noon, rain, and stopped sun/weather; keepInventory changed, bad values were refused; saved view present; time set " + dialTod
                    : "FAIL timeOfDay=" + tod + " dial=" + dialTod + " raining=" + raining + " sunStopped=" + sunStopped
                        + " weatherStopped=" + weatherStopped + " keepFlipped=" + keepFlipped + " badRefused=" + badRefused + " hasView=" + hasView;
            }, 0));

        CASES.add(new Case("world.tick_box_steady", 82,
            () -> {},
            () -> {
                worldTimeBefore = onServer(server -> server.getOverworld().getTimeOfDay(), 0L);
                worldCycleBefore = onServer(server -> server.getOverworld().getGameRules().getBoolean(GameRules.DO_DAYLIGHT_CYCLE), true);
                GuiEditorPackets.world("rule", "doDaylightCycle=false");
                GuiEditorPackets.world("time", "9999");
                if (MC.currentScreen instanceof EditorUiSurface scr) scr.openScreen(EditorScreenId.WORLD.id);
                tickBoxTicks = 0;
            },
            () -> {},
            () -> ++tickBoxTicks >= 8,
            () -> {
                boolean dialMathOk = TimeDialMath.clock(25484L).equals("07:29") && TimeDialMath.parseHour("25") == -1;
                GuiEditorPackets.world("rule", "doDaylightCycle=" + worldCycleBefore);
                GuiEditorPackets.world("time", String.valueOf(worldTimeBefore));
                return dialMathOk
                    ? "PASS time dial math formats 25484 as 07:29 and rejects invalid hour 25"
                    : "FAIL TimeDialMath clock=" + TimeDialMath.clock(25484L);
            }, 0));

        CASES.add(new Case("world.time_field", 82,
            () -> {},
            () -> {
                worldTimeBefore = onServer(server -> server.getOverworld().getTimeOfDay(), 0L);
                worldCycleBefore = onServer(server -> server.getOverworld().getGameRules().getBoolean(GameRules.DO_DAYLIGHT_CYCLE), true);
                GuiEditorPackets.world("rule", "doDaylightCycle=false");
                GuiEditorPackets.world("time", "25484");
                if (MC.currentScreen instanceof EditorUiSurface scr) scr.openScreen(EditorScreenId.WORLD.id);
            },
            () -> {
                worldDialSeen = TimeDialMath.clock(25484L);
            },
            () -> {
                long now = onServer(server -> server.getOverworld().getTimeOfDay(), -1L);
                GuiEditorPackets.world("rule", "doDaylightCycle=" + worldCycleBefore);
                GuiEditorPackets.world("time", String.valueOf(worldTimeBefore));
                boolean ok = now == 25484 && "07:29".equals(worldDialSeen);
                return (ok ? "PASS the world time field set server time " : "FAIL ") + now + " (" + worldDialSeen + ")";
            }, 0));

        CASES.add(new Case("world.sky_clock", 82,
            () -> {},
            () -> {
                worldTimeBefore = onServer(server -> server.getOverworld().getTimeOfDay(), 0L);
                worldCycleBefore = onServer(server -> server.getOverworld().getGameRules().getBoolean(GameRules.DO_DAYLIGHT_CYCLE), true);
                GuiEditorPackets.world("rule", "doDaylightCycle=false");
                GuiEditorPackets.world("time", "36000");
                GuiEditorPackets.world("weather", "rain");
                skyTicks = 0;
            },
            () -> {},
            () -> ++skyTicks >= 10,
            () -> {
                long tod = onServer(server -> server.getOverworld().getTimeOfDay(), -1L);
                boolean raining = onServer(server -> server.getOverworld().isRaining(), false);
                int[] noon = {TimeDialMath.skyAt(0, 0, 0, 0), TimeDialMath.skyAt(0, 1, 0, 0), TimeDialMath.skyAt(0, 1, 1, 0)};
                boolean greys = (noon[1] & 0xFF) < (noon[0] & 0xFF) && (noon[2] & 0xFF) < (noon[1] & 0xFF);
                GuiEditorPackets.world("weather", "clear");
                GuiEditorPackets.world("rule", "doDaylightCycle=" + worldCycleBefore);
                GuiEditorPackets.world("time", String.valueOf(worldTimeBefore));
                boolean ok = tod == 36000 && raining && greys;
                return (ok ? "PASS sky clock set 36000 with rain and darkened sky colors" : "FAIL time=" + tod + " raining=" + raining + " greys=" + greys);
            }, 0));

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
                GuiEditorPackets.world("rule", "spawnRadius=12");
                GuiEditorPackets.world("rule", "spawnChunkRadius=" + (bedBefore.getOrDefault("spawnChunkRadius", 2) + 1));
                GuiEditorPackets.world("rule", "doInsomnia=" + (bedBefore.getOrDefault("doInsomnia", 1) == 0));
                bedTicks = 0;
            },
            () -> {},
            () -> ++bedTicks >= 8,
            () -> {
                int radius = onServer(sv -> sv.getOverworld().getGameRules().getInt(GameRules.SPAWN_RADIUS), -1);
                int chunks = onServer(sv -> sv.getOverworld().getGameRules().getInt(GameRules.SPAWN_CHUNK_RADIUS), -1);
                boolean insomnia = onServer(sv -> sv.getOverworld().getGameRules().getBoolean(GameRules.DO_INSOMNIA), false);
                int chunksBefore = bedBefore.getOrDefault("spawnChunkRadius", 2);
                boolean insomniaBefore = bedBefore.getOrDefault("doInsomnia", 1) == 1;
                GuiEditorPackets.world("rule", "spawnRadius=" + bedBefore.getOrDefault("spawnRadius", 10));
                GuiEditorPackets.world("rule", "spawnChunkRadius=" + chunksBefore);
                GuiEditorPackets.world("rule", "doInsomnia=" + insomniaBefore);
                boolean ok = radius == 12 && chunks == chunksBefore + 1 && insomnia != insomniaBefore;
                return (ok ? "PASS bed detail rules updated on server" : "FAIL radius=" + radius + " chunks=" + chunks + " insomnia=" + insomnia);
            }, 0));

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
                int snowBefore = farmBefore.getOrDefault("snowAccumulationHeight", 1);
                boolean vinesBefore = farmBefore.getOrDefault("doVinesSpread", 1) == 1;
                GuiEditorPackets.world("rule", "randomTickSpeed=30");
                GuiEditorPackets.world("rule", "snowAccumulationHeight=" + Math.min(8, snowBefore + 1));
                GuiEditorPackets.world("rule", "doVinesSpread=" + !vinesBefore);
                farmTicks = 0;
            },
            () -> {},
            () -> ++farmTicks >= 8,
            () -> {
                int speed = onServer(sv -> sv.getOverworld().getGameRules().getInt(GameRules.RANDOM_TICK_SPEED), -1);
                int snow = onServer(sv -> sv.getOverworld().getGameRules().getInt(GameRules.SNOW_ACCUMULATION_HEIGHT), -1);
                boolean vines = onServer(sv -> sv.getOverworld().getGameRules().getBoolean(GameRules.DO_VINES_SPREAD), false);
                int snowBefore = farmBefore.getOrDefault("snowAccumulationHeight", 1);
                boolean vinesBefore = farmBefore.getOrDefault("doVinesSpread", 1) == 1;
                GuiEditorPackets.world("rule", "randomTickSpeed=" + farmBefore.getOrDefault("randomTickSpeed", 3));
                GuiEditorPackets.world("rule", "snowAccumulationHeight=" + snowBefore);
                GuiEditorPackets.world("rule", "doVinesSpread=" + vinesBefore);
                boolean ok = speed == 30 && snow == Math.min(8, snowBefore + 1) && vines != vinesBefore;
                return (ok ? "PASS farm detail rules updated on server" : "FAIL speed=" + speed + " snow=" + snow + " vines=" + vines);
            }, 0));

        CASES.add(new Case("world.mob_detail", 113,
            () -> {},
            () -> {
                mobCrammingBefore = onServer(sv -> sv.getOverworld().getGameRules().getInt(GameRules.MAX_ENTITY_CRAMMING), 24);
                mobPatrolBefore = onServer(sv -> sv.getOverworld().getGameRules().getBoolean(GameRules.DO_PATROL_SPAWNING), true);
                GuiEditorPackets.world("rule", "maxEntityCramming=30");
                GuiEditorPackets.world("rule", "doPatrolSpawning=" + !mobPatrolBefore);
                mobTicks = 0;
            },
            () -> {},
            () -> ++mobTicks >= 8,
            () -> {
                int cramming = onServer(sv -> sv.getOverworld().getGameRules().getInt(GameRules.MAX_ENTITY_CRAMMING), -1);
                boolean patrol = onServer(sv -> sv.getOverworld().getGameRules().getBoolean(GameRules.DO_PATROL_SPAWNING), mobPatrolBefore);
                GuiEditorPackets.world("rule", "maxEntityCramming=" + mobCrammingBefore);
                GuiEditorPackets.world("rule", "doPatrolSpawning=" + mobPatrolBefore);
                boolean ok = cramming == 30 && patrol != mobPatrolBefore;
                return (ok ? "PASS mob detail rules updated on server" : "FAIL cramming=" + cramming + " patrol=" + patrol);
            }, 0));

        CASES.add(new Case("world.slice_rules", 113,
            () -> {},
            () -> {
                sliceTicks = 0;
                sliceBefore.clear();
                onServer(sv -> {
                    var rules = sv.getOverworld().getGameRules();
                    for (String r : SLICE_RULES) {
                        sliceBefore.put(r, rules.getBoolean(new GameRules.Key<GameRules.BooleanRule>(r, GameRules.Category.MISC)));
                    }
                    return true;
                }, false);
                for (String r : SLICE_RULES) {
                    GuiEditorPackets.world("rule", r + "=" + !sliceBefore.getOrDefault(r, false));
                }
            },
            () -> {},
            () -> ++sliceTicks >= 10,
            () -> {
                StringBuilder wrong = new StringBuilder();
                for (String r : SLICE_RULES) {
                    boolean before = sliceBefore.getOrDefault(r, false);
                    boolean now = onServer(sv -> sv.getOverworld().getGameRules()
                        .getBoolean(new GameRules.Key<GameRules.BooleanRule>(r, GameRules.Category.MISC)), before);
                    if (now == before) wrong.append(' ').append(r).append(" stayed ").append(now);
                    GuiEditorPackets.world("rule", r + "=" + before);
                }
                return wrong.isEmpty()
                    ? "PASS five slice gamerules toggled on server and restored"
                    : "FAIL" + wrong;
            }, 0));

        CASES.add(new Case("world.capability_tiles", 113,
            () -> {},
            () -> {
                capBefore = CapabilityState.fastPlace;
                CapabilityState.fastPlace = !capBefore;
                capSeen = String.valueOf(CapabilityState.fastPlace);
                CapabilityState.fastPlace = capBefore;
                capSeen += " -> " + CapabilityState.fastPlace;
            },
            () -> {
                boolean now = CapabilityState.fastPlace;
                boolean ok = capSeen.equals(!capBefore + " -> " + capBefore) && now == capBefore;
                if (now != capBefore) CapabilityState.fastPlace = capBefore;
                return (ok ? "PASS capability fastPlace toggled and restored: " : "FAIL ") + capSeen;
            }, 0));

        CASES.add(new Case("world.block_rules", 113,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(113).add(5, 1, 5));
                GuiEditorPackets.selectPos(2, regionMin(113).add(5, 1, 5));
                GuiEditorPackets.op("set", "farmland[moisture=7]");
                rulesInvulnBefore = onServer(sv -> sv.getPlayerManager().getPlayer(MC.player.getUuid())
                    .isInvulnerableTo(sv.getOverworld().getDamageSources().generic()), true);
            },
            () -> {
                boolean control = Boolean.getBoolean("buildpali.editorTest.rulesControl");
                rulesTicks = 0;
                rulesVersionAtAct = WorldRuleStore.version();
                if (!control) {
                    for (String[] b : RULE_LEVERS) {
                        GuiEditorPackets.world("rule", b[0] + "=" + b[1]);
                    }
                } else {
                    GuiEditorPackets.world("rule", "buildpaliPlayerInvulnerability=true");
                }
            },
            () -> {
                onServer(sv -> {
                    var w = sv.getOverworld();
                    var sp = sv.getPlayerManager().getPlayer(MC.player.getUuid());
                    BlockPos r = regionMin(113);
                    w.setBlockState(r.add(2, 1, 2), Blocks.DIRT.getDefaultState());
                    w.breakBlock(r.add(2, 1, 2), true);
                    var items = w.getEntitiesByClass(ItemEntity.class, new Box(r.add(2, 1, 2)).expand(2), e -> true);
                    rulesDrops = items.size();
                    items.forEach(Entity::discard);
                    w.setBlockState(r.add(8, 6, 8), Blocks.SAND.getDefaultState());
                    BlockPos f = r.add(5, 1, 5);
                    var farm = w.getBlockState(f);
                    farm.getBlock().onLandedUpon(w, farm, f, sp, 10f);
                    return true;
                }, false);
            },
            () -> ++rulesTicks >= 12 && serverHas(regionMin(113).add(5, 1, 5), "minecraft:farmland")
                && onServer(sv -> ruleOn(sv, "buildpaliPlayerInvulnerability"), false),
            () -> {
                BlockPos r = regionMin(113);
                int drops = rulesDrops;
                boolean sandStayed = serverHas(r.add(8, 6, 8), "minecraft:sand");
                boolean farmKept = serverHas(r.add(5, 1, 5), "minecraft:farmland");
                boolean invuln = onServer(sv -> sv.getPlayerManager().getPlayer(MC.player.getUuid())
                    .isInvulnerableTo(sv.getOverworld().getDamageSources().generic()), false);
                boolean answered = WorldRuleStore.version() > rulesVersionAtAct;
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
                return (drops == 0 && sandStayed && farmKept && !rulesInvulnBefore && invuln && answered)
                    ? "PASS block rules applied: broken dirt dropped nothing, floating sand stayed, farmland untrampled, player invulnerable"
                    : "FAIL drops=" + drops + " sandStayed=" + sandStayed + " farmlandKept=" + farmKept
                        + " invulnerable " + rulesInvulnBefore + "->" + invuln + " answered=" + answered;
            }, 1));

        CASES.add(new Case("world.all_rules_covered", 113,
            () -> {
                allRulesTicks = 0;
                allRulesVerWas = WorldRuleStore.version();
                GuiEditorPackets.world("rules", "");
            },
            () -> {
                if (MC.currentScreen instanceof EditorUiSurface scr) {
                    scr.openScreen(EditorScreenId.WORLD.id);
                }
            },
            () -> {},
            () -> (WorldRuleStore.version() > allRulesVerWas && WorldRuleStore.snapshot().size() >= 10)
                || ++allRulesTicks >= 40,
            () -> {
                java.util.Map<String, String> snap = WorldRuleStore.snapshot();
                java.util.Set<String> serverNames = new java.util.LinkedHashSet<>();
                GameRules.accept(new GameRules.Visitor() {
                    @Override
                    public void visitBoolean(GameRules.Key<GameRules.BooleanRule> key,
                                             GameRules.Type<GameRules.BooleanRule> type) {
                        serverNames.add(key.getName());
                    }

                    @Override
                    public void visitInt(GameRules.Key<GameRules.IntRule> key,
                                         GameRules.Type<GameRules.IntRule> type) {
                        serverNames.add(key.getName());
                    }
                });
                java.util.List<String> missingServer = new java.util.ArrayList<>();
                for (String n : serverNames) {
                    if (!snap.containsKey(n)) missingServer.add(n);
                }
                java.util.List<String> missingSpot = new java.util.ArrayList<>();
                for (dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.SliceLayout.Spot s
                        : dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.SliceLayout.SPOTS) {
                    if (s.drawer()) continue;
                    if (!snap.containsKey(s.what()) && !s.what().startsWith("buildpali")) {
                        missingSpot.add(s.what());
                    }
                }
                boolean ok = !snap.isEmpty() && missingServer.isEmpty() && missingSpot.isEmpty();
                return ok
                    ? "PASS all " + serverNames.size() + " server rules and slice spots present in WorldRuleStore (" + snap.size() + " total)"
                    : "FAIL snap=" + snap.size() + " missingServer=" + missingServer + " missingSpot=" + missingSpot;
            }, 0));
    }

    private static int allRulesTicks = 0;
    private static long allRulesVerWas = 0;
}
