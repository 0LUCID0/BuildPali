package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.command;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.SculptModeHandler;
import net.minecraft.client.MinecraftClient;

import java.util.Locale;

/**
 * What an entry of the command centre (the header bar's box and its Ctrl+P dropdown) or of the
 * command palette does: open a panel, run a /bp command, run a vanilla command, or toggle sculpt
 * mode. One table for both, which had drifted apart: the header sent its {@code cmd:} and
 * {@code tool:} entries as /bp words no command takes, and the palette sent /bp sculpt and
 * /bp extrude, neither of which exists.
 *
 * <p>Entries: {@code jump:<panel>} and {@code @<panel>} open a panel ({@code jump:io|load:<name>}
 * loads that schematic), {@code tool:<name>} a tool, {@code cmd:<command>} and {@code >command} a
 * /bp command, {@code :tp x y z} teleports, {@code /command} runs it as typed, anything else is a
 * /bp command.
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
            if (target.toLowerCase(Locale.ROOT).startsWith("io|load:")) return bp("schem load " + target.substring(8).trim());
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

    /** A /bp line with its "bp " taken off; with nothing left, chat opens on "/bp ". */
    private static Action bp(String command) {
        String c = command.trim();
        if (c.startsWith("/")) c = c.substring(1).trim();
        if (c.equals("bp")) c = "";
        else if (c.startsWith("bp ")) c = c.substring(3).trim();
        return c.isEmpty() ? new Action(Kind.OPEN_CHAT, "/bp ") : new Action(Kind.BP, c);
    }

    /** Sculpt mode (the V key), the selection pulled out a block the way you look, the terrain brushes. */
    private static Action tool(String name) {
        return switch (name) {
            case "sculpt" -> new Action(Kind.SCULPT_TOGGLE, "");
            case "extrude" -> bp("edit extrude 1 " + lookDirection());
            case "smooth", "raise", "lower" -> bp("brush " + name + " 5");
            default -> bp("tool " + name);
        };
    }

    /** up or down when the player looks steeply, else the horizontal way they face. */
    private static String lookDirection() {
        var player = MinecraftClient.getInstance().player;
        if (player == null) return "north";
        if (player.getPitch() < -50) return "up";
        if (player.getPitch() > 50) return "down";
        return player.getHorizontalFacing().asString();
    }

    public static void run(BuildPaliOwoMainScreen screen, Action action) {
        if (screen == null || action == null) return;
        switch (action.kind()) {
            case PANEL -> screen.openOwoPanelScreen(action.arg());
            case BP -> screen.sendPaletteCommand("bp " + action.arg());
            case VANILLA -> screen.sendPaletteCommand(action.arg());
            case SCULPT_TOGGLE -> SculptModeHandler.toggle();
            case OPEN_CHAT -> screen.openChatWithPrefill(action.arg());
            case NOTHING -> { }
        }
    }
}
