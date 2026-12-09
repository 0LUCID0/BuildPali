package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.system;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessFiles;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessLight;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessUi;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandOutput;
import net.minecraft.text.Text;

import dev.buildpali.gui.integration.CommandBuilder;
import dev.buildpali.gui.integration.SystemCommandHelper;
import dev.buildpali.gui.integration.ShapeCommandHelper;
import dev.buildpali.gui.integration.GenCommandHelper;
import dev.buildpali.gui.integration.CommandContextHelper;
import dev.buildpali.gui.integration.ClipboardCommandHelper;
import dev.buildpali.gui.integration.BrushCommandHelper;
import dev.buildpali.gui.integration.EditCommandHelper;
import dev.buildpali.gui.integration.GuiEditorPackets;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;
import java.util.ArrayList;
import java.util.List;
import com.mojang.brigadier.tree.ArgumentCommandNode;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.LiteralCommandNode;
import dev.buildpali.gui.integration.SelectionCommandHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import net.minecraft.server.command.ServerCommandSource;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessFiles.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessLight.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessUi.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld.*;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorScreenId;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.palette.PaletteCatalog;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.command.CommandCenterRouter;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.BiConsumer;

/**
 * Editor harness cases: The command tree: every GUI button's command parses, refusals, and help covering every command.
 * <p>Cases are defined here and run in {@link EditorInteractionTestHarness#RUN_ORDER}; order matters (an
 * undo reaches two steps past its own edits, and some cases consume what the one before left).</p>
 * <p>Parts: documented command paths and GUI button commands parse · help covers every command and bare help ·
 * refusals and sys answers
 */
public final class CommandCases {

    private CommandCases() {}

    /** help.covers_every_command: the pages read (by address), the ones still to read, and the page that first linked each. */
    public static final Map<String, HelpPage> helpPages = new LinkedHashMap<>();
    public static final ArrayDeque<String> helpQueue = new ArrayDeque<>();
    public static final Map<String, String> helpFrom = new HashMap<>();

    /** help.bare_equals_help: the commands asked, and each one's lines and links. */
    public static final List<String> pageCmds = new ArrayList<>();
    public static final Map<String, List<String>> pageOut = new LinkedHashMap<>();
    public static final Map<String, List<ChatLink>> pageLinks = new LinkedHashMap<>();
    public static int pageIdx = 0;
    public static int pageMark = 0;
    public static int pageSeen = 0;
    public static int pageWait = 0;

    /**
     * One step of reading pages: runs the next of {@link #pageCmds}, and once its lines have stopped coming (or after
     * 12 polls) keeps them in {@link #pageOut} and their links in {@link #pageLinks}. True when every one is in.
     */
    public static boolean capturePages() {
        if (pageIdx >= pageCmds.size()) return true;
        if (pageWait == 0) {
            pageMark = CHAT.size();
            pageSeen = pageMark;
            runCommand(pageCmds.get(pageIdx));
        }
        int now = CHAT.size();
        boolean settled = now > pageMark && now == pageSeen;
        pageSeen = now;
        if (!settled && ++pageWait < 12) return false;
        synchronized (CHAT) {
            pageOut.put(pageCmds.get(pageIdx), new ArrayList<>(CHAT.subList(pageMark, now)));
            List<ChatLink> links = new ArrayList<>();
            for (List<ChatLink> l : CHAT_LINKS.subList(pageMark, now)) links.addAll(l);
            pageLinks.put(pageCmds.get(pageIdx), links);
        }
        pageIdx++;
        pageWait = 0;
        return pageIdx >= pageCmds.size();
    }

    /** Core's rule for option words (clip paste -a, sys fast on): an option of the command before it, so no page. */
    public static boolean isOptionWord(int index, String word) {
        try {
            return (Boolean) Class.forName("dev.buildpali.core.platform.fabric.v1_21_1.command.categories.HelpCommands")
                .getMethod("isOptionWord", int.class, String.class).invoke(null, index, word);
        } catch (ReflectiveOperationException e) {
            return index >= 2 && (word.startsWith("-") || Set.of("on", "off", "all", "confirm", "reset", "unlimited").contains(word));
        }
    }

    /** One of core's help reports (flowProblems, flowCoverage) for {@code source}; on the server thread. */
    @SuppressWarnings("unchecked")
    public static List<String> helpReport(ServerCommandSource source, String method) {
        try {
            return (List<String>) Class.forName("dev.buildpali.core.platform.fabric.v1_21_1.command.categories.HelpCommands")
                .getMethod(method, ServerCommandSource.class).invoke(null, source);
        } catch (ReflectiveOperationException e) {
            return List.of("? " + method + ": " + e);
        }
    }

    /** One help page as the player would get it: its lines and links. */
    public record HelpPage(List<String> lines, List<ChatLink> links) {}

    /** /bp help {@code address}, run for the player on the server with its answer kept here instead of sent. */
    public static HelpPage renderHelp(MinecraftServer server, String address) {
        ServerPlayerEntity sp = server.getPlayerManager().getPlayer(MC.player.getUuid());
        List<Text> got = new ArrayList<>();
        if (sp == null) return new HelpPage(List.of(), List.of());
        var output = new CommandOutput() {
            @Override public void sendMessage(Text message) { got.add(message); }
            @Override public boolean shouldReceiveFeedback() { return true; }
            @Override public boolean shouldTrackOutput() { return true; }
            @Override public boolean shouldBroadcastConsoleToOps() { return false; }
        };
        server.getCommandManager().executeWithPrefix(sp.getCommandSource().withOutput(output), address.isEmpty() ? "/bp help" : "/bp help " + address);
        List<String> lines = new ArrayList<>();
        List<ChatLink> links = new ArrayList<>();
        for (Text t : got) {
            lines.add(t.getString());
            links.addAll(linksOf(t));
        }
        return new HelpPage(lines, links);
    }

