package dev.buildpali.core.platform.fabric.v1_21_1.service.system;

import dev.buildpali.core.platform.fabric.v1_21_1.service.Placement;
import dev.buildpali.core.platform.fabric.v1_21_1.service.ToolTrace;
import dev.buildpali.core.platform.fabric.v1_21_1.service.selection.SelectionService;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import dev.buildpali.core.logic.history.SnapshotManager;
import dev.buildpali.core.platform.fabric.v1_21_1.util.PlacementPhysics;
import dev.buildpali.core.platform.fabric.v1_21_1.util.SideEffects;
import net.minecraft.registry.Registries;

/**
 * {@code /bp system report} — WorldEdit's /we report: what someone helping you needs, in one
 * file under {@code buildpali/reports/}: versions, Java and memory, the loaded mods,
 * BuildPali's settings, and the caller's editing state (selection, placement, trace, brushes).
 */
public final class SysReport {

    private SysReport() {}

    public static int write(ServerCommandSource source) {
        StringBuilder r = new StringBuilder();
        FabricLoader loader = FabricLoader.getInstance();
        r.append("BuildPali report ").append(LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)).append("\n\n");
        r.append("== Versions\n");
        r.append("minecraft: ").append(version(loader, "minecraft")).append('\n');
        r.append("fabric loader: ").append(version(loader, "fabricloader")).append('\n');
        r.append("buildpali-core: ").append(version(loader, "buildpali-core")).append('\n');
        r.append("buildpali-gui: ").append(version(loader, "buildpali-gui")).append('\n');
        r.append("java: ").append(System.getProperty("java.version")).append(" (").append(System.getProperty("java.vendor")).append(")\n");
        r.append("os: ").append(System.getProperty("os.name")).append(' ').append(System.getProperty("os.version")).append('\n');
        Runtime rt = Runtime.getRuntime();
        r.append("memory: ").append((rt.totalMemory() - rt.freeMemory()) >> 20).append(" MB used of ").append(rt.maxMemory() >> 20).append(" MB\n");
        r.append("dedicated server: ").append(source.getServer().isDedicated()).append('\n');
        r.append("\n== Mods (").append(loader.getAllMods().size()).append(")\n");
        loader.getAllMods().stream()
            .sorted(Comparator.comparing(m -> m.getMetadata().getId()))
            .filter(m -> !m.getMetadata().getId().startsWith("fabric-") || m.getMetadata().getId().equals("fabric-api"))
            .forEach(m -> r.append(m.getMetadata().getId()).append(' ').append(m.getMetadata().getVersion().getFriendlyString()).append('\n'));

        var config = BuildPaliCoreFabricMod.getConfig();
        if (config != null) {
            r.append("\n== Settings\n");
            r.append("wand item: ").append(config.getWandItemId()).append('\n');
            r.append("navigate wand item: ").append(config.getNavWandItemId()).append('\n');
            r.append("ray trace distance: ").append(config.getRayTraceDistance()).append('\n');
            r.append("history: ").append(config.getHistoryPersistenceMode()).append(", max ").append(config.getHistoryMaxSize())
                .append(", undo ").append(config.getHistoryMaxUndoCount()).append('\n');
            r.append("tick time budget: ").append(config.getTickTimeBudgetMs()).append(" ms\n");
            r.append("clipboard max blocks: ").append(config.getClipboardMaxBlocks()).append('\n');
            r.append("max selection volume: ").append(config.getMaxSelectionVolume()).append('\n');
        }

        ServerPlayerEntity player = source.getPlayer();
        if (player != null) {
            String id = player.getUuidAsString();
            r.append("\n== You (").append(player.getName().getString()).append(")\n");
            r.append("position: ").append(player.getBlockPos().toShortString()).append(" in ").append(player.getWorld().getRegistryKey().getValue()).append('\n');
            SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(id);
            if (sel != null && sel.isComplete()) {
                BlockPos3i a = sel.getMin(), b = sel.getMax();
                r.append("selection: ").append(a).append(" to ").append(b).append('\n');
            } else {
                r.append("selection: none\n");
            }
            r.append("placement: ").append(Placement.describe(player)).append('\n');
            r.append("long-range clicks: range ").append(ToolTrace.range(player)).append(", trace mask ")
                .append(ToolTrace.mask(player) == null ? "none" : ToolTrace.mask(player)).append('\n');
            r.append("physics: ").append(PlacementPhysics.isEnabled(id) ? "on" : "off")
                .append(" (side effects: ").append(SideEffects.of(id).describe()).append(")\n");
            var brushes = BuildPaliCoreFabricMod.getBrushManager();
            if (brushes != null) {
                var held = Registries.ITEM.getId(player.getMainHandStack().getItem()).toString();
                var brush = brushes.getPlayerBrush(id, held);
                r.append("brush on ").append(held).append(": ").append(brush == null ? "none" : brush.getDisplayName()).append('\n');
            }
            r.append("snapshots: ").append(SnapshotManager.list(id).size()).append('\n');
        }

        try {
            Path dir = loader.getGameDir().resolve("buildpali").resolve("reports");
            Files.createDirectories(dir);
            Path file = dir.resolve("report-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")) + ".txt");
            Files.writeString(file, r.toString(), StandardCharsets.UTF_8);
            String shown = loader.getGameDir().relativize(file).toString().replace('\\', '/');
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.sys.report.written", "file", shown), false);
            return 1;
        } catch (IOException e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.sys.report.failed", "error", e));
            return 0;
        }
    }

    private static String version(FabricLoader loader, String modId) {
        return loader.getModContainer(modId).map(ModContainer::getMetadata).map(m -> m.getVersion().getFriendlyString()).orElse("-");
    }
}
