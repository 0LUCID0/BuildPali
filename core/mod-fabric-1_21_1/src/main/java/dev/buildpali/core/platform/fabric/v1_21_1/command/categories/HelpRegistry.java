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
             * A group's name is its address (/bp help util filling): never a command's name, or that command's help
             * can't be asked for — unless the group is the command's own family (history sel: sel undo, sel redo).
             */
            public Builder sub(String name, CategoryHelp sub) { this.subCategories.put(name, sub); return this; }
            public CategoryHelp build() {
                return new CategoryHelp(description, examples.toArray(String[]::new), commands, subCategories);
            }
        }
    }

    /**
     * What comes before a command, after it, and beside it: help addresses of commands ("sel pos1"), or of a group or a
     * category when any command in it will do ("sel": a selection, however it's made; "brush manage": size, mask...).
     */
    public record Flow(List<String> prev, List<String> next, List<String> related) {}

    // ==================== Help Data Registry ====================

    public static final Map<String, CategoryHelp> CATEGORY_HELP = Collections.synchronizedMap(new LinkedHashMap<>());
    public static final List<String> MAIN_CATEGORIES = new CopyOnWriteArrayList<>();

    /**
     * Flows by help address. A command's are its own; a group's or category's go to every command inside it ("edit":
     * before it, sel; after it, history undo). A link between two commands shows on both pages — after on one, before
     * on the other; beside on both — so each is written once. Addresses are what /bp help takes, in full ("sys macro
     * record", not "macro record"); help.covers_every_command fails on one that isn't a page.
     */
    public static final Map<String, Flow> FLOWS = Collections.synchronizedMap(new LinkedHashMap<>());

    static {
        // Register default main categories (core only)
        MAIN_CATEGORIES.addAll(List.of(
            "sel", "edit", "clip", "shape", "gen", "tool", "util", "nav", "history", "sys"
        ));

        // Populate registry with core categories
        CATEGORY_HELP.putAll(buildHelpRegistry());
        buildFlows();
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

    private static void buildFlows() {
        // ---- sel: how a selection is made and changed; most of what follows needs one
        flow("sel wand").next("sel pos1", "sel pos2").related("tool selwand", "sel toggleeditwand");
        flow("sel pos1").next("sel pos2").related("sel hpos1");
        flow("sel pos2").next("edit", "clip copy", "sel adjust").related("sel hpos2");
        flow("sel hpos1").next("sel hpos2");
        flow("sel hpos2").next("edit", "clip copy");
        flow("sel adjust").prev("sel basic").next("edit", "clip copy");
        flow("sel expand").related("sel contract", "sel expandvert");
        flow("sel inset").related("sel outset");
        flow("sel trim").related("sel contract");
        flow("sel chunk").next("edit", "clip copy").related("sel chunkinfo", "sel listchunks");
        flow("sel info").related("sel size", "sel regions");
        flow("sel undo").next("sel redo").related("history sel");
        flow("sel clear").related("sel undo");
        flow("sel store").next("sel regions").related("sel union");
        flow("sel regions").next("sel delregion", "sel clearregions");
        flow("sel union").related("sel intersect", "sel subtract", "sel mode");
        flow("sel lasso").related("sel lasso3d");
        flow("sel lasso3d").related("sel lasso");
        flow("sel face").next("edit", "clip copy").related("sel fuzzy");
        flow("sel lasso add").next("sel lasso finish");
        flow("sel lasso finish").next("edit", "clip copy");
        flow("sel lasso3d add").next("sel lasso3d finish");
        flow("sel lasso3d finish").next("edit", "clip copy");
        for (String s : new String[]{"sphere", "cyl", "ellipsoid", "fuzzy", "grow"}) flow("sel " + s).next("edit", "clip copy");
        flow("sel sphere").related("sel cyl", "sel ellipsoid");
        flow("sel fuzzy").related("sel grow");

        // ---- edit: on the selection, undone like any edit
        flow("edit").prev("sel").next("history undo");
        flow("edit set").related("edit replace", "pattern");
        flow("edit replace").related("edit swap", "edit remap", "mask", "pattern");
        flow("edit swap").related("edit remap");
        flow("edit walls").related("edit faces", "edit outline");
        flow("edit faces").related("edit hollow");
        flow("edit line").related("brush line");
        flow("edit smooth").related("edit naturalize", "edit snowsmooth", "brush smooth");
        flow("edit naturalize").related("edit overlay", "edit green");
        flow("edit overlay").related("edit lay");
        flow("edit flora").related("edit forest", "shape flora");
        flow("edit forest").related("shape forest", "gen tree");
        flow("edit snow").related("edit thaw", "edit snowsmooth");
        flow("edit move").related("edit stack", "edit clone", "clip cut");
        flow("edit stack").related("edit clone");
        flow("edit rotate").related("edit flip", "clip rotate");
        flow("edit flip").related("clip flip");
        flow("edit extrude").related("edit move");
        flow("edit regen").related("gen");
        flow("edit fall").related("brush gravity");
        flow("edit air").related("edit set");
        flow("edit fixblocks").related("edit update");
        flow("edit light").related("util lighting");
        flow("edit deform").related("gen deform", "brush deform");

        // ---- clip: copy or cut the selection, turn it, paste it
        flow("clip copy").prev("sel").next("clip paste", "clip transform", "schem save", "brush clipboard").related("clip lazycopy", "clip cut");
        flow("clip lazycopy").prev("sel").next("clip paste");
        flow("clip cut").prev("sel").next("clip paste").related("edit move");
        flow("clip paste").prev("schem load").next("history undo").related("clip info");
        flow("clip transform").prev("clip copy").next("clip paste");
        flow("clip rotate").related("edit rotate");
        flow("clip flip").related("edit flip");
        flow("clip scale").prev("clip copy").next("clip paste").related("clip rotate");
        flow("clip apply").prev("clip copy").next("clip paste");
        flow("clip info").related("clip history", "clip slots");
        flow("clip clear").related("schem clear");
        flow("clip history").related("history clip");
        flow("clip history undo").next("clip history redo");
        flow("clip save").prev("clip copy").next("clip load").related("clip slots", "schem save");
        flow("clip load").next("clip paste").related("schem load");
        flow("clip slots").next("clip load", "clip delete");
        flow("clip share").prev("clip copy").related("schem code");

        // ---- history
        flow("history undo").next("history redo").related("history list", "history info");
        flow("history list").next("history undo").related("history find");
        flow("history find").next("history rollback");
        flow("history rollback").next("history undo").related("history rerun");
        flow("history rerun").next("history undo").related("history rollback");
        flow("history clear").related("history clearall");
        flow("history block").related("history undo");
        flow("history sel undo").next("history sel redo").related("sel undo");
        flow("history sel clear").related("sel clear");
        flow("history clip").related("clip history");
        flow("history clip undo").next("history clip redo");
        flow("history brush").related("brush history");
        flow("history brush undo").next("history brush redo");
        flow("history branches").next("history switch", "history branch");
        flow("history snapshot").next("history snapshots", "history restore");
        flow("history snapshots").next("history restore", "history delsnap");
        flow("history snap").related("history snapshots");
        flow("history tz").related("history snap");
        flow("history distr").related("util distr");

        // ---- shape: placed where you stand, undone like an edit
        flow("shape").next("history undo");
        flow("shape sphere").related("brush sphere", "sel sphere");
        flow("shape cylinder").related("shape cyl", "brush cyl");
        flow("shape cuboid").related("edit set");
        flow("shape circle").related("brush circle");
        flow("shape ellipsoid").related("sel ellipsoid");
        flow("shape pyramid").related("shape cone");
        flow("shape dome").related("shape sphere");
        flow("shape forest").related("edit forest");
        flow("shape flora").related("edit flora", "shape pumpkins");

        // ---- object: scan the world into objects, pick one, change it
        flow("object scan").next("object list", "object select").related("object analyze");
        flow("object list").next("object select");
        flow("object select").next("object info", "object move", "object rotate", "object flip", "object clone", "object delete",
            "object replace").related("object target", "object deselect");
        flow("object next").related("object prev", "object select");
        flow("object target").related("object next");
        flow("object recipe").related("object analyze");

        // ---- gen
        for (String g : new String[]{"maze", "generate", "generatebiome", "heightmap", "layers"}) flow("gen " + g).prev("sel");
        for (String g : new String[]{"maze", "generate", "generatebiome", "heightmap", "layers", "image", "feature", "structure",
                "surface", "blob", "ores", "tree", "ore", "noise", "caves", "recipe"}) {
            flow("gen " + g).next("history undo");
        }
        flow("gen generate").related("gen generatebiome", "util calc");
        flow("gen generatebiome").related("util setbiome");
        flow("gen image").related("gen heightmap", "brush image");
        flow("gen heightmap").related("brush heightmap");
        flow("gen feature").related("gen structure", "tool featureplacer");
        flow("gen structure").related("tool structureplacer");
        flow("gen tree").related("tool tree", "edit forest");
        flow("gen ore").related("gen ores");
        flow("gen caves").related("gen noise");
        flow("gen curve").related("brush spline");
        flow("gen curve waypoint").next("gen curve run").related("gen curve list", "gen curve clear");
        flow("gen curve run").next("history undo");
        flow("gen deform").next("history undo").related("brush deform", "edit deform");

        // ---- schem: the clipboard kept as files
        flow("schem save").prev("clip copy").next("schem list").related("clip save", "schem export");
        flow("schem list").next("schem load", "schem paste", "schem delete", "schem move");
        flow("schem load").next("clip paste").related("schem paste", "schem loadall");
        flow("schem paste").next("history undo");
        flow("schem loadall").next("clip paste", "brush clipboard").related("schem unload");
        flow("schem clear").related("schem unload");
        flow("schem code").prev("clip copy").related("clip share");
        flow("schem export").prev("clip copy").related("schem formats");
        flow("schem materials").related("util count", "util distr");
        flow("schem snapshot list").next("schem snapshot use");
        flow("schem snapshot use").next("schem restore");
        flow("schem verify start").next("schem verify status", "schem verify stop");

        // ---- tool: a job bound to the item in hand
        flow("tool selwand").next("sel pos1", "sel pos2").related("sel wand", "tool farwand");
        flow("tool farwand").next("sel pos1", "sel pos2");
        flow("tool navwand").next("nav jumpto", "nav thru");
        flow("tool repl").related("tool cycler", "tool lrbuild");
        flow("tool flood").related("tool repl");
        flow("tool featureplacer").related("gen feature");
        flow("tool structureplacer").related("gen structure");
        flow("tool target").related("tool targetoffset", "tool range", "tool tracemask");
        flow("tool stacker").related("edit stack");
        flow("tool tree").related("tool deltree", "gen tree");
        flow("tool blockinfo").related("tool inspect");
        flow("tool bind").next("tool info", "tool unbind").related("tool list");
        flow("tool none").related("tool unbind", "brush none");
        flow("tool info").related("tool list");
        flow("tool superpickaxe").related("tool sp", "util sp");
        flow("tool sp").related("tool superpickaxe", "util sp");

        // ---- brush: bound to the item in hand, then used; its size, mask and the rest after
        for (String g : new String[]{"brush shape", "brush terrain", "brush path", "brush utility"}) flow(g).next("brush manage", "history undo");
        for (String b : new String[]{"s", "cylinder", "stencil", "pull", "populateschematic", "surface", "command", "scattercommand",
                "structure", "recursive", "heightmap", "deform", "dilate", "morph", "snowsmooth", "feature", "ex", "line", "fill",
                "gradient", "splatter", "noise", "layer", "texture", "scatter"}) {
            flow("brush " + b).next("brush manage", "history undo");
        }
        flow("brush manage").prev("brush shape", "brush terrain", "brush path", "brush utility");
        flow("brush apply").prev("brush shape", "brush terrain", "brush path", "brush utility").next("history undo");
        flow("brush sphere").related("brush s", "shape sphere");
        flow("brush cyl").related("brush cylinder", "shape cylinder");
        flow("brush clipboard").prev("clip copy", "schem loadall");
        flow("brush sweep").prev("clip copy");
        flow("brush smooth").related("brush erosion", "brush snowsmooth", "edit smooth");
        flow("brush raise").related("brush lower");
        flow("brush flatten").related("brush cliff");
        flow("brush paint").related("brush texture", "brush gradient");
        flow("brush gravity").related("edit fall");
        flow("brush image").related("brush heightmap", "gen image");
        flow("brush spline").related("brush surfacespline", "brush catenary", "gen curve");
        flow("brush extinguish").related("brush ex", "util extinguish");
        flow("brush butcher").related("util butcher");
        flow("brush set").related("edit set");
        flow("brush line").related("edit line");
        flow("brush snow").related("edit snow");
        flow("brush mask").related("util gmask", "mask");
        flow("brush smask").related("util gsmask");
        flow("brush transform").related("util gtransform");
        flow("brush primary").related("brush secondary");
        flow("brush size").related("brush scroll");
        flow("brush info").related("brush list");
        flow("brush none").related("tool none");
        flow("brush save").next("brush saved", "brush load");
        flow("brush saved").next("brush load");
        flow("brush history").related("history brush");
        flow("brush history undo").next("brush history redo");

        // ---- util
        flow("util mask").related("util gmask", "brush mask", "mask");
        flow("util gmask").related("mask");
        flow("util gsmask").related("brush smask");
        flow("util gtransform").related("brush transform");
        flow("util gtexture").related("util gmask");
        flow("util limit").next("util confirm").related("sys limit", "util timeout");
        flow("util confirm").related("util cancel");
        flow("util cancel").related("sys job cancel");
        flow("util perf").related("util physics", "util fast", "util speed");
        flow("util placement").related("clip paste", "util toggleplace");
        flow("util count").prev("sel").related("util distr", "mask");
        flow("util distr").prev("sel").related("schem materials");
        flow("util calc").related("gen generate");
        flow("util pregen").prev("sel").next("util pregen status").related("edit set", "util pregen stop");
        flow("util pregen status").related("util pregen stop", "edit set");
        flow("util pregen stop").related("util pregen status", "util cancel");
        flow("util drain").related("util fixwater", "util fixlava");
        flow("util fixwater").related("util fixlava");
        flow("util removeabove").related("util removebelow");
        flow("util removenear").related("util replacenear");
        flow("util replacenear").related("edit replace");
        flow("util fill").related("util fillr");
        flow("util butcher").related("util remove", "brush butcher");
        flow("util sp").related("tool superpickaxe");
        flow("util setbiome").prev("sel").next("history undo").related("util biomelist", "util biomeinfo", "gen generatebiome");
        flow("util biomelist").next("util setbiome");
        flow("util biomeinfo").related("util biomelist");
        flow("util setblocklight").prev("sel").next("history undo").related("util setskylight");
        flow("util setskylight").prev("sel").next("history undo");
        flow("util removelighting").prev("sel").next("util fixlighting", "history undo");
        flow("util fixlighting").related("util light", "edit light");
        flow("util extinguish").related("util ex", "brush extinguish");

        // ---- nav
        flow("nav jumpto").related("nav j", "nav thru", "tool navwand");
        flow("nav ascend").related("nav descend", "nav up");
        flow("nav up").related("nav ceil");
        flow("nav unstuck").related("nav ascend");

        // ---- sys
        flow("sys limit").related("util limit");
        flow("sys tips").related("sys help");
        flow("sys args clear").related("sys args remove");
        flow("sys config").related("sys info", "sys reload");
        flow("sys info").related("sys threads", "sys report");
        flow("sys gui").related("sys menu");
        flow("sys trace").related("sys report");
        flow("sys bridge connect").next("sys bridge status").related("sys bridge disconnect");
        flow("sys bridge disconnect").related("sys bridge connect");
        flow("sys bridge status").related("sys bridge connect", "sys bridge disconnect");
        flow("sys cs list").next("sys cs run");
        flow("sys cs run").next("sys cs again");
        flow("sys job status").related("sys job list");
        flow("sys job pause").next("sys job resume").related("sys job stop");
        flow("sys job stop").related("sys job cancel", "util cancel");
        flow("sys macro record").next("sys macro stop", "sys macro cancel");
        flow("sys macro stop").next("sys macro play", "sys macro list");
        flow("sys macro list").next("sys macro play", "sys macro info", "sys macro delete");
        flow("sys macro root").related("sys macro unroot", "sys alias root");
        flow("sys args add").next("sys args list", "pattern").related("sys args global add");
        flow("sys args list").next("sys args info", "sys args remove");
        flow("sys args builtin").related("pattern", "mask");
        flow("sys args global add").next("sys args global list");
        flow("sys args global list").next("sys args global remove");
        flow("sys alias add").next("sys alias list", "sys alias share", "sys alias global");
        flow("sys alias list").next("sys alias info", "sys alias remove", "sys alias rename").related("sys alias listall");
        flow("sys alias share").next("sys alias unshare");
        flow("sys alias global").next("sys alias unglobal", "sys alias listglobal");
        flow("sys alias root").next("sys alias listroot").related("sys alias unroot");
        flow("sys alias clear").related("sys alias remove");
    }

    public static void registerCategory(String name, CategoryHelp help, boolean isMain) {
        String lower = name.toLowerCase(Locale.ROOT);
        CATEGORY_HELP.put(lower, help);
        if (isMain && !MAIN_CATEGORIES.contains(lower)) {
            MAIN_CATEGORIES.add(lower);
        }
    }

    private static Map<String, CategoryHelp> buildHelpRegistry() {
        Map<String, CategoryHelp> registry = new LinkedHashMap<>();

        // Help category
        registry.put("help", CategoryHelp.builder()
            .desc("help.category.help.desc")
            .example("/bp help", "/bp help edit", "/bp help sel expand")
            .cmd(CommandHelp.builder("help [category] [command]").desc("help.cmd.help.desc").build())
            .build());

        // Selection category
        registry.put("sel", CategoryHelp.builder()
            .desc("help.category.sel.desc")
            .example("/bp sel wand", "/bp sel pos1", "/bp sel expand 5 up")
            .sub("basic", CategoryHelp.builder()
                .desc("help.category.sel.basic.desc")
                .cmd(CommandHelp.builder("wand").desc("help.cmd.sel.wand").build())
                .cmd(CommandHelp.builder("pos1").desc("help.cmd.sel.pos1").build())
                .cmd(CommandHelp.builder("pos2").desc("help.cmd.sel.pos2").build())
                .cmd(CommandHelp.builder("clear").desc("help.cmd.sel.clear").build())
                .cmd(CommandHelp.builder("info").desc("help.cmd.sel.info").build())
                .build())
            .sub("adjust", CategoryHelp.builder()
                .desc("help.category.sel.adjust.desc")
                .cmd(CommandHelp.builder("expand <amount> [direction]").desc("help.cmd.sel.expand").build())
                .cmd(CommandHelp.builder("contract <amount> [direction]").desc("help.cmd.sel.contract").build())
                .cmd(CommandHelp.builder("shift <amount> [direction]").desc("help.cmd.sel.shift").build())
                .cmd(CommandHelp.builder("inset <amount>").desc("help.cmd.sel.inset").build())
                .cmd(CommandHelp.builder("outset <amount>").desc("help.cmd.sel.outset").build())
                .cmd(CommandHelp.builder("expandvert").desc("help.cmd.sel.expandvert").build())
                .build())
            .build());

        // Edit category
        registry.put("edit", CategoryHelp.builder()
            .desc("help.category.edit.desc")
            .example("/bp edit set stone", "/bp edit replace dirt grass_block", "/bp edit walls brick")
            .sub("basic", CategoryHelp.builder()
                .desc("help.category.edit.basic.desc")
                .cmd(CommandHelp.builder("set <pattern>").desc("help.cmd.edit.set").build())
                .cmd(CommandHelp.builder("replace [from] <to>").desc("help.cmd.edit.replace").build())
                .build())
            .sub("structure", CategoryHelp.builder()
                .desc("help.category.edit.structure.desc")
                .cmd(CommandHelp.builder("walls <pattern>").desc("help.cmd.edit.walls").build())
                .cmd(CommandHelp.builder("faces <pattern>").desc("help.cmd.edit.faces").build())
                .cmd(CommandHelp.builder("outline <pattern>").desc("help.cmd.edit.outline").build())
                .cmd(CommandHelp.builder("center <pattern>").desc("help.cmd.edit.center").build())
                .cmd(CommandHelp.builder("line <pattern>").desc("help.cmd.edit.line").build())
                .cmd(CommandHelp.builder("hollow [thickness]").desc("help.cmd.edit.hollow").build())
                .build())
            .sub("terrain", CategoryHelp.builder()
                .desc("help.category.edit.terrain.desc")
                .cmd(CommandHelp.builder("smooth [iterations]").desc("help.cmd.edit.smooth").build())
                .cmd(CommandHelp.builder("naturalize").desc("help.cmd.edit.naturalize").build())
                .cmd(CommandHelp.builder("overlay <pattern>").desc("help.cmd.edit.overlay").build())
                .build())
            .sub("nature", CategoryHelp.builder()
                .desc("help.category.edit.nature.desc")
                .cmd(CommandHelp.builder("flora [density]").desc("help.cmd.edit.flora").build())
                .cmd(CommandHelp.builder("forest [type] [density]").desc("help.cmd.edit.forest").build())
                .cmd(CommandHelp.builder("green").desc("help.cmd.edit.green").build())
                .cmd(CommandHelp.builder("snow").desc("help.cmd.edit.snow").build())
                .cmd(CommandHelp.builder("thaw").desc("help.cmd.edit.thaw").build())
                .build())
            .sub("transform", CategoryHelp.builder()
                .desc("help.category.edit.move.desc")
                .cmd(CommandHelp.builder("move [count] [direction]").desc("help.cmd.edit.move").build())
                .cmd(CommandHelp.builder("clone [count] [direction]").desc("help.cmd.edit.clone").build())
                .cmd(CommandHelp.builder("rotate <degrees>").desc("help.cmd.edit.rotate").build())
                .cmd(CommandHelp.builder("flip <x|y|z>").desc("help.cmd.edit.flip").build())
                .cmd(CommandHelp.builder("extrude <amount> <direction>").desc("help.cmd.edit.extrude").build())
                .cmd(CommandHelp.builder("stack [count] [direction]").desc("help.cmd.edit.stack").build())
                .build())
            .build());

        // Clipboard category
        registry.put("clip", CategoryHelp.builder()
            .desc("help.category.clip.desc")
            .example("/bp clip copy", "/bp clip paste", "/bp clip rotate 90")
            .sub("basic", CategoryHelp.builder()
                .desc("help.category.clip.basic.desc")
                .cmd(CommandHelp.builder("copy").desc("help.cmd.clip.copy").build())
                .cmd(CommandHelp.builder("cut").desc("help.cmd.clip.cut").build())
                .cmd(CommandHelp.builder("paste").desc("help.cmd.clip.paste").build())
                .build())
            .sub("transform", CategoryHelp.builder()
                .desc("help.category.clip.transform.desc")
                .cmd(CommandHelp.builder("rotate <angle>").desc("help.cmd.clip.rotate").build())
                .cmd(CommandHelp.builder("flip [direction]").desc("help.cmd.clip.flip").build())
                .build())
            .build());

        // History category (unified)
        registry.put("history", CategoryHelp.builder()
            .desc("help.category.history.desc")
            .example("/bp history undo 5", "/bp history sel undo", "/bp history clearall")
            .sub("edit", CategoryHelp.builder()
                .desc("help.category.history.edit.desc")
                .cmd(CommandHelp.builder("undo [n]").desc("help.cmd.history.undo").build())
                .cmd(CommandHelp.builder("redo [n]").desc("help.cmd.history.redo").build())
                .cmd(CommandHelp.builder("clear").desc("help.cmd.history.clear").build())
                .cmd(CommandHelp.builder("list [player] [page]").desc("help.cmd.history.list").build())
                .cmd(CommandHelp.builder("find [radius] [minutes]").desc("help.cmd.history.find").build())
                .cmd(CommandHelp.builder("rollback <player> [minutes] [radius]").desc("help.cmd.history.rollback").build())
                .build())
            .sub("sel", CategoryHelp.builder()
                .desc("help.category.history.sel.desc")
                .cmd(CommandHelp.builder("sel undo").desc("help.cmd.history.sel.undo").build())
                .cmd(CommandHelp.builder("sel redo").desc("help.cmd.history.sel.redo").build())
                .build())
            .sub("clip", CategoryHelp.builder()
                .desc("help.category.history.clip.desc")
                .cmd(CommandHelp.builder("clip list").desc("help.cmd.history.clip.list").build())
                .cmd(CommandHelp.builder("clip undo").desc("help.cmd.history.clip.undo").build())
                .cmd(CommandHelp.builder("clip slot <n>").desc("help.cmd.history.clip.slot").build())
                .build())
            .sub("brush", CategoryHelp.builder()
                .desc("help.category.history.brush.desc")
                .cmd(CommandHelp.builder("brush undo").desc("help.cmd.history.brush.undo").build())
                .cmd(CommandHelp.builder("brush redo").desc("help.cmd.history.brush.redo").build())
                .build())
            .cmd(CommandHelp.builder("info").desc("help.cmd.history.info").build())
            .cmd(CommandHelp.builder("clearall").desc("help.cmd.history.clearall").build())
            .build());

        // Tool category (unified, contains brush subcategory)
        registry.put("tool", CategoryHelp.builder()
            .desc("help.category.tool.desc")
            .example("/bp tool tree oak", "/bp tool brush sphere stone 5", "/bp tool repl stone")
            .sub("selection", CategoryHelp.builder()
                .desc("help.category.tool.selection.desc")
                .cmd(CommandHelp.builder("selwand").desc("help.cmd.tool.selwand").build())
                .cmd(CommandHelp.builder("farwand").desc("help.cmd.tool.farwand").build())
                .cmd(CommandHelp.builder("navwand").desc("help.cmd.tool.navwand").build())
                .build())
            .sub("block", CategoryHelp.builder()
                .desc("help.category.tool.block.desc")
                .cmd(CommandHelp.builder("repl <block>").desc("help.cmd.tool.repl").build())
                .cmd(CommandHelp.builder("cycler").desc("help.cmd.tool.cycler").build())
                .cmd(CommandHelp.builder("flood <block> [range]").desc("help.cmd.tool.flood").build())
                .cmd(CommandHelp.builder("lrbuild <left> <right>").desc("help.cmd.tool.lrbuild").build())
                .build())
            .sub("nature", CategoryHelp.builder()
                .desc("help.category.tool.nature.desc")
                .cmd(CommandHelp.builder("tree [type]").desc("help.cmd.tool.tree").build())
                .cmd(CommandHelp.builder("deltree").desc("help.cmd.tool.deltree").build())
                .build())
            .sub("manage", CategoryHelp.builder()
                .desc("help.category.tool.manage.desc")
                .cmd(CommandHelp.builder("none").desc("help.cmd.tool.none").build())
                .cmd(CommandHelp.builder("info").desc("help.cmd.tool.info").build())
                .cmd(CommandHelp.builder("list").desc("help.cmd.tool.list").build())
                .cmd(CommandHelp.builder("bind <command>").desc("help.cmd.tool.bind").build())
                .build())
            .sub("brush", CategoryHelp.builder()
                .desc("help.category.brush.desc")
                .example("/bp tool brush sphere stone 5", "/bp tool brush smooth 3")
                .sub("shape", CategoryHelp.builder()
                    .desc("help.category.brush.shape.desc")
                    .cmd(CommandHelp.builder("brush sphere <block> <r>").desc("help.cmd.brush.sphere").build())
                    .cmd(CommandHelp.builder("brush cyl <block> <r> <h>").desc("help.cmd.brush.cyl").build())
                    .cmd(CommandHelp.builder("brush clipboard").desc("help.cmd.brush.clipboard").build())
                    .cmd(CommandHelp.builder("brush set <block> [r]").desc("help.cmd.brush.set").build())
                    .cmd(CommandHelp.builder("brush circle <pattern> [r] [-f]").desc("help.cmd.brush.circle").build())
                    .build())
                .sub("terrain", CategoryHelp.builder()
                    .desc("help.category.brush.terrain.desc")
                    .cmd(CommandHelp.builder("brush smooth [r]").desc("help.cmd.brush.smooth").build())
                    .cmd(CommandHelp.builder("brush raise [r]").desc("help.cmd.brush.raise").build())
                    .cmd(CommandHelp.builder("brush lower [r]").desc("help.cmd.brush.lower").build())
                    .cmd(CommandHelp.builder("brush flatten <r> [depth]").desc("help.cmd.brush.flatten").build())
                    .cmd(CommandHelp.builder("brush paint <block> [r]").desc("help.cmd.brush.paint").build())
                    .cmd(CommandHelp.builder("brush gravity [r]").desc("help.cmd.brush.gravity").build())
                    .cmd(CommandHelp.builder("brush erosion [r]").desc("help.cmd.brush.erosion").build())
                    .cmd(CommandHelp.builder("brush cliff <r> [depth]").desc("help.cmd.brush.cliff").build())
                    .cmd(CommandHelp.builder("brush shatter [pattern] [r] [pieces]").desc("help.cmd.brush.shatter").build())
                    .cmd(CommandHelp.builder("brush image <file> [r]").desc("help.cmd.brush.image").build())
                    .build())
                .sub("path", CategoryHelp.builder()
                    .desc("help.category.brush.path.desc")
                    .cmd(CommandHelp.builder("brush catenary <pattern> [slack] [size] [-h|-s]").desc("help.cmd.brush.catenary").build())
                    .cmd(CommandHelp.builder("brush surfacespline <pattern> [r] [tension]").desc("help.cmd.brush.surfacespline").build())
                    .cmd(CommandHelp.builder("brush spline <pattern> [size]").desc("help.cmd.brush.spline").build())
                    .cmd(CommandHelp.builder("brush sweep [copies]").desc("help.cmd.brush.sweep").build())
                    .build())
                .sub("utility", CategoryHelp.builder()
                    .desc("help.category.brush.utility.desc")
                    .cmd(CommandHelp.builder("brush extinguish [r]").desc("help.cmd.brush.extinguish").build())
                    .cmd(CommandHelp.builder("brush snow [r]").desc("help.cmd.brush.snow").build())
                    .cmd(CommandHelp.builder("brush butcher [r]").desc("help.cmd.brush.butcher").build())
                    .cmd(CommandHelp.builder("brush item <item> [r] [density] [face]").desc("help.cmd.brush.item").build())
                    .build())
                .sub("manage", CategoryHelp.builder()
                    .desc("help.category.brush.manage.desc")
                    .cmd(CommandHelp.builder("brush none").desc("help.cmd.brush.none").build())
                    .cmd(CommandHelp.builder("brush info").desc("help.cmd.brush.info").build())
                    .cmd(CommandHelp.builder("brush list").desc("help.cmd.brush.list").build())
                    .cmd(CommandHelp.builder("brush mask <mask>").desc("help.cmd.brush.mask").build())
                    .cmd(CommandHelp.builder("brush size <size>").desc("help.cmd.brush.size").build())
                    .cmd(CommandHelp.builder("brush smask <mask|none>").desc("help.cmd.brush.smask").build())
                    .cmd(CommandHelp.builder("brush transform <steps|none>").desc("help.cmd.brush.transform").build())
                    .cmd(CommandHelp.builder("brush scroll <none|size|range|target|targetoffset>").desc("help.cmd.brush.scroll").build())
                    .cmd(CommandHelp.builder("brush primary <brush...>").desc("help.cmd.brush.primary").build())
                    .cmd(CommandHelp.builder("brush secondary <brush...>").desc("help.cmd.brush.secondary").build())
                    .cmd(CommandHelp.builder("brush save <name>").desc("help.cmd.brush.save").build())
                    .cmd(CommandHelp.builder("brush load <name>").desc("help.cmd.brush.load").build())
                    .cmd(CommandHelp.builder("brush saved").desc("help.cmd.brush.saved").build())
                    .build())
                .sub("history", CategoryHelp.builder()
                    .desc("help.category.history.brush.desc")
                    .cmd(CommandHelp.builder("brush history undo").desc("help.cmd.history.brush.undo").build())
                    .cmd(CommandHelp.builder("brush history redo").desc("help.cmd.history.brush.redo").build())
                    .build())
                .build())
            .build());

        registry.put("brush", registry.get("tool").subCategories().get("brush"));

        // Utility category (player position based)
        registry.put("util", CategoryHelp.builder()
            .desc("help.category.util.desc")
            .example("/bp util drain 10", "/bp util butcher 50", "/bp util calc 2^10")
            .sub("masks", CategoryHelp.builder()
                .desc("help.category.util.mask.desc")
                .cmd(CommandHelp.builder("mask [mask]").desc("help.cmd.util.mask").build())
                .cmd(CommandHelp.builder("gmask [mask]").desc("help.cmd.util.gmask").build())
                .cmd(CommandHelp.builder("gsmask <mask|none>").desc("help.cmd.util.gsmask").build())
                .cmd(CommandHelp.builder("gtransform <steps|none>").desc("help.cmd.util.gtransform").build())
                .cmd(CommandHelp.builder("gtexture <mask|#clipboard|none>").desc("help.cmd.util.gtexture").build())
                .build())
            .sub("session", CategoryHelp.builder()
                .desc("help.category.util.session.desc")
                .cmd(CommandHelp.builder("perf [effect] [on|off|delayed]").desc("help.cmd.util.perf").build())
                .cmd(CommandHelp.builder("physics [on|off]").desc("help.cmd.util.physics").build())
                .cmd(CommandHelp.builder("limit <blocks>").desc("help.cmd.util.limit").build())
                .cmd(CommandHelp.builder("confirm").desc("help.cmd.util.confirm").build())
                .cmd(CommandHelp.builder("cancel").desc("help.cmd.util.cancel").build())
                .cmd(CommandHelp.builder("timeout [ms]").desc("help.cmd.util.timeout").build())
                .cmd(CommandHelp.builder("placement <player|pos1|min|max|world> [dx dy dz]").desc("help.cmd.util.placement").build())
                .build())
            .sub("analysis", CategoryHelp.builder()
                .desc("help.category.util.analysis.desc")
                .cmd(CommandHelp.builder("count <pattern>").desc("help.cmd.util.count").build())
                .cmd(CommandHelp.builder("distr [-c]").desc("help.cmd.util.distr").build())
                .cmd(CommandHelp.builder("calc <expression>").desc("help.cmd.util.calc").build())
                .cmd(CommandHelp.builder("pregen [radius]").desc("help.cmd.util.pregen").build())
                .cmd(CommandHelp.builder("pregen status").desc("help.cmd.util.pregen.status").build())
                .cmd(CommandHelp.builder("pregen stop").desc("help.cmd.util.pregen.stop").build())
                .build())
            .sub("fluid", CategoryHelp.builder()
                .desc("help.category.util.fluid.desc")
                .cmd(CommandHelp.builder("drain <radius>").desc("help.cmd.util.drain").build())
                .cmd(CommandHelp.builder("fixwater <radius>").desc("help.cmd.util.fixwater").build())
                .cmd(CommandHelp.builder("fixlava <radius>").desc("help.cmd.util.fixlava").build())
                .build())
            .sub("removal", CategoryHelp.builder()
                .desc("help.category.util.remove.desc")
                .cmd(CommandHelp.builder("removeabove <size> [height]").desc("help.cmd.util.removeabove").build())
                .cmd(CommandHelp.builder("removebelow <size> [depth]").desc("help.cmd.util.removebelow").build())
                .cmd(CommandHelp.builder("removenear <block> <size>").desc("help.cmd.util.removenear").build())
                .cmd(CommandHelp.builder("replacenear <size> <from> <to>").desc("help.cmd.util.replacenear").build())
                .build())
            .sub("filling", CategoryHelp.builder()
                .desc("help.category.edit.fill.desc")
                .cmd(CommandHelp.builder("fill <pattern> <radius> [depth]").desc("help.cmd.util.fill").build())
                .cmd(CommandHelp.builder("fillr <pattern> <radius>").desc("help.cmd.util.fillr").build())
                .build())
            .sub("entity", CategoryHelp.builder()
                .desc("help.category.util.entity.desc")
                .cmd(CommandHelp.builder("butcher [radius] [flags]").desc("help.cmd.util.butcher").build())
                .cmd(CommandHelp.builder("remove <type> <radius>").desc("help.cmd.util.remove").build())
                .build())
            .sub("superpick", CategoryHelp.builder()
                .desc("help.category.util.superpick.desc")
                .cmd(CommandHelp.builder("sp single").desc("help.cmd.util.sp.single").build())
                .cmd(CommandHelp.builder("sp area <radius>").desc("help.cmd.util.sp.area").build())
                .cmd(CommandHelp.builder("sp recur <radius>").desc("help.cmd.util.sp.recur").build())
                .cmd(CommandHelp.builder("sp off").desc("help.cmd.util.sp.off").build())
                .build())
            .sub("biome", CategoryHelp.builder()
                .desc("help.category.util.biome.desc")
                .cmd(CommandHelp.builder("setbiome <biome>").desc("help.cmd.util.setbiome").build())
                .cmd(CommandHelp.builder("biomelist [page]").desc("help.cmd.util.biomelist").build())
                .cmd(CommandHelp.builder("biomeinfo").desc("help.cmd.util.biomeinfo").build())
                .build())
            .sub("lighting", CategoryHelp.builder()
                .desc("help.category.util.light.desc")
                .cmd(CommandHelp.builder("fixlighting").desc("help.cmd.util.fixlighting").build())
                .cmd(CommandHelp.builder("light").desc("help.cmd.util.fixlighting").build())
                .cmd(CommandHelp.builder("setblocklight <0-15>").desc("help.cmd.util.setblocklight").build())
                .cmd(CommandHelp.builder("setskylight <0-15>").desc("help.cmd.util.setskylight").build())
                .cmd(CommandHelp.builder("removelighting").desc("help.cmd.util.removelighting").build())
                .build())
            .build());

        // Navigation category
        registry.put("nav", CategoryHelp.builder()
            .desc("help.category.nav.desc")
            .example("/bp nav jumpto", "/bp nav thru", "/bp nav up 10")
            .cmd(CommandHelp.builder("jumpto").desc("help.cmd.nav.jumpto").build())
            .cmd(CommandHelp.builder("thru").desc("help.cmd.nav.thru").build())
            .cmd(CommandHelp.builder("ascend [n]").desc("help.cmd.nav.ascend").build())
            .cmd(CommandHelp.builder("descend [n]").desc("help.cmd.nav.descend").build())
            .cmd(CommandHelp.builder("up <distance>").desc("help.cmd.nav.up").build())
            .cmd(CommandHelp.builder("ceil [clearance]").desc("help.cmd.nav.ceil").build())
            .cmd(CommandHelp.builder("unstuck").desc("help.cmd.nav.unstuck").build())
            .build());



        // System category (unified, contains job, alias, args, macro subcategories)
        registry.put("sys", CategoryHelp.builder()
            .desc("help.category.sys.desc")
            .example("/bp sys limit", "/bp sys config", "/bp sys job status")
            .cmd("limit", "help.cmd.sys.limit")
            .cmd("config", "help.cmd.sys.config")
            .cmd("info", "help.cmd.sys.info")
            .cmd(CommandHelp.builder("cs run <name> [args]").desc("help.cmd.sys.cs").build())
            .cmd(CommandHelp.builder("tips").desc("help.cmd.sys.tips").build())
            .sub("job", CategoryHelp.builder()
                .desc("help.category.job.desc")
                .example("/bp sys job status", "/bp sys job pause", "/bp sys job cancel all")
                .cmd(CommandHelp.builder("job status").desc("help.cmd.job.status").build())
                .cmd(CommandHelp.builder("job list").desc("help.cmd.job.list").build())
                .cmd(CommandHelp.builder("job pause [id|all]").desc("help.cmd.job.pause").build())
                .cmd(CommandHelp.builder("job resume [id|all]").desc("help.cmd.job.resume").build())
                .cmd(CommandHelp.builder("job stop [id|all]").desc("help.cmd.job.stop").build())
                .cmd(CommandHelp.builder("job cancel [id|all]").desc("help.cmd.job.cancel").build())
                .build())
            .sub("alias", CategoryHelp.builder()
                .desc("help.category.alias.desc")
                .example("/bp sys alias add <name> <cmd>", "/bp sys alias list")
                .sub("manage", CategoryHelp.builder()
                    .desc("help.category.alias.manage.desc")
                    .cmd(CommandHelp.builder("alias add <name> <command>").desc("help.cmd.alias.add").build())
                    .cmd(CommandHelp.builder("alias remove <name>").desc("help.cmd.alias.remove").build())
                    .cmd(CommandHelp.builder("alias rename <old> <new>").desc("help.cmd.alias.rename").build())
                    .cmd(CommandHelp.builder("alias list").desc("help.cmd.alias.list").build())
                    .cmd(CommandHelp.builder("alias info <name>").desc("help.cmd.alias.info").build())
                    .cmd(CommandHelp.builder("/bp <alias> [args]").desc("help.cmd.alias.run").build())
                    .cmd(CommandHelp.builder("alias clear confirm").desc("help.cmd.alias.clear").build())
                    .build())
                .sub("sharing", CategoryHelp.builder()
                    .desc("help.category.alias.share.desc")
                    .cmd(CommandHelp.builder("alias share <name> <player>").desc("help.cmd.alias.share").build())
                    .cmd(CommandHelp.builder("alias unshare <name> <player>").desc("help.cmd.alias.unshare").build())
                    .cmd(CommandHelp.builder("alias global <name>").desc("help.cmd.alias.global").build())
                    .cmd(CommandHelp.builder("alias unglobal <name>").desc("help.cmd.alias.unglobal").build())
                    .cmd(CommandHelp.builder("alias listglobal").desc("help.cmd.alias.listglobal").build())
                    .build())
                .build())
            .sub("args", CategoryHelp.builder()
                .desc("help.category.args.desc")
                .example("/bp sys args add blocks stone,dirt", "/bp edit set $blocks", "/bp sys args list")
                .sub("personal", CategoryHelp.builder()
                    .desc("help.category.args.personal.desc")
                    .cmd(CommandHelp.builder("args add <name> <value>").desc("help.cmd.args.add").build())
                    .cmd(CommandHelp.builder("args remove <name>").desc("help.cmd.args.remove").build())
                    .cmd(CommandHelp.builder("args list").desc("help.cmd.args.list").build())
                    .cmd(CommandHelp.builder("args info <name>").desc("help.cmd.args.info").build())
                    .cmd(CommandHelp.builder("args clear").desc("help.cmd.args.clear").build())
                    .build())
                .sub("global", CategoryHelp.builder()
                    .desc("help.category.args.global.desc")
                    .cmd(CommandHelp.builder("args global add <name> <value>").desc("help.cmd.args.global.add").build())
                    .cmd(CommandHelp.builder("args global remove <name>").desc("help.cmd.args.global.remove").build())
                    .cmd(CommandHelp.builder("args global list").desc("help.cmd.args.global.list").build())
                    .build())
                .sub("builtin", CategoryHelp.builder()
                    .desc("help.category.args.builtin.desc")
                    .cmd(CommandHelp.builder("$rainbow").desc("help.cmd.args.builtin.rainbow").build())
                    .cmd(CommandHelp.builder("$ores").desc("help.cmd.args.builtin.ores").build())
                    .cmd(CommandHelp.builder("$logs, $leaves, $planks").desc("help.cmd.args.builtin.wood").build())
                    .cmd(CommandHelp.builder("$stones, $sands").desc("help.cmd.args.builtin.natural").build())
                    .cmd(CommandHelp.builder("$terrain, $cave").desc("help.cmd.args.builtin.patterns").build())
                    .cmd(CommandHelp.builder("$hollow, $noair, $entities").desc("help.cmd.args.builtin.flags").build())
                    .build())
                .build())
            .sub("macro", CategoryHelp.builder()
                .desc("help.category.macro.desc")
                .example("/bp sys macro record build1", "/bp sel pos1 ...", "/bp sys macro stop", "/bp sys macro play build1")
                .sub("recording", CategoryHelp.builder()
                    .desc("help.category.macro.record.desc")
                    .cmd(CommandHelp.builder("macro record <name>").desc("help.cmd.macro.record").build())
                    .cmd(CommandHelp.builder("macro stop").desc("help.cmd.macro.stop").build())
                    .cmd(CommandHelp.builder("macro cancel").desc("help.cmd.macro.cancel").build())
                    .build())
                .sub("playback", CategoryHelp.builder()
                    .desc("help.category.macro.playback.desc")
                    .cmd(CommandHelp.builder("macro play <name>").desc("help.cmd.macro.play").build())
                    .cmd(CommandHelp.builder("macro list").desc("help.cmd.macro.list").build())
                    .cmd(CommandHelp.builder("macro info <name>").desc("help.cmd.macro.info").build())
                    .cmd(CommandHelp.builder("macro delete <name>").desc("help.cmd.macro.delete").build())
                    .build())
                .build())
            .build());

        // Generation category
        registry.put("gen", CategoryHelp.builder()
            .desc("help.category.gen.desc")
            .example("/bp gen maze", "/bp gen generate stone x^2+y^2+z^2<100")
            .cmd(CommandHelp.builder("maze [wallBlock] [roomSize]").desc("help.cmd.gen.maze").build())
            .cmd(CommandHelp.builder("generate <pattern> <expression>").desc("help.cmd.gen.generate").build())
            .cmd(CommandHelp.builder("generatebiome <biome>").desc("help.cmd.gen.generatebiome").build())
            .cmd(CommandHelp.builder("heightmap <file> <pattern> [maxHeight]").desc("help.cmd.gen.heightmap").build())
            .cmd(CommandHelp.builder("image <file> [width] [flat|wall]").desc("help.cmd.gen.image").build())
            .cmd(CommandHelp.builder("layers <layers>").desc("help.cmd.gen.layers").build())
            .build());



        return registry;
    }
}
