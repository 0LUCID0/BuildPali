package dev.buildpali.gui.platform.fabric.v1_21_1.client.mixin;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.InputGate;
import net.fabricmc.loader.api.FabricLoader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

/**
 * Leaves out the GUI mixins another mod makes pointless or impossible. Sodium overwrites WorldRenderer.setupTerrain
 * (its renderer draws round the camera itself), and a redirect into an overwritten method is an error the game
 * doesn't start past, optional or not: with Sodium, WorldRendererCameraCentreMixin isn't applied.
 */
public final class GuiMixinPlugin implements IMixinConfigPlugin {

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (mixinClassName.endsWith(".HarnessWindowMixin")) return InputGate.harnessRequested();
        // the speed bench's byte count encodes every packet sent: only in a bench run
        if (mixinClassName.endsWith(".ServerPacketBytesMixin")) {
            return Boolean.getBoolean("buildpali.editorTest.bench") || Boolean.getBoolean("buildpali.editorTest.bench_fresh");
        }
        if (mixinClassName.endsWith(".WorldRendererCameraCentreMixin")) return !FabricLoader.getInstance().isModLoaded("sodium");
        return true;
    }

    @Override public void onLoad(String mixinPackage) { }
    @Override public String getRefMapperConfig() { return null; }
    @Override public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) { }
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) { }
    @Override public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) { }
}
