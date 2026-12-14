package dev.buildpali.core.platform.fabric.v1_21_1.mixin;

import net.fabricmc.loader.api.FabricLoader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

/**
 * Which of BuildPali's mixins apply beside other mods that replace the same game code. Moonrise replaces the chunk
 * loading manager's player code (sendWatchPackets merged into its own): the vanilla camera mixin cannot apply there
 * (it failed with an error each launch) and its Moonrise counterpart takes over; without Moonrise, the counterpart
 * has nothing to apply to.
 */
public final class BuildPaliMixinPlugin implements IMixinConfigPlugin {

    private static boolean moonrise() {
        return FabricLoader.getInstance().isModLoaded("moonrise");
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (mixinClassName.endsWith(".ServerChunkLoadingManagerCameraMixin")) return !moonrise();
        if (mixinClassName.endsWith(".ChunkHolderUpdatesAccessor")) return !moonrise();
        if (mixinClassName.endsWith(".MoonriseCameraMixin")) return moonrise();
        return true;
    }

    @Override public void onLoad(String mixinPackage) { }
    @Override public String getRefMapperConfig() { return null; }
    @Override public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) { }
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) { }
    @Override public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) { }
}
