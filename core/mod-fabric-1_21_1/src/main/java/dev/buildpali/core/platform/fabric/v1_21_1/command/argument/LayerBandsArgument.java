package dev.buildpali.core.platform.fabric.v1_21_1.command.argument;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import dev.buildpali.core.logic.command.worldedit.selection.LayerBands;
import net.minecraft.text.Text;

/** Reads layer pairs as one argument so the normal mask and box options can follow them. */
public final class LayerBandsArgument implements ArgumentType<String> {
    @Override
    public String parse(StringReader reader) throws CommandSyntaxException {
        int start = reader.getCursor();
        try {
            reader.setCursor(LayerBands.read(reader.getString(), start).end);
            return reader.getString().substring(start, reader.getCursor());
        } catch (IllegalArgumentException invalid) {
            throw new SimpleCommandExceptionType(Text.translatable("msg.arg.layer_band")).createWithContext(reader);
        }
    }
}
