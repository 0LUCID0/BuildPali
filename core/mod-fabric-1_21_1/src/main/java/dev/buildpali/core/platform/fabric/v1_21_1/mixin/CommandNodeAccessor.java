package dev.buildpali.core.platform.fabric.v1_21_1.mixin;

import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.LiteralCommandNode;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Map;

/** The child maps of a command node: Brigadier can add a command but has no call that removes one (dropped aliases). */
@Mixin(value = CommandNode.class, remap = false)
public interface CommandNodeAccessor<S> {

    @Accessor(value = "children", remap = false)
    Map<String, CommandNode<S>> buildpali$children();

    @Accessor(value = "literals", remap = false)
    Map<String, LiteralCommandNode<S>> buildpali$literals();
}
