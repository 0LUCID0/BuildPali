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
    /** Owner of pack aliases that work only under /bp (packs with {@code "root_commands": false}). */
    public static final String PACK_BP_ONLY_ALIAS_OWNER = "__preset_pack_bp__";
    /** The packs that come inside the mod: the short category names (sel, gen, clip, ...) and WorldEdit's command names. */
    private static final String[] BUILT_IN_PACKS = {"presets/short_names.json", "presets/we_compat.json"};
    private static final PresetPackService INSTANCE = new PresetPackService();

    private final PresetPackManager manager = new PresetPackManager();
    private volatile CommandAliasRegistry aliasRegistry;

    private PresetPackService() {}

    public static PresetPackService getInstance() {
        return INSTANCE;
    }

    public synchronized void init(Path presetsDir, CommandAliasRegistry registry) {
        this.aliasRegistry = registry;
        manager.setModLoaded(net.fabricmc.loader.api.FabricLoader.getInstance()::isModLoaded);
        for (String resource : BUILT_IN_PACKS) manager.addBuiltIn(PresetPackService.class.getClassLoader(), resource);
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
            reg.clearAliases(PACK_BP_ONLY_ALIAS_OWNER);
            for (String owner : new String[]{PACK_ALIAS_OWNER, PACK_BP_ONLY_ALIAS_OWNER}) {
                for (Map.Entry<String, String> e : manager.allEnabledAliases(owner.equals(PACK_ALIAS_OWNER)).entrySet()) {
                    // a player's own alias of the same name wins
                    if (!reg.hasAlias(e.getKey())) {
                        reg.registerAlias(owner, "PresetPack", e.getKey(), e.getValue());
                        reg.publishAliasGlobally(owner, e.getKey());
                    }
                }
            }
        }
        MacroService.getInstance().setPresetMacros(manager.allEnabledMacros());
        dev.buildpali.core.logic.type.KeywordSet.setWordAliases(manager.allEnabledWords());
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

    /** The installed mod that keeps this pack off until someone switches it on; empty when none does. */
    public String offBecauseOf(String name) {
        return manager.offBecauseOf(name);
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

    /** True for a pack that comes inside the mod: it can be disabled, not removed. */
    public boolean isBuiltIn(String name) {
        return manager.isBuiltIn(name);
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