    public static void add(List<Case> CASES) {
        CASES.add(new WorldRelightCase().test());

        // 명령 경로 — 도움말/WorldEdit 프리셋이 안내하는 경로가 실제로 파싱되는지.
        //     /bp tool 은 한 단계 더 중첩돼 /bp tool tool info 만 동작했고, /bp tool brush 는 아예
        //     등록되지 않아 //brush (we_compat → bp brush) 가 "잘못된 인수" 로 끝났다.
        CASES.add(new Case("commands.documented_paths_parse", 66,
            () -> {},
            () -> {},
            () -> {
                String[] paths = {
                    "bp tool info", "bp tool list", "bp tool give selection", "bp tool bind selection", "bp tool bind command bp selection face", "bp tool none",
                    "bp tool brush sphere stone 3",
                    "bp schem load castles/tower", "bp schem save castles/tower",
                };
                List<String> broken = onServer(server -> {
                    List<String> bad = new ArrayList<>();
                    ServerPlayerEntity sp = server.getPlayerManager().getPlayer(MC.player.getUuid());
                    var src = sp != null ? sp.getCommandSource() : server.getCommandSource();
                    var dispatcher = server.getCommandManager().getDispatcher();
                    for (String path : paths) {
                        var parse = dispatcher.parse(path, src);
                        boolean complete = !parse.getReader().canRead() && parse.getExceptions().isEmpty()
                                && parse.getContext().getCommand() != null;
                        if (!complete) bad.add(path);
                    }
                    return bad;
                }, List.of("(server query failed)"));
                return broken.isEmpty()
                    ? "PASS all " + paths.length + " documented /bp tool and /bp tool brush paths parse to a command"
                    : "FAIL these paths don't reach a command: " + broken;
            }, 0));

        // GUI 버튼이 보내는 /bp 명령 — 전부 서버 명령 트리에서 실제 명령까지 파싱돼야 한다.
        //     GUI 는 이것들을 채팅 메시지 "/bp …" 로 보냈는데, 1.21 의 채팅 메시지에서 '/' 는
        //     그냥 글자라 버튼 수십 개가 아무 일도 안 하고 채팅에 글만 남겼다. 이제 패킷으로
        //     가니, 없는 경로를 가리키던 버튼도 드러난다. 여기선 보내지 않고 모아서 파싱만 한다.
        CASES.add(new Case("commands.gui_buttons_parse", 83,
            () -> {},
            () -> {},
            () -> {
                List<String> sent = new ArrayList<>();
                List<String> vanillaSent = new ArrayList<>();
                List<String> paletteCommandPrefixes = new ArrayList<>();
                var st = EditorState.get();
                boolean fastBefore = st.fastMode;
                GuiEditorPackets.auditTap = sent::add;
                try {
                    for (String t : new String[]{"sphere", "cylinder", "cone", "pyramid", "torus", "dome", "ellipsoid", "cube"}) {
                        ShapeCommandHelper.sendShapeCommand(t, "stone", 4, 3);
                        ShapeCommandHelper.placeShapeAtPos(t, "stone", 4, 3, 0, 64, 0);
                    }
                    ShapeCommandHelper.sendHollowShapeCommand("sphere", "stone", 4, 1);
                    SelectionCommandHelper.sendRegionSizeCommand();
                    SelectionCommandHelper.sendRegionCenterCommand();
                    SelectionCommandHelper.sendSelChunkExpandCommand();
                    ClipboardCommandHelper.sendSnapshotCommand("audit");
                    ClipboardCommandHelper.sendSnapshotCommand("");
                    ClipboardCommandHelper.sendRestoreCommand("audit");
                    CommandBuilder.sendAiCommand("", "a small hut");
                    for (String t : new String[]{"smooth", "erode", "raise", "lower"}) BrushCommandHelper.sendTerrainBrushCommand(t, 8, 0.5);
                    BrushCommandHelper.sendTerrainApplyCommand();
                    BrushCommandHelper.sendTerrainGenerateCommand("flat", 16);
                    for (String t : new String[]{"sphere", "cyl", "smooth", "erode", "gravity", "raise", "flatten", "heightmap", "snow"}) {
                        BrushCommandHelper.sendBrushCommand(t, 5, "stone");
                    }
                    BrushCommandHelper.sendGravityBrushCommand(5);
                    BrushCommandHelper.sendGravityBrushCommand("sand", 5);
                    BrushCommandHelper.sendFlattenBrushCommand(5, 1.0);
                    BrushCommandHelper.sendBrushApplyCommand();
                    BrushCommandHelper.sendBrushClearCommand();
                    EditCommandHelper.sendMaskCommand("stone");
                    EditCommandHelper.sendMaskCommand("");
                    EditCommandHelper.sendMaskClearCommand();
                    EditCommandHelper.sendGlobalMaskCommand("stone");
                    EditCommandHelper.sendRegionDistrDetailedCommand();
                    GenCommandHelper.sendGenTreeCommand("oak");
                    GenCommandHelper.sendGenTreeCommand("oak", 42L);
                    GenCommandHelper.sendGenOreCommand("iron_ore", 8, 16);
                    GenCommandHelper.sendGenNoiseCommand("perlin", 0.05);
                    GenCommandHelper.sendGenHeightmapCommand("y<64");
                    GenCommandHelper.sendGenVoronoiCommand(0.5);
                    GenCommandHelper.sendGenCavesCommand(0.5);
                    GenCommandHelper.sendBiomeSetCommand("minecraft:plains");
                    GenCommandHelper.sendBiomeListCommand();
                    GenCommandHelper.sendGenMazeCommand("stone", 3, 1, "backtracker");
                    GenCommandHelper.sendGenMazeCommand("stone", 3, 1, "kruskal", "circle", "n,s");
                    GenCommandHelper.sendGenMazeCommand("stone", 2, 1, "dfs", "quarter", "se,in");
                    GenCommandHelper.sendGenMazeCommand("stone", 3, 1, "prim", "rect", "4");
                    GenCommandHelper.sendGenMazeCommand("stone", 3, 1, "dfs", "circle", "-12/-40,n");
                    GenCommandHelper.sendGenMazeCommand("stone", 2, 1, "kruskal", "rect", "s", 3);
                    GenCommandHelper.sendGenMazeCommand("stone", 2, 1, "grow", "circle", "", 2, 25, 3, "42");
                    Map<Character, String> extras = new LinkedHashMap<>();
                    extras.put('l', "3"); extras.put('d', "hard"); extras.put('c', "ladder"); extras.put('g', "gold_block");
                    extras.put('e', "s,top:n"); extras.put('b', "20");
                    GenCommandHelper.sendGenMazeCommand("stone", 2, 1, extras);
                    GenCommandHelper.sendGenHeightmapFileCommand("height.png", "stone", 32);
                    GenCommandHelper.sendGenLayersCommand("-64..-1 stone 0..63 dirt 64..64 grass_block");
                    SystemCommandHelper.sendSchematicSaveCommand("audit");
                    SystemCommandHelper.sendSchematicLoadCommand("audit");
                    SystemCommandHelper.sendSchematicListCommand();
                    SystemCommandHelper.sendSchematicDeleteCommand("audit");
                    CommandBuilder.sendFastModeCommand(true);
                    CommandBuilder.sendFastModeCommand(false);
                    CommandBuilder.sendLimitCommand(0);
                    CommandBuilder.sendLimitCommand(100000);
                    SystemCommandHelper.sendVerifyStartCommand("audit");
                    SystemCommandHelper.sendVerifyStopCommand();
                    SystemCommandHelper.sendObjectScanCommand(16);
                    SystemCommandHelper.sendObjectTargetCommand();
                    SystemCommandHelper.sendObjectNextCommand();
                    SystemCommandHelper.sendObjectPrevCommand();
                    SystemCommandHelper.sendObjectSelectCommand("1");
                    SystemCommandHelper.sendObjectDeselectCommand();
                    SystemCommandHelper.sendObjectInfoCommand();
                    SystemCommandHelper.sendObjectMoveCommand(1, 0, 0, false);
                    SystemCommandHelper.sendObjectMoveCommand(1, 0, 0, true);
                    SystemCommandHelper.sendObjectRotateCommand(90);
                    SystemCommandHelper.sendObjectFlipCommand("x");
                    SystemCommandHelper.sendObjectCloneCommand();
                    SystemCommandHelper.sendObjectDeleteCommand();
                    SystemCommandHelper.sendObjectReplaceCommand("stone", "dirt");
                    SystemCommandHelper.sendObjectRecipeRepeatCommand(2);
                    // the strings panels, keys and tools build inline
                    for (String c : new String[]{
                            "tool give selection", "selection pos1", "selection pos2", "selection expand 1 west", "selection expand 1 up", "clip cut",
                            "selection chunk", "selection shift 1", "selection inset 1", "selection outset 1", "selection info", "selection region save",
                            "ai history list", "ai approve", "ai reject", "edit replace stone dirt",
                            "edit set stone",
                            "gen deform raise 5 3.0 cosine stone at=0,64,0", "shape sphere stone 5 at=0,64,0",
                            "tool brush sphere stone 5", "shape sphere stone 5"}) {
                        CommandContextHelper.sendCommand(c);
                    }
                    String deformOp = "slope_paint".equals(st.meshDeformOp) ? "slopepaint" : st.meshDeformOp;
                    CommandContextHelper.sendCommand(String.format(Locale.ROOT, "gen deform %s %d %.1f %s %s",
                        deformOp, st.meshDeformRadius, st.meshDeformStrength, st.meshDeformFalloff, st.meshDeformMaterial));
                    // the monitoring, navigation, alias and bridge rows
                    SystemCommandHelper.sendJumpToCommand();
                    SystemCommandHelper.sendThruCommand();
                    SystemCommandHelper.sendUnstuckCommand();
                    SystemCommandHelper.sendUpCommand(3);
                    SystemCommandHelper.sendCeilCommand();
                    SystemCommandHelper.sendJobsListCommand();
                    SystemCommandHelper.sendJobPauseCommand("1");
                    SystemCommandHelper.sendJobResumeCommand("1");
                    SystemCommandHelper.sendJobCancelCommand("1");
                    for (String a : new String[]{"pause", "resume", "cancel", "stop"}) SystemCommandHelper.sendJobAllCommand(a);
                    SystemCommandHelper.sendSysPerfCommand();
                    SystemCommandHelper.sendSysThreadsCommand();
                    SystemCommandHelper.sendSysReloadCommand();
                    SystemCommandHelper.sendAliasSetCommand("audit_alias", "edit set stone");
                    SystemCommandHelper.sendAliasListCommand();
                    SystemCommandHelper.sendAliasDeleteCommand("audit_alias");
                    SystemCommandHelper.sendBridgeConnectCommand("ws://localhost:3000");
                    SystemCommandHelper.sendBridgeDisconnectCommand();
                    // the edit helpers the operations, world and selection panels call
                    EditCommandHelper.sendReplaceNearCommand(5, "stone", "dirt", new BlockPos(0, 64, 0));
                    EditCommandHelper.sendReplaceNearCommand(5, "weight(50,stone),weight(50,andesite)", "keep(oak_stairs)", null);
                    EditCommandHelper.sendOutlineCommand("stone");
                    EditCommandHelper.sendCenterCommand("stone");
                    EditCommandHelper.sendSwapCommand("stone", "dirt");
                    EditCommandHelper.sendRemapCommand("stone", "dirt");
                    EditCommandHelper.sendFloraCommand(10);
                    EditCommandHelper.sendForestCommand("oak", 5);
                    EditCommandHelper.sendGreenCommand();
                    EditCommandHelper.sendSnowCommand();
                    EditCommandHelper.sendThawCommand();
                    EditCommandHelper.sendLayCommand("stone");
                    EditCommandHelper.sendFallCommand();
                    EditCommandHelper.sendRegenCommand();
                    EditCommandHelper.sendFixBlocksCommand();
                    EditCommandHelper.sendRelightCommand();
                    EditCommandHelper.sendSetLightCommand("block", 10);
                    EditCommandHelper.sendSetLightCommand("sky", 10);
                    EditCommandHelper.sendRemoveLightingCommand();
                    EditCommandHelper.sendButcherCommand(10);
                    EditCommandHelper.sendRemoveNearCommand("stone", 5);
                    SelectionCommandHelper.sendSelTrimCommand("stone");
                    SelectionCommandHelper.sendSelExpandVertCommand();
                    // the block history rows
                    ClipboardCommandHelper.sendHistoryFindCommand(0, 10080, new BlockPos(0, 64, 0));
                    ClipboardCommandHelper.sendHistoryFindCommand(5, 60, new BlockPos(0, 64, 0));
                    for (boolean rerun : new boolean[]{false, true}) {
                        ClipboardCommandHelper.sendHistoryRestoreCommand(rerun, 60, 0, new BlockPos(0, 64, 0));
                        ClipboardCommandHelper.sendHistoryRestoreCommand(rerun, 60, 0, null);
                    }
                    // the recipe structures
                    for (String kind : new String[]{"pillar", "arch", "spiral", "wall"}) {
                        GenCommandHelper.sendRecipeCommand(kind, 5, 8, "minecraft:stone_bricks", new BlockPos(0, 64, 0));
                    }
                    // the /bp text panels, modals and key handlers send themselves, outside the helpers
                    // above (GuiEventHandler, SelectionSectionRenderer, AiSectionRenderer, the clipboard
                    // history modal, the selection / operations / clipboard panels), with sample arguments
                    for (String dir : new String[]{"west", "east", "north", "south", "up", "down"}) {
                        SelectionCommandHelper.sendSelResizeCommand(true, dir);    // Ctrl+numpad
                        SelectionCommandHelper.sendSelResizeCommand(false, dir);   // Shift+numpad
                    }
                    // schematic verification (the IO panel, with the 3D I/O module); stop resets the state
                    SystemCommandHelper.sendVerifyStartCommand("audit");
                    SystemCommandHelper.sendVerifyStopCommand();
                    CommandContextHelper.sendCommand("edit replace stone dirt");
                    for (String c : new String[]{"edit line stone", "edit set minecraft:stone", "ai history list", "ai approve",
                            "ai reject", "selection chunk", "selection shift 1", "selection inset 1", "selection outset 1", "selection info", "selection region save",
                            "history clip clear", "history clip slot 1", "schem code", "clip cut", "sys perf", "selection trim existing()",
                            "selection trim stone", "edit update physics", "edit update shapes", "edit snowsmooth 1"}) {
                        GuiEditorPackets.bpCommand(c);
                    }
                    // the command centre (header bar box, Ctrl+P dropdown) and the command palette: every
                    // non-prefix entry runs via CommandCenterRouter; cmd:/alias: entries prefill the palette
                    // for argument entry and are checked directly against the server command tree / AliasListStore.
                    List<String> entries = new ArrayList<>();
                    List<String> paletteAliasErrors = new ArrayList<>();
                    var registeredAliases = new HashSet<String>();
                    for (var alias : dev.buildpali.gui.platform.fabric.v1_21_1.client.state.AliasListStore.get()) {
                        registeredAliases.add(alias.name());
                    }
                    for (var item : PaletteCatalog.entries(editor())) {
                        if (item.id() != null && item.id().startsWith("cmd:")) {
                            if (item.command() != null) {
                                String c = item.command().trim();
                                if (c.startsWith("/")) c = c.substring(1).trim();
                                if (c.startsWith("bp ")) c = c.substring(3).trim();
                                if (!c.isEmpty()) paletteCommandPrefixes.add(c);
                            }
                        } else if (item.id() != null && item.id().startsWith("alias:")) {
                            String aliasName = item.id().substring("alias:".length()).trim();
                            if (aliasName.isEmpty() || !registeredAliases.contains(aliasName)) {
                                paletteAliasErrors.add("(missing palette alias: " + item.id() + ")");
                            }
                        } else if (item.command() != null) {
                            entries.add(item.command());
                        }
                    }
                    entries.addAll(List.of("jump:io|load:audit", ":tp 0 64 0", ">selection info", "/bp selection info", "bp selection info",
                        "selection info", "@sel", "tool:sculpt", "tool:extrude"));
                    for (String e : entries) {
                        var a = CommandCenterRouter.route(e);
                        switch (a.kind()) {
                            case BP -> sent.add(a.arg());
                            case PANEL -> {
                                if (EditorScreenId.find(a.arg()) == null) sent.add("(command-centre entry " + e + " opens no panel)");
                            }
                            case VANILLA -> vanillaSent.add(a.arg());
                            default -> { }
                        }
                    }
                    sent.addAll(paletteAliasErrors);
                } finally {
                    GuiEditorPackets.auditTap = null;
                    st.fastMode = fastBefore;
                }
                // the packet ops the server turns into commands: its op table ("count" and
                // "distr" pointed at /bp edit, which has neither)
                try {
                    var opCommand = Class.forName("dev.buildpali.core.platform.fabric.v1_21_1.service.ServerEditorActionHandler")
                        .getMethod("opCommand", String.class, String.class, String.class, String.class, int.class);
                    Object[][] ops = {
                        {"set", "stone", "", "", 1}, {"fill", "stone", "", "", 1}, {"replace", "dirt", "", "stone", 1},
                        {"walls", "stone", "", "", 1}, {"faces", "stone", "", "", 1}, {"overlay", "grass_block", "", "", 1},
                        {"naturalize", "", "", "", 1}, {"hollow", "", "", "", 1}, {"smooth", "", "", "", 2},
                        {"deform", "y-=1", "", "", 1}, {"stack", "", "up", "", 2}, {"move", "", "up", "", 1},
                        {"clone", "", "east", "", 1}, {"count", "stone", "", "", 1}, {"distr", "", "", "", 1},
                        {"expand", "", "", "", 2}, {"expand", "", "up", "", 2}, {"contract", "", "down", "", 1},
                        {"sel_shift", "", "north", "", 1}, {"sel_clear", "", "", "", 1}, {"sel_union", "", "", "", 1},
                        {"sel_intersect", "", "", "", 1}, {"sel_subtract", "", "", "", 1},
                        {"sel_mode", "", "cuboid", "", 1}, {"sel_mode", "", "sphere", "", 1},
                        {"sel_mode", "", "cylinder", "", 1}, {"sel_mode", "", "ellipsoid", "", 1},
                        {"hpos1", "", "", "", 1}, {"hpos2", "", "", "", 1}, {"copy", "", "", "", 1}, {"cut", "", "", "", 1},
                        {"paste", "", "", "", 1}, {"rotate", "", "", "", 90}, {"flip", "", "x", "", 1}, {"clip_scale", "", "", "", 200},
                        {"undo", "", "", "", 1}, {"redo", "", "", "", 1}, {"undo_to", "", "", "", 3}, {"redo_to", "", "", "", 2}, {"physics", "", "on", "", 1}, {"physics", "", "off", "", 1},
                    };
                    for (Object[] o : ops) {
                        Object c = opCommand.invoke(null, o[0], o[1], o[2], o[3], o[4]);
                        sent.add(c == null ? "(op " + o[0] + " makes no command)" : (String) c);
                    }
                } catch (Throwable t) {
                    sent.add("(op table not reachable: " + t + ")");
                }
                List<String> prefixList = new ArrayList<>(new LinkedHashSet<>(paletteCommandPrefixes));
                List<String> broken = onServer(server -> {
                    List<String> bad = new ArrayList<>();
                    ServerPlayerEntity sp = server.getPlayerManager().getPlayer(MC.player.getUuid());
                    var src = sp != null ? sp.getCommandSource() : server.getCommandSource();
                    var dispatcher = server.getCommandManager().getDispatcher();
                    var bpNode = dispatcher.getRoot().getChild("bp");
                    for (String c : new LinkedHashSet<>(sent)) {
                        // the AI and terrain modules are optional: their buttons are only checked with them in
                        String head = c.split(" ", 2)[0];
                        if (Set.of("terrain", "ai").contains(head) && bpNode != null && bpNode.getChild(head) == null) continue;
                        var parse = dispatcher.parse("bp " + c, src);
                        String why = !parse.getExceptions().isEmpty()
                                ? parse.getExceptions().values().iterator().next().getMessage()
                                : parse.getReader().canRead() ? "stops at '" + parse.getReader().getRemaining() + "'"
                                : parse.getContext().getCommand() == null ? "incomplete"
                                // /bp <anything> parses as an alias: a GUI command that only reaches the
                                // catch-all is an unknown alias at run time (39 buttons were, 2026-09-19)
                                : parse.getContext().getNodes().stream().anyMatch(n -> "alias_name".equals(n.getNode().getName()))
                                ? "only the alias catch-all takes it" : null;
                        if (why != null) bad.add(c + "  <- " + why);
                    }
                    for (String prefix : prefixList) {
                        String head = prefix.split(" ", 2)[0];
                        if (Set.of("terrain", "ai").contains(head) && bpNode != null && bpNode.getChild(head) == null) continue;
                        CommandNode<ServerCommandSource> node = bpNode;
                        for (String word : prefix.split(" ")) {
                            if (node == null) break;
                            var next = node.getChild(word);
                            node = (next instanceof LiteralCommandNode) ? next : null;
                        }
                        boolean validPrefix = node != null && (node.getCommand() != null
                            || node.getChildren().stream().anyMatch(ch -> ch instanceof ArgumentCommandNode));
                        if (!validPrefix) bad.add(prefix + " <- dead palette command prefix");
                    }
                    for (String c : vanillaSent) {   // the palette's vanilla lines (:tp)
                        var parse = dispatcher.parse(c, src);
                        var last = parse.getContext();   // tp redirects to teleport: its command is on the child
                        while (last.getChild() != null) last = last.getChild();
                        if (!parse.getExceptions().isEmpty() || parse.getReader().canRead() || last.getCommand() == null) {
                            bad.add("/" + c + "  <- not a vanilla command");
                        }
                    }
                    return bad;
                }, List.of("(server query failed)"));
                LOGGER.info("[EditorTest] GUI commands audited: {} distinct, {} broken", new LinkedHashSet<>(sent).size(), broken.size());
                for (String b : broken) LOGGER.info("[EditorTest]   broken GUI command: {}", b);
                return broken.isEmpty()
                    ? "PASS all " + new LinkedHashSet<>(sent).size() + " distinct commands the GUI sends parse to a /bp command"
                    : "FAIL " + broken.size() + " of " + new LinkedHashSet<>(sent).size()
                        + " GUI commands don't reach a command: " + broken;
            }, 0));

        // 도움말은 한 그루의 나무다: /bp help 에서 시작해 링크만 따라가 모든 쪽을 서버에서 바로 읽는다(쪽마다 채팅을 기다리면
        //     500쪽이 단계 한도에 안 든다). 링크마다 없는 쪽이 아니고, 모든 쪽이 맨 위(BP)와 제 분류로 올라가는 링크를 갖고,
        //     등록된 이름 붙은 명령은 (예전엔 324개 중 198개가 빠졌고, "/bp limit" 처럼 없는 명령도 보여줬다) 빠짐없이 제
        //     쪽이 있고, 채팅창에 넣는 명령은 모두 트리를 따라간다. 명령 이름을 쓴 묶음이 그 명령을 가리지 않는지(가족만 된다),
        //     옵션 낱말(clip paste -a, sys fast on)엔 쪽이 없는지, 이전/다음/관련은 모두 있는 쪽을 끝까지 쓴 주소이고 단일
        //     명령마다 적어도 하나 있는지(묶음·분류를 가리키면 그 안의 아무 명령), mask/pattern 문법 쪽, edit set $<내 인자>
        //     가 바이옴이 아니라 인자로 풀리는지도.
        CASES.add(new Case("help.covers_every_command", 184,
            () -> { },
            () -> {
                helpPages.clear();
                helpQueue.clear();
                helpFrom.clear();
                helpQueue.add("");
                extraStep = 0;
            },
            () -> { },
            () -> {
                BlockPos r = regionMin(184);
                if (!helpQueue.isEmpty()) {
                    List<String> batch = new ArrayList<>();
                    while (!helpQueue.isEmpty() && batch.size() < 25) batch.add(helpQueue.poll());
                    Map<String, HelpPage> read = onServer(sv -> {
                        Map<String, HelpPage> m = new LinkedHashMap<>();
                        for (String a : batch) m.put(a, renderHelp(sv, a));
                        return m;
                    }, new LinkedHashMap<String, HelpPage>());
                    for (var e : read.entrySet()) {
                        helpPages.put(e.getKey(), e.getValue());
                        for (ChatLink l : e.getValue().links()) {
                            if (!l.click().startsWith("run_command:/bp help")) continue;
                            String to = l.click().substring("run_command:/bp help".length()).trim();
                            if (!helpPages.containsKey(to) && !helpQueue.contains(to) && !batch.contains(to)) {
                                helpQueue.add(to);
                                helpFrom.put(to, e.getKey());
                            }
                        }
                    }
                    if (read.size() < batch.size()) helpQueue.clear();   // the server didn't answer: stop, and say so below
                    return false;
                }
                if (extraStep == 0) {
                    runCommand("sys args add bpprobe gold_block");
                    setOne(r.add(2, 1, 2), "$bpprobe");
                }
                if (++extraStep > 40 || serverHas(r.add(2, 1, 2), "minecraft:gold_block")) {
                    runCommand("sys args delete bpprobe");
                    return true;
                }
                return false;
            },
            () -> {
                BlockPos r = regionMin(184);
                // a link to a page that isn't there: no header line
                List<String> dead = new ArrayList<>();
                // a page without the way up: to BP, and to its category once it's deeper
                List<String> noWayUp = new ArrayList<>();
                int commandPages = 0;
                int groupPages = 0;
                List<String> groupAddresses = new ArrayList<>();
                for (var e : helpPages.entrySet()) {
                    String a = e.getKey();
                    HelpPage p = e.getValue();
                    if (p.lines().isEmpty() || !p.lines().get(0).contains("━━━")) {
                        dead.add(a + " (from '" + helpFrom.get(a) + "')");
                        continue;
                    }
                    if (a.isEmpty()) continue;
                    Set<String> runs = new HashSet<>();
                    for (ChatLink l : p.links()) if (l.click().startsWith("run_command:")) runs.add(l.click().substring("run_command:".length()));
                    String[] w = a.split(" ");
                    if (!runs.contains("/bp help") || (w.length > 1 && !runs.contains("/bp help " + w[0]))) noWayUp.add(a);
                    if (w.length > 1) {
                        // a command's page puts itself in the chat box; a group's doesn't
                        boolean command = p.links().stream().anyMatch(l -> l.click().equals("suggest_command:/bp " + a + " "));
                        if (command) commandPages++;
                        else {
                            groupPages++;
                            groupAddresses.add(a);
                        }
                    }
                }
                // every named command registered under /bp has a page (tool brush is /bp tool brush mounted again; help is this)
                Set<String> read = helpPages.keySet();
                Map<String, List<String>> tree = onServer(sv -> {
                    var bp = sv.getCommandManager().getDispatcher().getRoot().getChild("bp");
                    var sp = sv.getPlayerManager().getPlayer(MC.player.getUuid());
                    Map<String, List<String>> m = new HashMap<>();
                    List<String> paths = new ArrayList<>();
                    ArrayDeque<Map.Entry<String, CommandNode<ServerCommandSource>>> todo = new ArrayDeque<>();
                    if (bp == null || sp == null) return m;
                    todo.add(Map.entry("", bp));
                    while (!todo.isEmpty()) {
                        var at = todo.poll();
                        int index = at.getKey().isEmpty() ? 0 : at.getKey().split(" ").length;
                        for (var c : at.getValue().getChildren()) {
                            if (!(c instanceof LiteralCommandNode) || !c.canUse(sp.getCommandSource())) continue;
                            if (isOptionWord(index, c.getName())) continue;   // clip paste -a: an option of clip paste, not a command
                            String path = at.getKey().isEmpty() ? c.getName() : at.getKey() + " " + c.getName();
                            if (path.equals("help") || path.equals("tool brush")) continue;
                            paths.add(path);
                            todo.add(Map.entry(path, c));
                        }
                    }
                    m.put("paths", paths);
                    // the flows: every address a page, written in full; and how many single commands have a step
                    m.put("flowProblems", helpReport(sp.getCommandSource(), "flowProblems"));
                    m.put("flowCoverage", helpReport(sp.getCommandSource(), "flowCoverage"));
                    // every command's page says what it does: a written entry, or help.cmd.<path>
                    m.put("undescribed", helpReport(sp.getCommandSource(), "undescribed"));
                    return m;
                }, new HashMap<String, List<String>>());
                // an option word has no page of its own
                List<String> optionPages = new ArrayList<>();
                for (String a : read) {
                    String[] w = a.split(" ");
                    for (int i = 0; i < w.length; i++) if (isOptionWord(i, w[i])) optionPages.add(a);
                }
                List<String> flowProblems = tree.getOrDefault("flowProblems", List.of("?"));
                List<String> coverage = tree.getOrDefault("flowCoverage", List.of("?", "?"));
                List<String> undescribed = tree.getOrDefault("undescribed", List.of("?"));
                LOGGER.info("[EditorTest]   undescribed ({}): {}", undescribed.size(), undescribed);
                List<String> paths = tree.getOrDefault("paths", List.of());
                List<String> unreached = new ArrayList<>();
                for (String p : paths) if (!read.contains(p)) unreached.add(p);
                // a group named after a command hides that command's page, unless the group is the command's family
                Set<String> withNamedChildren = new HashSet<>();
                for (String p : paths) if (p.contains(" ")) withNamedChildren.add(p.substring(0, p.lastIndexOf(' ')));
                List<String> shadowing = new ArrayList<>();
                for (String g : groupAddresses) if (paths.contains(g) && !withNamedChildren.contains(g)) shadowing.add(g);
                // every command a page puts in the chat box walks the tree (a word that's no child is fine only at an argument)
                Set<String> suggested = new TreeSet<>();
                for (HelpPage p : helpPages.values()) {
                    for (ChatLink l : p.links()) if (l.click().startsWith("suggest_command:/bp ")) suggested.add(l.click().substring("suggest_command:".length()).trim());
                }
                List<String> broken = onServer(sv -> {
                    var root = sv.getCommandManager().getDispatcher().getRoot();
                    List<String> bad = new ArrayList<>();
                    for (String c : suggested) {
                        var node = root.getChild("bp");
                        for (String word : c.substring(4).split(" ")) {
                            var next = node.getChild(word);
                            if (next != null) {
                                node = next;
                                continue;
                            }
                            boolean takesArgument = node.getChildren().stream()
                                .anyMatch(ch -> ch instanceof ArgumentCommandNode);
                            if (!takesArgument) bad.add(c);
                            break;
                        }
                    }
                    return bad;
                }, List.of("?"));
                String maskPage = String.join("\n", helpPages.getOrDefault("mask syntax", new HelpPage(List.of(), List.of())).lines());
                String patternPage = String.join("\n", helpPages.getOrDefault("pattern", new HelpPage(List.of(), List.of())).lines());
                boolean syntax = maskPage.contains("angle(") && maskPage.contains("touching(stone") && patternPage.contains("typeswap(")
                    && patternPage.contains("biome(desert)");
                boolean arg = serverHas(r.add(2, 1, 2), "minecraft:gold_block");
                extraStep = 0;
                boolean ok = dead.isEmpty() && noWayUp.isEmpty() && unreached.isEmpty() && shadowing.isEmpty() && broken.isEmpty()
                    && optionPages.isEmpty() && flowProblems.isEmpty() && coverage.size() == 2 && coverage.get(0).equals(coverage.get(1))
                    && undescribed.isEmpty()
                    && syntax && arg && paths.size() > 300 && groupPages > 20;
                return (ok ? "PASS " : "FAIL ") + helpPages.size() + " pages (" + groupPages + " groups, " + commandPages + " commands), "
                    + paths.size() + " named commands registered, " + suggested.size() + " commands to type;"
                    + " dead links " + dead + ", no way up " + noWayUp + ", commands without a page " + unreached
                    + ", groups hiding a command " + shadowing + ", broken " + broken + ", option words with a page " + optionPages
                    + "; flow problems " + flowProblems + "; single commands with a flow step " + coverage.get(0) + "/" + coverage.get(1)
                    + " (without: " + coverage.subList(2, coverage.size()) + "); commands without a description " + undescribed.size()
                    + "; syntax pages " + syntax
                    + "; edit set $<arg> used the arg " + arg;
            }, 2));

        // /bp 와 /bp help 는 같은 목록이고, /bp <분류> 는 /bp help <분류> 와 같은 쪽이다(예전엔 /bp 가 열 개만, /bp edit 는
        //     "인자가 더 필요합니다" 아래 다섯 개만 보였고, history·object·schem 은 딴 말을 했다). 목록의 분류마다 누르면 그
        //     쪽이 열리고 올리면 설명이 뜬다. 인자 없이 친 명령(brush size, near fill, edit move, sys macro record)은 경고 한 줄
        //     더하기 /bp help 의 그 명령 쪽이다 — near fill 은 도움말의 묶음 이름이기도 해서 명령 쪽을 볼 길이 없었다.
        CASES.add(new Case("help.bare_equals_help", 185,
            () -> { },
            () -> {
                pageCmds.clear();
                pageOut.clear();
                pageLinks.clear();
                pageIdx = 0;
                pageWait = 0;
                pageCmds.add("");
                pageCmds.add("help");
                for (String c : onServer(sv -> {
                    var bp = sv.getCommandManager().getDispatcher().getRoot().getChild("bp");
                    var sp = sv.getPlayerManager().getPlayer(MC.player.getUuid());
                    List<String> cats = new ArrayList<>();
                    if (bp == null || sp == null) return cats;
                    for (var n : bp.getChildren()) {
                        if (n instanceof LiteralCommandNode && !n.getChildren().isEmpty()
                                && n.canUse(sp.getCommandSource()) && !n.getName().equals("help")) cats.add(n.getName());
                    }
                    return cats;
                }, new ArrayList<String>())) {
                    pageCmds.add(c);
                    pageCmds.add("help " + c);
                }
                for (String s : new String[]{"alias", "args", "macro", "job"}) {
                    pageCmds.add("sys " + s);
                    pageCmds.add("help sys " + s);
                }
                pageCmds.add("help macro");
                for (String s : new String[]{"tool brush size", "near fill", "edit move", "macro record"}) {
                    pageCmds.add((s.startsWith("macro") ? "sys " : "") + s);
                    pageCmds.add("help " + s);
                }
                pageCmds.add("help near filling");
                pageCmds.add("help edit set unknown_word");
                pageCmds.add("help unknown_word");
            },
            () -> { },
            CommandCases::capturePages,
            () -> {
                List<String> cats = new ArrayList<>();
                for (String c : pageCmds) if (!c.isEmpty() && !c.contains(" ") && !c.equals("help")) cats.add(c);
                // the same page both ways
                List<String> differ = new ArrayList<>();
                BiConsumer<String, String> same = (a, b) -> {
                    List<String> x = pageOut.getOrDefault(a, List.of());
                    if (x.size() < 3 || !x.equals(pageOut.get(b))) differ.add("/bp " + a + " (" + x.size() + ") vs /bp " + b + " ("
                        + pageOut.getOrDefault(b, List.of()).size() + ")");
                };
                same.accept("", "help");
                for (String c : cats) same.accept(c, "help " + c);
                for (String s : new String[]{"alias", "args", "macro", "job"}) same.accept("sys " + s, "help sys " + s);
                same.accept("help macro", "help sys macro");
                // a command typed bare: one warning line, then its help page
                List<String> bareWrong = new ArrayList<>();
                for (String s : new String[]{"tool brush size", "near fill", "edit move", "macro record"}) {
                    List<String> bare = pageOut.getOrDefault((s.startsWith("macro") ? "sys " : "") + s, List.of());
                    List<String> help = pageOut.getOrDefault("help " + s, List.of());
                    String cmd = "/bp " + (s.startsWith("macro") ? "sys " : "") + s;
                    if (help.isEmpty() || bare.size() != help.size() + 1 || !bare.subList(1, bare.size()).equals(help)
                            || !String.join("\n", help).contains(cmd)) bareWrong.add(s + " (" + bare.size() + "/" + help.size() + ")");
                }
                // the group once named fill: still there under its new name, both its commands opening their pages
                List<ChatLink> filling = pageLinks.getOrDefault("help near filling", List.of());
                boolean groupOk = filling.stream().anyMatch(l -> l.click().equals("run_command:/bp help near fill"))
                    && filling.stream().anyMatch(l -> l.click().equals("run_command:/bp help near fillr"));
                // the root list: every category and the two syntax pages, a click that opens it, a hover that says what it is
                List<String> unlisted = new ArrayList<>();
                List<String> names = new ArrayList<>(cats);
                names.add("mask");
                names.add("pattern");
                for (String c : names) {
                    boolean ok = pageLinks.getOrDefault("", List.of()).stream().anyMatch(l -> {
                        String[] hover = l.hover().replaceAll("§.", "").split("\n");
                        return l.text().equals(c) && l.click().equals("run_command:/bp help " + c)
                            && hover.length >= 3 && hover[0].equals(c.toUpperCase(Locale.ROOT)) && !hover[1].isBlank();
                    });
                    if (!ok) unlisted.add(c);
                }
                // (a group hiding a command, and every link down and up: help.covers_every_command)
                boolean recovery = pageLinks.getOrDefault("help edit set unknown_word", List.of()).stream()
                    .anyMatch(l -> l.click().equals("run_command:/bp help edit set"))
                    && pageLinks.getOrDefault("help unknown_word", List.of()).stream()
                    .anyMatch(l -> l.click().equals("run_command:/bp help"));
                boolean heading = pageOut.getOrDefault("help near filling", List.of()).contains(Text.translatable("help.commands").getString());
                String insertLabel = Text.translatable("help.input.label").getString();
                boolean insert = pageLinks.getOrDefault("help edit move", List.of()).stream()
                    .anyMatch(l -> l.text().equals(insertLabel) && l.click().startsWith("suggest_command:/bp edit move "));
                boolean ok = differ.isEmpty() && bareWrong.isEmpty() && groupOk && unlisted.isEmpty() && cats.size() >= 10
                    && recovery && heading && insert;
                return (ok ? "PASS " : "FAIL ") + pageCmds.size() + " pages read, " + cats.size() + " categories"
                    + "; different from their help page " + differ + "; bare commands not warning+help " + bareWrong
                    + "; near filling group " + groupOk + "; root list missing or without a hover " + unlisted
                    + "; error return links " + recovery + "; group heading " + heading + "; insert label " + insert;
            }, 0));

        // 엔진이 거절한 명령 — 예전엔 "완료, 0 블록" 으로 끝나고 이유는 안 보였다. 선택 없이 edit green 이면 이유가
        //     채팅에 나오고, sys job status·job pause 1·sys config·sys info·history clip list 는 (전엔 없는 엔진 명령으로
        //     갔다) 각자 답한다.
        CASES.add(new Case("cmd.refusals_and_sys_answers", 156,
            () -> chatMark = CHAT.size(),
            () -> {
                runCommand("selection clear");
                runCommand("edit green");
                runCommand("sys job status");
                // a number no job has: "1" paused whatever job was running then (a 1.4M-block one once), and every edit
                // after it waited behind it for the rest of the run
                runCommand("sys job pause 99999");
                runCommand("sys config tickTimeBudgetMs");
                runCommand("sys info");
                runCommand("history clip list");
                runCommand("sys tips");
                runCommand("sys job cancel all");
                runCommand("mask set #");    // a parser refusal: shown in the player's language
            },
            () -> {
                boolean tip = chatSince(chatMark, "Tip:") || chatSince(chatMark, "팁:");
                boolean refusal = chatSince(chatMark, "No selection") || chatSince(chatMark, "선택 영역이 없습니다");
                boolean jobs = chatSince(chatMark, "No active jobs") || chatSince(chatMark, "실행 중인 작업이 없습니다");
                boolean byId = chatSince(chatMark, "/bp sys job list");
                boolean config = chatSince(chatMark, "tickTimeBudgetMs");
                boolean info = chatSince(chatMark, "Minecraft");
                boolean clip = chatSince(chatMark, "Clipboard history") || chatSince(chatMark, "클립보드 기록");
                boolean unknown = chatSince(chatMark, "Unknown command or invalid syntax");
                boolean parse = chatSince(chatMark, "Tag mask needs a tag") || chatSince(chatMark, "태그 마스크에는 태그가 필요합니다");
                return (refusal && jobs && byId && config && info && clip && tip && parse && !unknown)
                    ? "PASS the refused edit said why; a bad mask was refused in the player's language; job status, job pause 1, sys config, sys info, history clip list and sys tips each answered"
                    : "FAIL refusal " + refusal + ", job status " + jobs + ", pause by id " + byId + ", config " + config
                        + ", info " + info + ", clip list " + clip + ", tip " + tip + ", parser refusal " + parse
                        + ", unknown-command reply " + unknown;
            }, 0));
    }
}
