package dev.buildpali.core.platform.fabric.v1_21_1.service.macro;

import dev.buildpali.core.logic.command.alias.CommandAliasRegistry;
import dev.buildpali.core.logic.preset.PresetPack;
import dev.buildpali.core.logic.preset.PresetPackCodec;
import dev.buildpali.core.logic.preset.PresetPackManager;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Server runtime service managing unified {@link PresetPack} bundles under
 * {@code config/buildpali/presets/*.json} and bridging their patterns/masks into
 * {@link ArgsService}, aliases into {@link CommandAliasRegistry}, and macros into
 * {@link MacroService}.
 */
public final class PresetPackService {

    public static final String PACK_ALIAS_OWNER = "__preset_pack__";
    private static final PresetPackService INSTANCE = new PresetPackService();

    private final PresetPackManager manager = new PresetPackManager();
    private volatile CommandAliasRegistry aliasRegistry;

    private PresetPackService() {}

    public static PresetPackService getInstance() {
        return INSTANCE;
    }

    public synchronized void init(Path presetsDir, CommandAliasRegistry registry) {
        this.aliasRegistry = registry;
        manager.loadDirectory(presetsDir);
        syncRuntimeBindings();
    }

    public synchronized void reload() {
        if (manager.getPresetsDir() != null) {
            manager.loadDirectory(manager.getPresetsDir());
        }
        syncRuntimeBindings();
    }

    public synchronized void syncRuntimeBindings() {
        Map<String, String> arguments = manager.allEnabledPatterns();
        arguments.putAll(manager.allEnabledMasks());
        ArgsService.setPresetLookup(arguments::get);
        ArgsService.setPresetListSupplier(() -> arguments);
        CommandAliasRegistry reg = this.aliasRegistry != null ? this.aliasRegistry : BuildPaliCoreFabricMod.getAliasRegistry();
        if (reg != null) {
            reg.clearAliases(PACK_ALIAS_OWNER);
            Map<String, String> packAliases = manager.allEnabledAliases();
            for (Map.Entry<String, String> e : packAliases.entrySet()) {
                // Register into PACK_ALIAS_OWNER only if not already provided by legacy loader or user
                if (!reg.hasAlias(e.getKey())) {
                    reg.registerAlias(PACK_ALIAS_OWNER, "PresetPack", e.getKey(), e.getValue());
                    reg.publishAliasGlobally(PACK_ALIAS_OWNER, e.getKey());
                }
            }
        }
        MacroService.getInstance().setPresetMacros(manager.allEnabledMacros());
    }

    public List<PresetPack> listPacks() {
        return manager.listPacks();
    }

    public PresetPack getPack(String name) {
        return manager.getPack(name);
    }

    public boolean isEnabled(String name) {
        return manager.isEnabled(name);
    }

    public boolean setEnabled(String name, boolean enabled) {
        boolean ok = manager.setEnabled(name, enabled);
        if (ok) {
            syncRuntimeBindings();
        }
        return ok;
    }

    public PresetPackManager.ImportResult importPack(String json, String fallbackName, boolean overwrite) {
        PresetPack pack = PresetPackCodec.decode(json, fallbackName);
        if (pack == null) {
            return new PresetPackManager.ImportResult(false, false, List.of(), 0, null);
        }
        PresetPackManager.ImportResult res = manager.importPack(pack, overwrite);
        if (res.imported) syncRuntimeBindings();
        return res;
    }

    public boolean removePack(String name) {
        boolean ok = manager.removePack(name);
        if (ok) syncRuntimeBindings();
        return ok;
    }

    public Path getPresetsDir() {
        return manager.getPresetsDir();
    }

    /** Builds a {@link PresetPack} from a player's current patterns/aliases/macros and saves it into presets dir. */
    public PresetPackManager.ImportResult exportFromPlayer(String playerId, String packName, Set<String> types) {
        String id = PresetPackManager.sanitizePackId(packName);
        if (id.isEmpty()) id = "export_" + (System.currentTimeMillis() / 1000L);
        PresetPack pack = new PresetPack(id, "");

        boolean all = types == null || types.isEmpty() || types.contains("all");
        if (all || types.contains("patterns")) {
            pack.setPatterns(ArgsService.getInstance().listPlayerArgs(playerId));
        }
        if (all || types.contains("masks")) {
            // Masks stored in active preset packs owned or matching packName can be included if present
            PresetPack existing = manager.getPack(id);
            if (existing != null && !existing.getMasks().isEmpty()) {
                pack.setMasks(existing.getMasks());
            }
        }
        if (all || types.contains("aliases")) {
            CommandAliasRegistry reg = BuildPaliCoreFabricMod.getAliasRegistry();
            if (reg != null) {
                pack.setAliases(reg.getAliasesByOwnerView(playerId));
            }
        }
        if (all || types.contains("macros")) {
            Map<String, List<String>> playerMacros = MacroService.getInstance().getAllPlayerMacros().get(playerId);
            if (playerMacros != null) {
                pack.setMacros(playerMacros);
            }
        }
        PresetPackManager.ImportResult res = manager.importPack(pack, true);
        if (res.imported) syncRuntimeBindings();
        return res;
    }
}
