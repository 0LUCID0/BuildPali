package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;
import java.util.Collections;
import java.util.concurrent.CopyOnWriteArrayList;


import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Central registry for help data (categories, commands, examples).
 * Extracted from HelpCommands to keep rendering logic lean.
 */
public final class HelpRegistry {
    private HelpRegistry() {}

// ==================== Data Models ====================

    public record CommandHelp(String name, String description) {
        public static Builder builder(String name) { return new Builder(name); }

        public static class Builder {
            private final String name;
            private String description = "";

            public Builder(String name) { this.name = name; }
            public Builder desc(String d) { this.description = d; return this; }
            public CommandHelp build() { return new CommandHelp(name, description); }
        }
    }

    public record CategoryHelp(
        String description,
        String[] examples,
        List<CommandHelp> commands,
        Map<String, CategoryHelp> subCategories
    ) {
        public static Builder builder() { return new Builder(); }

        public static class Builder {
            private String description = "";
            private final List<String> examples = new ArrayList<>();
            private final List<CommandHelp> commands = new ArrayList<>();
            private final Map<String, CategoryHelp> subCategories = new LinkedHashMap<>();

            public Builder desc(String d) { this.description = d; return this; }
            public Builder example(String... ex) { this.examples.addAll(List.of(ex)); return this; }
            public Builder cmd(CommandHelp cmd) { this.commands.add(cmd); return this; }
            public Builder cmd(String name, String desc) {
                this.commands.add(new CommandHelp(name, desc));
                return this;
            }
            /**
             * A group's name is its address (/bp help near filling): never a command's name, or that command's help
             * can't be asked for — unless the group is the command's own family (history selection: selection undo, selection redo).
             */
            public Builder sub(String name, CategoryHelp sub) { this.subCategories.put(name, sub); return this; }
            public CategoryHelp build() {
                return new CategoryHelp(description, examples.toArray(String[]::new), commands, subCategories);
            }
        }
    }

    /**
     * What comes before a command, after it, and beside it: help addresses of commands ("selection pos1"), or of a group or a
     * category when any command in it will do ("selection": a selection, however it's made; "brush manage": size, mask...).
     */
    public record Flow(List<String> prev, List<String> next, List<String> related) {}

    // ==================== Help Data Registry ====================

    public static final Map<String, CategoryHelp> CATEGORY_HELP = Collections.synchronizedMap(new LinkedHashMap<>());
    public static final List<String> MAIN_CATEGORIES = new CopyOnWriteArrayList<>();

    /**
     * Flows by help address. A command's are its own; a group's or category's go to every command inside it ("edit":
     * before it, sel; after it, history undo). A link between two commands shows on both pages — after on one, before
     * on the other; beside on both — so each is written once. Addresses are what /bp help takes, in full ("system macro
     * record", not "macro record"); help.covers_every_command fails on one that isn't a page.
     */
    public static final Map<String, Flow> FLOWS = Collections.synchronizedMap(new LinkedHashMap<>());

    static {
        // Register default main categories (core only)
        MAIN_CATEGORIES.addAll(List.of(
            "selection", "edit", "clipboard", "shape", "generate", "tool", "near", "world", "mask", "navigate", "history", "system"
        ));

        // Populate registry with core categories
        CATEGORY_HELP.putAll(HelpDefaultCategories.build());
        HelpFlowRegistry.registerFlows();
    }

    /** Adds to the flow at {@code address}. */
    public static FlowBuilder flow(String address) { return new FlowBuilder(address); }

    public static final class FlowBuilder {
        private final String address;

        private FlowBuilder(String address) { this.address = address; }

        public FlowBuilder prev(String... targets) { return add(targets, 0); }
        public FlowBuilder next(String... targets) { return add(targets, 1); }
        public FlowBuilder related(String... targets) { return add(targets, 2); }

        private FlowBuilder add(String[] targets, int which) {
            Flow f = FLOWS.getOrDefault(address, new Flow(List.of(), List.of(), List.of()));
            List<List<String>> lists = List.of(new ArrayList<>(f.prev()), new ArrayList<>(f.next()), new ArrayList<>(f.related()));
            lists.get(which).addAll(List.of(targets));
            FLOWS.put(address, new Flow(List.copyOf(lists.get(0)), List.copyOf(lists.get(1)), List.copyOf(lists.get(2))));
            return this;
        }
    }

    public static void registerCategory(String name, CategoryHelp help, boolean isMain) {
        String lower = name.toLowerCase(Locale.ROOT);
        CATEGORY_HELP.put(lower, help);
        if (isMain && !MAIN_CATEGORIES.contains(lower)) {
            MAIN_CATEGORIES.add(lower);
        }
    }
}
