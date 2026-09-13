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

    public record CommandHelp(
        String name,
        String description,
        List<String> workflowPrev,
        List<String> workflowNext
    ) {
        public static Builder builder(String name) { return new Builder(name); }

        public static class Builder {
            private final String name;
            private String description = "";
            private List<String> prev = List.of();
            private List<String> next = List.of();

            public Builder(String name) { this.name = name; }
            public Builder desc(String d) { this.description = d; return this; }
            public Builder prev(String... p) { this.prev = List.of(p); return this; }
            public Builder next(String... n) { this.next = List.of(n); return this; }
            public CommandHelp build() { return new CommandHelp(name, description, prev, next); }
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
                this.commands.add(new CommandHelp(name, desc, List.of(), List.of()));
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

    // ==================== Help Data Registry ====================

    public static final Map<String, CategoryHelp> CATEGORY_HELP = Collections.synchronizedMap(new LinkedHashMap<>());
    public static final List<String> MAIN_CATEGORIES = new CopyOnWriteArrayList<>();

    static {
        // Register default main categories (core only)
        MAIN_CATEGORIES.addAll(List.of(
            "sel", "edit", "clip", "shape", "gen", "tool", "util", "nav", "history", "sys"
        ));

        // Populate registry with core categories
        CATEGORY_HELP.putAll(buildHelpRegistry());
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
                .cmd(CommandHelp.builder("wand").desc("help.cmd.sel.wand").next("pos1", "pos2").build())
                .cmd(CommandHelp.builder("pos1").desc("help.cmd.sel.pos1").next("pos2", "expand").build())
                .cmd(CommandHelp.builder("pos2").desc("help.cmd.sel.pos2").next("pos1", "expand").build())
                .cmd(CommandHelp.builder("clear").desc("help.cmd.sel.clear").build())
                .cmd(CommandHelp.builder("info").desc("help.cmd.sel.info").build())
                .build())
            .sub("adjust", CategoryHelp.builder()
                .desc("help.category.sel.adjust.desc")
                .cmd(CommandHelp.builder("expand <amount> [direction]").desc("help.cmd.sel.expand").prev("pos1", "pos2").next("contract", "shift").build())
                .cmd(CommandHelp.builder("contract <amount> [direction]").desc("help.cmd.sel.contract").prev("expand").build())
                .cmd(CommandHelp.builder("shift <amount> [direction]").desc("help.cmd.sel.shift").prev("expand").build())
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
                .cmd(CommandHelp.builder("set <pattern>").desc("help.cmd.edit.set").prev("sel complete").next("history undo").build())
                .cmd(CommandHelp.builder("replace [from] <to>").desc("help.cmd.edit.replace").prev("sel complete").next("history undo").build())
                .build())
            .sub("structure", CategoryHelp.builder()
                .desc("help.category.edit.structure.desc")
                .cmd(CommandHelp.builder("walls <pattern>").desc("help.cmd.edit.walls").prev("sel complete").build())
                .cmd(CommandHelp.builder("faces <pattern>").desc("help.cmd.edit.faces").prev("sel complete").build())
                .cmd(CommandHelp.builder("outline <pattern>").desc("help.cmd.edit.outline").prev("sel complete").build())
                .cmd(CommandHelp.builder("center <pattern>").desc("help.cmd.edit.center").prev("sel complete").build())
                .cmd(CommandHelp.builder("line <pattern>").desc("help.cmd.edit.line").prev("sel complete").build())
                .cmd(CommandHelp.builder("hollow [thickness]").desc("help.cmd.edit.hollow").prev("sel complete").build())
                .build())
            .sub("terrain", CategoryHelp.builder()
                .desc("help.category.edit.terrain.desc")
                .cmd(CommandHelp.builder("smooth [iterations]").desc("help.cmd.edit.smooth").prev("sel complete").build())
                .cmd(CommandHelp.builder("naturalize").desc("help.cmd.edit.naturalize").prev("sel complete").build())
                .cmd(CommandHelp.builder("overlay <pattern>").desc("help.cmd.edit.overlay").prev("sel complete").build())
                .build())
            .sub("nature", CategoryHelp.builder()
                .desc("help.category.edit.nature.desc")
                .cmd(CommandHelp.builder("flora [density]").desc("help.cmd.edit.flora").prev("sel complete").build())
                .cmd(CommandHelp.builder("forest [type] [density]").desc("help.cmd.edit.forest").prev("sel complete").build())
                .cmd(CommandHelp.builder("green").desc("help.cmd.edit.green").prev("sel complete").build())
                .cmd(CommandHelp.builder("snow").desc("help.cmd.edit.snow").prev("sel complete").build())
                .cmd(CommandHelp.builder("thaw").desc("help.cmd.edit.thaw").prev("sel complete").build())
                .build())
            .sub("transform", CategoryHelp.builder()
                .desc("help.category.edit.move.desc")
                .cmd(CommandHelp.builder("move [count] [direction]").desc("help.cmd.edit.move").prev("sel complete").build())
                .cmd(CommandHelp.builder("clone [count] [direction]").desc("help.cmd.edit.clone").prev("sel complete").build())
                .cmd(CommandHelp.builder("rotate <degrees>").desc("help.cmd.edit.rotate").prev("sel complete").build())
                .cmd(CommandHelp.builder("flip <x|y|z>").desc("help.cmd.edit.flip").prev("sel complete").build())
                .cmd(CommandHelp.builder("extrude <amount> <direction>").desc("help.cmd.edit.extrude").prev("sel complete").build())
                .cmd(CommandHelp.builder("stack [count] [direction]").desc("help.cmd.edit.stack").prev("sel complete").build())
                .build())
            .build());

        // Clipboard category
        registry.put("clip", CategoryHelp.builder()
            .desc("help.category.clip.desc")
            .example("/bp clip copy", "/bp clip paste", "/bp clip rotate 90")
            .sub("basic", CategoryHelp.builder()
                .desc("help.category.clip.basic.desc")
                .cmd(CommandHelp.builder("copy").desc("help.cmd.clip.copy").prev("sel complete").next("paste", "rotate", "flip").build())
                .cmd(CommandHelp.builder("cut").desc("help.cmd.clip.cut").prev("sel complete").next("paste").build())
                .cmd(CommandHelp.builder("paste").desc("help.cmd.clip.paste").prev("copy", "cut").next("history undo").build())
                .build())
            .sub("transform", CategoryHelp.builder()
                .desc("help.category.clip.transform.desc")
                .cmd(CommandHelp.builder("rotate <angle>").desc("help.cmd.clip.rotate").prev("copy").next("paste").build())
                .cmd(CommandHelp.builder("flip [direction]").desc("help.cmd.clip.flip").prev("copy").next("paste").build())
                .build())
            .build());

        // History category (unified)
        registry.put("history", CategoryHelp.builder()
            .desc("help.category.history.desc")
            .example("/bp history undo 5", "/bp history sel undo", "/bp history clearall")
            .sub("edit", CategoryHelp.builder()
                .desc("help.category.history.edit.desc")
                .cmd(CommandHelp.builder("undo [n]").desc("help.cmd.history.undo").next("redo").build())
                .cmd(CommandHelp.builder("redo [n]").desc("help.cmd.history.redo").prev("undo").build())
                .cmd(CommandHelp.builder("clear").desc("help.cmd.history.clear").build())
                .cmd(CommandHelp.builder("list [player] [page]").desc("help.cmd.history.list").next("history undo").build())
                .cmd(CommandHelp.builder("find [radius] [minutes]").desc("help.cmd.history.find").next("history rollback").build())
                .cmd(CommandHelp.builder("rollback <player> [minutes] [radius]").desc("help.cmd.history.rollback").prev("history find").build())
                .build())
            .sub("sel", CategoryHelp.builder()
                .desc("help.category.history.sel.desc")
                .cmd(CommandHelp.builder("sel undo").desc("help.cmd.history.sel.undo").next("sel redo").build())
                .cmd(CommandHelp.builder("sel redo").desc("help.cmd.history.sel.redo").prev("sel undo").build())
                .build())
            .sub("clip", CategoryHelp.builder()
                .desc("help.category.history.clip.desc")
                .cmd(CommandHelp.builder("clip list").desc("help.cmd.history.clip.list").build())
                .cmd(CommandHelp.builder("clip undo").desc("help.cmd.history.clip.undo").next("clip redo").build())
                .cmd(CommandHelp.builder("clip slot <n>").desc("help.cmd.history.clip.slot").build())
                .build())
            .sub("brush", CategoryHelp.builder()
                .desc("help.category.history.brush.desc")
                .cmd(CommandHelp.builder("brush undo").desc("help.cmd.history.brush.undo").next("brush redo").build())
                .cmd(CommandHelp.builder("brush redo").desc("help.cmd.history.brush.redo").prev("brush undo").build())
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
                .cmd(CommandHelp.builder("selwand").desc("help.cmd.tool.selwand").next("sel pos1").build())
                .cmd(CommandHelp.builder("farwand").desc("help.cmd.tool.farwand").next("sel pos1").build())
                .cmd(CommandHelp.builder("navwand").desc("help.cmd.tool.navwand").next("nav jumpto").build())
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
                    .cmd(CommandHelp.builder("brush sphere <block> <r>").desc("help.cmd.brush.sphere").next("use item").build())
                    .cmd(CommandHelp.builder("brush cyl <block> <r> <h>").desc("help.cmd.brush.cyl").next("use item").build())
                    .cmd(CommandHelp.builder("brush clipboard").desc("help.cmd.brush.clipboard").prev("clip copy").next("use item").build())
                    .cmd(CommandHelp.builder("brush set <block> [r]").desc("help.cmd.brush.set").next("use item").build())
                    .cmd(CommandHelp.builder("brush circle <pattern> [r] [-f]").desc("help.cmd.brush.circle").next("use item").build())
                    .build())
                .sub("terrain", CategoryHelp.builder()
                    .desc("help.category.brush.terrain.desc")
                    .cmd(CommandHelp.builder("brush smooth [r]").desc("help.cmd.brush.smooth").next("use item").build())
                    .cmd(CommandHelp.builder("brush raise [r]").desc("help.cmd.brush.raise").next("use item").build())
                    .cmd(CommandHelp.builder("brush lower [r]").desc("help.cmd.brush.lower").next("use item").build())
                    .cmd(CommandHelp.builder("brush flatten <r> [depth]").desc("help.cmd.brush.flatten").next("use item").build())
                    .cmd(CommandHelp.builder("brush paint <block> [r]").desc("help.cmd.brush.paint").next("use item").build())
                    .cmd(CommandHelp.builder("brush gravity [r]").desc("help.cmd.brush.gravity").next("use item").build())
                    .cmd(CommandHelp.builder("brush erosion [r]").desc("help.cmd.brush.erosion").next("use item").build())
                    .cmd(CommandHelp.builder("brush cliff <r> [depth]").desc("help.cmd.brush.cliff").next("use item").build())
                    .cmd(CommandHelp.builder("brush shatter [pattern] [r] [pieces]").desc("help.cmd.brush.shatter").next("use item").build())
                    .cmd(CommandHelp.builder("brush image <file> [r]").desc("help.cmd.brush.image").next("use item").build())
                    .build())
                .sub("path", CategoryHelp.builder()
                    .desc("help.category.brush.path.desc")
                    .cmd(CommandHelp.builder("brush catenary <pattern> [slack] [size] [-h|-s]").desc("help.cmd.brush.catenary").next("use item").build())
                    .cmd(CommandHelp.builder("brush surfacespline <pattern> [r] [tension]").desc("help.cmd.brush.surfacespline").next("use item").build())
                    .cmd(CommandHelp.builder("brush spline <pattern> [size]").desc("help.cmd.brush.spline").next("use item").build())
                    .cmd(CommandHelp.builder("brush sweep [copies]").desc("help.cmd.brush.sweep").prev("clip copy").next("use item").build())
                    .build())
                .sub("utility", CategoryHelp.builder()
                    .desc("help.category.brush.utility.desc")
                    .cmd(CommandHelp.builder("brush extinguish [r]").desc("help.cmd.brush.extinguish").next("use item").build())
                    .cmd(CommandHelp.builder("brush snow [r]").desc("help.cmd.brush.snow").next("use item").build())
                    .cmd(CommandHelp.builder("brush butcher [r]").desc("help.cmd.brush.butcher").next("use item").build())
                    .cmd(CommandHelp.builder("brush item <item> [r] [density] [face]").desc("help.cmd.brush.item").next("use item").build())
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
                    .cmd(CommandHelp.builder("brush save <name>").desc("help.cmd.brush.save").next("brush load").build())
                    .cmd(CommandHelp.builder("brush load <name>").desc("help.cmd.brush.load").prev("brush saved").build())
                    .cmd(CommandHelp.builder("brush saved").desc("help.cmd.brush.saved").next("brush load").build())
                    .build())
                .sub("history", CategoryHelp.builder()
                    .desc("help.category.history.brush.desc")
                    .cmd(CommandHelp.builder("brush history undo").desc("help.cmd.history.brush.undo").next("brush history redo").build())
                    .cmd(CommandHelp.builder("brush history redo").desc("help.cmd.history.brush.redo").prev("brush history undo").build())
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
                .cmd(CommandHelp.builder("limit <blocks>").desc("help.cmd.util.limit").next("util confirm").build())
                .cmd(CommandHelp.builder("confirm").desc("help.cmd.util.confirm").prev("util limit").build())
                .cmd(CommandHelp.builder("cancel").desc("help.cmd.util.cancel").build())
                .cmd(CommandHelp.builder("timeout [ms]").desc("help.cmd.util.timeout").build())
                .cmd(CommandHelp.builder("placement <player|pos1|min|max|world> [dx dy dz]").desc("help.cmd.util.placement").build())
                .build())
            .sub("analysis", CategoryHelp.builder()
                .desc("help.category.util.analysis.desc")
                .cmd(CommandHelp.builder("count <pattern>").desc("help.cmd.util.count").prev("sel complete").build())
                .cmd(CommandHelp.builder("distr [-c]").desc("help.cmd.util.distr").prev("sel complete").build())
                .cmd(CommandHelp.builder("calc <expression>").desc("help.cmd.util.calc").build())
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
                .cmd(CommandHelp.builder("setbiome <biome>").desc("help.cmd.util.setbiome").prev("sel complete").build())
                .cmd(CommandHelp.builder("biomelist [page]").desc("help.cmd.util.biomelist").build())
                .cmd(CommandHelp.builder("biomeinfo").desc("help.cmd.util.biomeinfo").build())
                .build())
            .sub("lighting", CategoryHelp.builder()
                .desc("help.category.util.light.desc")
                .cmd(CommandHelp.builder("fixlighting").desc("help.cmd.util.fixlighting").build())
                .cmd(CommandHelp.builder("light").desc("help.cmd.util.fixlighting").build())
                .cmd(CommandHelp.builder("setblocklight <0-15>").desc("help.cmd.util.setblocklight").prev("sel complete").next("history undo").build())
                .cmd(CommandHelp.builder("setskylight <0-15>").desc("help.cmd.util.setskylight").prev("sel complete").next("history undo").build())
                .cmd(CommandHelp.builder("removelighting").desc("help.cmd.util.removelighting").prev("sel complete").next("util fixlighting").build())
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
            .cmd(CommandHelp.builder("cs run <name> [args]").desc("help.cmd.sys.cs").next("sys cs again").build())
            .cmd(CommandHelp.builder("tips").desc("help.cmd.sys.tips").build())
            .sub("job", CategoryHelp.builder()
                .desc("help.category.job.desc")
                .example("/bp sys job status", "/bp sys job pause", "/bp sys job cancel all")
                .cmd(CommandHelp.builder("job status").desc("help.cmd.job.status").build())
                .cmd(CommandHelp.builder("job list").desc("help.cmd.job.list").build())
                .cmd(CommandHelp.builder("job pause [id|all]").desc("help.cmd.job.pause").next("sys job resume").build())
                .cmd(CommandHelp.builder("job resume [id|all]").desc("help.cmd.job.resume").prev("sys job pause").build())
                .cmd(CommandHelp.builder("job stop [id|all]").desc("help.cmd.job.stop").build())
                .cmd(CommandHelp.builder("job cancel [id|all]").desc("help.cmd.job.cancel").build())
                .build())
            .sub("alias", CategoryHelp.builder()
                .desc("help.category.alias.desc")
                .example("/bp sys alias add <name> <cmd>", "/bp sys alias list")
                .sub("manage", CategoryHelp.builder()
                    .desc("help.category.alias.manage.desc")
                    .cmd(CommandHelp.builder("alias add <name> <command>").desc("help.cmd.alias.add").next("sys alias list").build())
                    .cmd(CommandHelp.builder("alias remove <name>").desc("help.cmd.alias.remove").prev("sys alias list").build())
                    .cmd(CommandHelp.builder("alias rename <old> <new>").desc("help.cmd.alias.rename").prev("sys alias add").build())
                    .cmd(CommandHelp.builder("alias list").desc("help.cmd.alias.list").prev("sys alias add").next("sys alias remove").build())
                    .cmd(CommandHelp.builder("alias info <name>").desc("help.cmd.alias.info").prev("sys alias list").build())
                    .cmd(CommandHelp.builder("/bp <alias> [args]").desc("help.cmd.alias.run").prev("sys alias add").build())
                    .cmd(CommandHelp.builder("alias clear confirm").desc("help.cmd.alias.clear").prev("sys alias remove").build())
                    .build())
                .sub("sharing", CategoryHelp.builder()
                    .desc("help.category.alias.share.desc")
                    .cmd(CommandHelp.builder("alias share <name> <player>").desc("help.cmd.alias.share").prev("sys alias add").next("sys alias unshare").build())
                    .cmd(CommandHelp.builder("alias unshare <name> <player>").desc("help.cmd.alias.unshare").prev("sys alias share").build())
                    .cmd(CommandHelp.builder("alias global <name>").desc("help.cmd.alias.global").prev("sys alias add").next("sys alias unglobal").build())
                    .cmd(CommandHelp.builder("alias unglobal <name>").desc("help.cmd.alias.unglobal").prev("sys alias global").build())
                    .cmd(CommandHelp.builder("alias listglobal").desc("help.cmd.alias.listglobal").build())
                    .build())
                .build())
            .sub("args", CategoryHelp.builder()
                .desc("help.category.args.desc")
                .example("/bp sys args add blocks stone,dirt", "/bp edit set $blocks", "/bp sys args list")
                .sub("personal", CategoryHelp.builder()
                    .desc("help.category.args.personal.desc")
                    .cmd(CommandHelp.builder("args add <name> <value>").desc("help.cmd.args.add").next("sys args list").build())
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
                    .cmd(CommandHelp.builder("macro record <name>").desc("help.cmd.macro.record").next("sys macro stop", "sys macro cancel").build())
                    .cmd(CommandHelp.builder("macro stop").desc("help.cmd.macro.stop").prev("sys macro record").next("sys macro play").build())
                    .cmd(CommandHelp.builder("macro cancel").desc("help.cmd.macro.cancel").prev("sys macro record").build())
                    .build())
                .sub("playback", CategoryHelp.builder()
                    .desc("help.category.macro.playback.desc")
                    .cmd(CommandHelp.builder("macro play <name>").desc("help.cmd.macro.play").prev("sys macro record").build())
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
            .cmd(CommandHelp.builder("maze [wallBlock] [roomSize]").desc("help.cmd.gen.maze").prev("sel complete").next("history undo").build())
            .cmd(CommandHelp.builder("generate <pattern> <expression>").desc("help.cmd.gen.generate").prev("sel complete").next("history undo").build())
            .cmd(CommandHelp.builder("generatebiome <biome>").desc("help.cmd.gen.generatebiome").prev("sel complete").build())
            .cmd(CommandHelp.builder("heightmap <file> <pattern> [maxHeight]").desc("help.cmd.gen.heightmap").prev("sel complete").build())
            .cmd(CommandHelp.builder("image <file> [width] [flat|wall]").desc("help.cmd.gen.image").next("history undo").build())
            .cmd(CommandHelp.builder("layers <layers>").desc("help.cmd.gen.layers").prev("sel complete").build())
            .build());



        return registry;
    }
}
