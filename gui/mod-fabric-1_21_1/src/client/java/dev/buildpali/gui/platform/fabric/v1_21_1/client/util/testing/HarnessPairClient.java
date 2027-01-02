package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing;

import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliEditorScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui.MouseCases;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.multiplayer.ConnectScreen;
import net.minecraft.client.network.ServerAddress;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.registry.Registries;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.LightType;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessUi.*;

/**
 * One of two editors on a dedicated server, led by {@code tools/checks/two_editors.py}: each line it gets on a local port is one step, answered with one line.
 */
final class HarnessPairClient {

    /** The port this client listens on; only a client started for the two-editor check has it. */
    private static final int PORT = Integer.getInteger("buildpali.editorTest.pair", 0);

    private record Ask(String line, CompletableFuture<String> answer) { }

    private static final ConcurrentLinkedQueue<Ask> ASKS = new ConcurrentLinkedQueue<>();
    private static Ask clicking;

    private HarnessPairClient() {}

    static boolean wanted() {
        return PORT > 0;
    }

    static void listen() {
        Thread t = new Thread(() -> {
            try (ServerSocket server = new ServerSocket(PORT, 1, InetAddress.getLoopbackAddress())) {
                while (true) serve(server);
            } catch (IOException e) {
                LOGGER.error("[EditorTest] the two-editor check cannot reach this client", e);
            }
        }, "buildpali-two-editors");
        t.setDaemon(true);
        t.start();
    }

    private static void serve(ServerSocket server) {
        try (Socket s = server.accept();
             BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
             PrintWriter out = new PrintWriter(s.getOutputStream(), true, StandardCharsets.UTF_8)) {
            for (String line = in.readLine(); line != null; line = in.readLine()) {
                Ask ask = new Ask(line, new CompletableFuture<>());
                ASKS.add(ask);
                String answer;
                try {
                    answer = ask.answer.get(30, TimeUnit.SECONDS);
                } catch (Exception e) {
                    answer = "error " + e;
                }
                out.println(answer.replace('\n', ' '));
            }
        } catch (IOException gone) {
            LOGGER.info("[EditorTest] the two-editor check hung up: {}", gone.toString());
        }
    }

    static void tick(MinecraftClient client) {
        MC = client;
        if (clicking != null) {
            if (!MouseCases.run()) return;
            clicking.answer.complete("ok" + MouseCases.seen);
            clicking = null;
        }
        for (Ask ask = ASKS.poll(); ask != null && clicking == null; ask = ASKS.poll()) {
            try {
                String answer = answer(ask);
                if (answer != null) ask.answer.complete(answer);
            } catch (RuntimeException e) {
                LOGGER.error("[EditorTest] step '{}' failed", ask.line, e);
                ask.answer.complete("error " + e);
            }
        }
    }

    private static BlockPos at(String[] w, int from) {
        return new BlockPos(Integer.parseInt(w[from]), Integer.parseInt(w[from + 1]), Integer.parseInt(w[from + 2]));
    }

    /** What the step came to, or null for one that takes several frames (a click). */
    private static String answer(Ask ask) {
        String[] w = ask.line.split(" ");
        if ("join".equals(w[0])) {
            ConnectScreen.connect(new TitleScreen(), MC, ServerAddress.parse(w[1]),
                new ServerInfo("two editors", w[1], ServerInfo.ServerType.OTHER), false, null);
            return "ok";
        }
        if (MC.world == null || MC.player == null) {
            return "out " + (MC.currentScreen == null ? "" : MC.currentScreen.getClass().getSimpleName());
        }
        switch (w[0]) {
            case "state":
                return "in " + (MC.currentScreen == null ? "game" : MC.currentScreen.getClass().getSimpleName())
                    + " chunks=" + MC.world.getChunkManager().getLoadedChunkCount() + " supported=" + GuiEditorPackets.isServerSupported();
            case "leave":
                MC.world.disconnect();
                MC.disconnect(new TitleScreen());
                return "ok";
            case "editor":
                MC.setScreen(new BuildPaliEditorScreen());
                return "ok";
            case "command":
                MC.player.networkHandler.sendChatCommand(ask.line.substring("command ".length()));
                return "ok";
            case "select":
                GuiEditorPackets.selectPos(1, at(w, 1));
                GuiEditorPackets.selectPos(2, at(w, 4));
                return "ok";
            case "op":   // a button of the editor: undo, redo, set ...
                GuiEditorPackets.op(w[1], w.length > 2 ? w[2] : "");
                return "ok";
            case "shape":
                EditorState.get().activateShapeTool(w[1], w[2], Integer.parseInt(w[3]), 1);
                return "ok";
            case "hands_empty":
                EditorState.get().deactivateActiveTool();
                return "ok";
            case "aim":   // the view turned so what the player looks at is in the middle of the viewport, past the docks
                MouseCases.aimAtViewport();
                return "ok";
            case "paste":
                GuiEditorPackets.pasteAt(at(w, 1));
                return "ok";
            case "click":
                MouseCases.begin();
                MouseCases.click(MouseCases.tool(), new Vec3d(Double.parseDouble(w[1]), Double.parseDouble(w[2]), Double.parseDouble(w[3])));
                clicking = ask;
                return null;
            case "block": {
                BlockPos p = at(w, 1);
                return Registries.BLOCK.getId(MC.world.getBlockState(p).getBlock()).getPath()
                    + " block=" + MC.world.getLightLevel(LightType.BLOCK, p) + " sky=" + MC.world.getLightLevel(LightType.SKY, p);
            }
            case "count": {   // blocks by kind in a box, as this client sees them
                BlockPos a = at(w, 1), b = at(w, 4);
                Map<String, Long> kinds = BlockPos.stream(a, b).collect(Collectors.groupingBy(
                    p -> Registries.BLOCK.getId(MC.world.getBlockState(p).getBlock()).getPath(), TreeMap::new, Collectors.counting()));
                return kinds.entrySet().stream().map(e -> e.getKey() + "=" + e.getValue()).collect(Collectors.joining(" "));
            }
            case "told": {   // what the game said since the last time this was asked
                StringBuilder out = new StringBuilder("told");
                synchronized (CHAT) {
                    for (String line : CHAT) out.append(" | ").append(line);
                    CHAT.clear();
                    CHAT_LINKS.clear();
                }
                for (String line : OVERLAY) out.append(" | ").append(line);
                OVERLAY.clear();
                return out.toString();
            }
            case "quit":
                MC.scheduleStop();
                return "ok";
            default:
                return "error no such step";
        }
    }
}
