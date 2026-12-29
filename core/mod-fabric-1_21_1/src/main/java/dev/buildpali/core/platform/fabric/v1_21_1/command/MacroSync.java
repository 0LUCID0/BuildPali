package dev.buildpali.core.platform.fabric.v1_21_1.command;

import dev.buildpali.core.logic.command.macro.MacroStep;
import dev.buildpali.core.platform.fabric.v1_21_1.network.SelectionCustomPayloads;
import dev.buildpali.core.platform.fabric.v1_21_1.service.macro.MacroService;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.ArrayList;
import java.util.List;

/**
 * Shows a player's editor the macros they can play: all on join, then each change. The editor keeps none of its own; it
 * changes them with the same commands a player types.
 */
public final class MacroSync {

    private MacroSync() {}

    public static void sendAll(ServerPlayerEntity player) {
        if (!sendNames(player)) return;
        String id = player.getUuidAsString();
        MacroService macros = MacroService.getInstance();
        macros.shared(id).forEach((name, steps) -> send(player, name, steps));
        macros.own(id).forEach((name, steps) -> send(player, name, steps));
    }

    /** Macro {@code name} came, went or has other steps. */
    public static void sendChanged(ServerPlayerEntity player, String name) {
        if (!sendNames(player)) return;
        List<MacroStep> steps = MacroService.getInstance().steps(player.getUuidAsString(), name);
        if (steps != null) send(player, name, steps);
    }

    /** The recording began, grew or ended. */
    public static void sendRecording(ServerPlayerEntity player) {
        if (!sendNames(player)) return;
        MacroService.Recording now = MacroService.getInstance().recording(player.getUuidAsString());
        if (now != null) send(player, "", now.steps());
    }

    /** Which macros there are ("own TAB name", "shared TAB name") and what is being recorded ("recording TAB name"). */
    private static boolean sendNames(ServerPlayerEntity player) {
        if (!ServerPlayNetworking.canSend(player, SelectionCustomPayloads.MACRO_LIST_ID)) return false;
        String id = player.getUuidAsString();
        MacroService macros = MacroService.getInstance();
        List<String> rows = new ArrayList<>();
        MacroService.Recording now = macros.recording(id);
        if (now != null) rows.add("recording\t" + now.name());
        macros.own(id).keySet().forEach(name -> rows.add("own\t" + name));
        macros.shared(id).keySet().forEach(name -> rows.add("shared\t" + name));
        ServerPlayNetworking.send(player, new SelectionCustomPayloads.MacroListPayload(rows));
        return true;
    }

    private static void send(ServerPlayerEntity player, String name, List<MacroStep> steps) {
        ServerPlayNetworking.send(player, new SelectionCustomPayloads.MacroStepsPayload(name, MacroStep.written(steps)));
    }
}
