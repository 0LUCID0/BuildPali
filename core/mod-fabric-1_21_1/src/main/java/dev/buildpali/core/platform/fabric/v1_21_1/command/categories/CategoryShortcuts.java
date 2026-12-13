package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.tree.CommandNode;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;

/**
 * The one list of short category names typed often inside /bp ({@code gen} for {@code generate}, ...), each a
 * redirect to the full-named node with no command or arguments of its own (COMMAND_STRUCTURE_DESIGN rule 7).
 */
public final class CategoryShortcuts {

    private CategoryShortcuts() {}

    /** Short name to full category name, in the order help lists them. */
    public static final Map<String, String> SHORT_TO_FULL;
    static {
        Map<String, String> m = new LinkedHashMap<String, String>();
        m.put("sel", "selection");
        m.put("gen", "generate");
        m.put("clip", "clipboard");
        m.put("schem", "schematic");
        m.put("sys", "system");
        m.put("nav", "navigate");
        SHORT_TO_FULL = Collections.unmodifiableMap(m);
    }

    /** Adds each shortcut under /bp as a redirect to its category, with the category's permission check. */
    public static void mount(CommandDispatcher<ServerCommandSource> dispatcher) {
        CommandNode<ServerCommandSource> bp = dispatcher.getRoot().getChild("bp");
        if (bp == null) return;
        for (Map.Entry<String, String> e : SHORT_TO_FULL.entrySet()) {
            CommandNode<ServerCommandSource> target = bp.getChild(e.getValue());
            if (target == null || bp.getChild(e.getKey()) != null) continue;
            bp.addChild(CommandManager.literal(e.getKey()).requires(target.getRequirement()).redirect(target).build());
        }
    }
}
