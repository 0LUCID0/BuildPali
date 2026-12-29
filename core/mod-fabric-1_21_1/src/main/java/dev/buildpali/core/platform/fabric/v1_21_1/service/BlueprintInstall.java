package dev.buildpali.core.platform.fabric.v1_21_1.service;

import dev.buildpali.core.platform.fabric.v1_21_1.service.clipboard.ClipboardEngine;
import java.util.function.Predicate;
import dev.buildpali.core.platform.fabric.v1_21_1.service.system.PermissionService;

import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.SchematicManagerState;
import net.minecraft.server.network.ServerPlayerEntity;

/**
 * Axiom's Clipboard Installation: a blueprint share code (made by {@code /bp schematic code}) that
 * the editor found on the OS clipboard, installed into the library's {@code installed/} folder
 * and made the player's clipboard.
 */
public final class BlueprintInstall {

    /** Most blocks an installed blueprint may hold. */
    public static final int MAX_BLOCKS = 500_000;

    private BlueprintInstall() {}

    public static void install(ServerPlayerEntity player, String code) {
        if (!PermissionService.hasPermission(player.getCommandSource(), "buildpali.schematic", 2)) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("error.no_permission"), false);
            return;
        }
        ClipboardEngine.inTurn(player, () -> {
            installNow(player, code);
            return 1;
        });
    }

    private static void installNow(ServerPlayerEntity player, String code) {
        try {
            SchematicManagerState.Decoded decoded = SchematicManagerState.decodeCode(code);
            int blocks = decoded.clipboard().getBlockCount();
            if (blocks == 0 || blocks > MAX_BLOCKS) {
                player.sendMessage(BuildPaliCoreFabricMod.msg("msg.error", "message", BuildPaliCoreFabricMod.getLocalizedString("msg.blueprint.bad_size", "blocks", blocks, "max", MAX_BLOCKS)), false);
                return;
            }
            String name = freeName("installed/" + decoded.name(), SchematicManagerState.getSchematicManager()::exists);
            SchematicManagerState.getSchematicManager().save(decoded.clipboard(), name);
            BuildPaliCoreFabricMod.setPlayerClipboard(player.getUuidAsString(), decoded.clipboard());
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.schem.installed",
                "name", name, "blocks", String.valueOf(blocks)), false);
        } catch (Exception e) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.error", "message", BuildPaliCoreFabricMod.getLocalizedString("msg.blueprint.failed", "detail", e)), false);
        }
    }

    /** The library is everybody's: another blueprint of the same name keeps its file, and this one gets a number. */
    static String freeName(String name, Predicate<String> taken) {
        String free = name;
        for (int n = 2; taken.test(free); n++) free = name + "-" + n;
        return free;
    }
}
