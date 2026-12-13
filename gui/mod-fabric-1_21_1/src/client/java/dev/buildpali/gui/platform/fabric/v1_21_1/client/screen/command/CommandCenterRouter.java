package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.command;

import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.SculptModeHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorUiSurface;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ChatScreen;

import java.util.Locale;

/**
 * Routes Command Centre / Command Palette actions cleanly without owo-lib dependencies.
 */
public final class CommandCenterRouter {

    public enum Kind { PANEL, BP, VANILLA, SCULPT_TOGGLE, OPEN_CHAT, NOTHING }

    /** {@code arg}: the panel key, the /bp command without "bp", the vanilla command, or the chat prefill. */
    public record Action(Kind kind, String arg) {}

    private CommandCenterRouter() {}

    public static Action route(String raw) {
        String in = raw == null ? "" : raw.trim();
        if (in.isEmpty()) return new Action(Kind.NOTHING, "");
        String low = in.toLowerCase(Locale.ROOT);
        if (low.startsWith("jump:")) {
            String target = in.substring(5).trim();
            if (target.toLowerCase(Locale.ROOT).startsWith("io|load:")) return bp("schematic load " + target.substring(8).trim());
            return new Action(Kind.PANEL, target.toLowerCase(Locale.ROOT));
        }
        if (in.startsWith("@")) return new Action(Kind.PANEL, in.substring(1).trim().toLowerCase(Locale.ROOT));
        if (low.startsWith("tool:")) return tool(low.substring(5).trim());
        if (low.startsWith("cmd:")) return bp(in.substring(4));
        if (low.startsWith(":tp ")) return new Action(Kind.VANILLA, "tp @s " + in.substring(4).trim());
        if (in.startsWith(">")) return bp(in.substring(1));
        if (in.startsWith("/")) {
            String c = in.substring(1).trim();
            return c.equals("bp") || c.startsWith("bp ") ? bp(c) : new Action(Kind.VANILLA, c);
        }
        return bp(in);
    }

    private static Action bp(String command) {
        String c = command.trim();
        if (c.startsWith("/")) c = c.substring(1).trim();
        if (c.equals("bp")) c = "";
        else if (c.startsWith("bp ")) c = c.substring(3).trim();
        return c.isEmpty() ? new Action(Kind.OPEN_CHAT, "/bp ") : new Action(Kind.BP, c);
    }

    private static Action tool(String name) {
        return switch (name) {
            case "sculpt" -> new Action(Kind.SCULPT_TOGGLE, "");
            case "extrude" -> bp("edit extrude 1 " + lookDirection());
            case "smooth", "raise", "lower" -> bp("tool brush " + name + " 5");
            default -> bp("tool " + name);
        };
    }

    private static String lookDirection() {
        var player = MinecraftClient.getInstance().player;
        if (player == null) return "north";
        if (player.getPitch() < -50) return "up";
        if (player.getPitch() > 50) return "down";
        return player.getHorizontalFacing().asString();
    }

    public static void run(EditorUiSurface screen, Action action) {
        if (action == null) return;
        MinecraftClient client = MinecraftClient.getInstance();
        switch (action.kind()) {
            case PANEL -> {
                if (screen != null) screen.openScreen(action.arg());
            }
            case BP -> GuiEditorPackets.bpCommand(action.arg());
            case VANILLA -> {
                if (client != null && client.getNetworkHandler() != null) {
                    String cmd = action.arg().startsWith("/") ? action.arg().substring(1) : action.arg();
                    client.getNetworkHandler().sendChatCommand(cmd);
                }
            }
            case SCULPT_TOGGLE -> SculptModeHandler.toggle();
            case OPEN_CHAT -> {
                if (client != null) client.setScreen(new ChatScreen(action.arg()));
            }
            case NOTHING -> { }
        }
    }
}
