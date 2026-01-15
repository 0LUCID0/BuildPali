package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Central registry for help data (categories, commands, examples).
 * Extracted from HelpCommands to keep rendering logic lean.
 */
final class HelpRegistry {
    private HelpRegistry() {}

// ==================== Data Models ====================

    record CommandHelp(
        String name,
        String description,
        List<String> workflowPrev,
        List<String> workflowNext
    ) {
        static Builder builder(String name) { return new Builder(name); }

        static class Builder {
            private final String name;
            private String description = "";
            private List<String> prev = List.of();
            private List<String> next = List.of();

            Builder(String name) { this.name = name; }
            Builder desc(String d) { this.description = d; return this; }
            Builder prev(String... p) { this.prev = List.of(p); return this; }
            Builder next(String... n) { this.next = List.of(n); return this; }
            CommandHelp build() { return new CommandHelp(name, description, prev, next); }
        }
    }

    record CategoryHelp(
        String description,
        String[] examples,
        List<CommandHelp> commands,
        Map<String, CategoryHelp> subCategories
    ) {
        static Builder builder() { return new Builder(); }

        static class Builder {
            private String description = "";
            private final List<String> examples = new ArrayList<>();
            private final List<CommandHelp> commands = new ArrayList<>();
            private final Map<String, CategoryHelp> subCategories = new LinkedHashMap<>();

            Builder desc(String d) { this.description = d; return this; }
            Builder example(String... ex) { this.examples.addAll(List.of(ex)); return this; }
            Builder cmd(CommandHelp cmd) { this.commands.add(cmd); return this; }
            Builder cmd(String name, String desc) {
                this.commands.add(new CommandHelp(name, desc, List.of(), List.of()));
                return this;
            }
            Builder sub(String name, CategoryHelp sub) { this.subCategories.put(name, sub); return this; }
            CategoryHelp build() {
                return new CategoryHelp(description, examples.toArray(String[]::new), commands, subCategories);
            }
        }
    }

    // ==================== Help Data Registry ====================

    static final Map<String, CategoryHelp> CATEGORY_HELP = buildHelpRegistry();
    static final List<String> MAIN_CATEGORIES = List.of(
        "sel", "edit", "clip", "shape", "gen", "brush", "tool", "schem", "util", "nav", "history", "job", "alias", "macro", "args", "sys"
    );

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
                .cmd(CommandHelp.builder("pos1 [x y z]").desc("help.cmd.sel.pos1").prev("wand").next("pos2").build())
                .cmd(CommandHelp.builder("pos2 [x y z]").desc("help.cmd.sel.pos2").prev("pos1").next("edit set").build())
                .cmd(CommandHelp.builder("hpos1").desc("help.cmd.sel.hpos1").next("hpos2").build())
                .cmd(CommandHelp.builder("hpos2").desc("help.cmd.sel.hpos2").prev("hpos1").next("edit set").build())
                .cmd(CommandHelp.builder("chunk").desc("help.cmd.sel.chunk").next("edit set").build())
                .build())
            .sub("modify", CategoryHelp.builder()
                .desc("help.category.sel.modify.desc")
                .cmd(CommandHelp.builder("expand <n> [dir]").desc("help.cmd.sel.expand").prev("pos1", "pos2").next("edit set").build())
                .cmd(CommandHelp.builder("contract <n> [dir]").desc("help.cmd.sel.contract").prev("expand").next("edit set").build())
                .cmd(CommandHelp.builder("shift <n> [dir]").desc("help.cmd.sel.shift").prev("pos1", "pos2").build())
                .cmd(CommandHelp.builder("inset <n>").desc("help.cmd.sel.inset").prev("expand").build())
                .cmd(CommandHelp.builder("outset <n>").desc("help.cmd.sel.outset").prev("contract").build())
                .build())
            .sub("info", CategoryHelp.builder()
                .desc("help.category.sel.info.desc")
                .cmd(CommandHelp.builder("info").desc("help.cmd.sel.info").build())
                .cmd(CommandHelp.builder("size").desc("help.cmd.sel.size").build())
                .cmd(CommandHelp.builder("clear").desc("help.cmd.sel.clear").build())
                .build())
            .sub("history", CategoryHelp.builder()
                .desc("help.category.history.sel.desc")
                .cmd(CommandHelp.builder("undo").desc("help.cmd.history.sel.undo").next("redo").build())
                .cmd(CommandHelp.builder("redo").desc("help.cmd.history.sel.redo").prev("undo").build())
                .build())
            .build());

        // Edit category (selection required)
        registry.put("edit", CategoryHelp.builder()
            .desc("help.category.edit.desc")
            .example("/bp edit set stone", "/bp edit replace dirt grass_block")
            .sub("fill", CategoryHelp.builder()
                .desc("help.category.edit.fill.desc")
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
                .cmd(CommandHelp.builder("flora [density]").desc("help.cmd.edit.flora").prev("sel complete").build())
                .cmd(CommandHelp.builder("green").desc("help.cmd.edit.green").prev("sel complete").build())
                .cmd(CommandHelp.builder("snow").desc("help.cmd.edit.snow").prev("sel complete").build())
                .cmd(CommandHelp.builder("thaw").desc("help.cmd.edit.thaw").prev("sel complete").build())
                .build())
            .sub("transform", CategoryHelp.builder()
                .desc("help.category.edit.transform.desc")
                .cmd(CommandHelp.builder("move <n> [dir] [-s]").desc("help.cmd.edit.move").prev("sel complete").next("history undo").build())
                .cmd(CommandHelp.builder("stack <n> [dir] [-s]").desc("help.cmd.edit.stack").prev("sel complete").next("history undo").build())
                .cmd(CommandHelp.builder("regen").desc("help.cmd.edit.regen").prev("sel complete").build())
                .cmd(CommandHelp.builder("swap <block1> <block2>").desc("help.cmd.edit.swap").prev("sel complete").next("history undo").build())
                .cmd(CommandHelp.builder("remap <from> <to>").desc("help.cmd.edit.remap").prev("sel complete").next("history undo").build())
                .cmd(CommandHelp.builder("deform <expression>").desc("help.cmd.edit.deform").prev("sel complete").next("history undo").build())
                .build())
            .build());

        // Clipboard category
        registry.put("clip", CategoryHelp.builder()
            .desc("help.category.clip.desc")
            .example("/bp clip copy", "/bp clip paste -a", "/bp clip rotate 90")
            .sub("transfer", CategoryHelp.builder()
                .desc("help.category.clip.transfer.desc")
                .cmd(CommandHelp.builder("copy [-e] [-b]").desc("help.cmd.clip.copy").prev("sel complete").next("paste").build())
                .cmd(CommandHelp.builder("cut [-e] [-b]").desc("help.cmd.clip.cut").prev("sel complete").next("paste").build())
                .cmd(CommandHelp.builder("paste [-a] [-o] [-s] [-n]").desc("help.cmd.clip.paste").prev("copy").next("rotate", "flip").build())
                .build())
            .sub("transform", CategoryHelp.builder()
                .desc("help.category.clip.transform.desc")
                .cmd(CommandHelp.builder("rotate <angle> [axis]").desc("help.cmd.clip.rotate").prev("copy").next("paste").build())
                .cmd(CommandHelp.builder("flip [direction]").desc("help.cmd.clip.flip").prev("copy").next("paste").build())
                .build())
            .sub("manage", CategoryHelp.builder()
                .desc("help.category.clip.manage.desc")
                .cmd(CommandHelp.builder("clear").desc("help.cmd.clip.clear").build())
                .cmd(CommandHelp.builder("info").desc("help.cmd.clip.info").build())
                .build())
            .sub("history", CategoryHelp.builder()
                .desc("help.category.history.clip.desc")
                .cmd(CommandHelp.builder("history").desc("help.cmd.clip.history.list").build())
                .cmd(CommandHelp.builder("history undo").desc("help.cmd.history.clip.undo").next("history redo").build())
                .cmd(CommandHelp.builder("history redo").desc("help.cmd.history.clip.redo").prev("history undo").build())
                .cmd(CommandHelp.builder("history slot <n>").desc("help.cmd.clip.history.slot").build())
                .build())
            .build());

        // Shape category (player position based)
        registry.put("shape", CategoryHelp.builder()
            .desc("help.category.shape.desc")
            .example("/bp shape sphere stone 10", "/bp shape cyl glass 5 20")
            .sub("basic", CategoryHelp.builder()
                .desc("help.category.shape.basic.desc")
                .cmd(CommandHelp.builder("sphere <block> <r>").desc("help.cmd.shape.sphere").next("history undo").build())
                .cmd(CommandHelp.builder("hsphere <block> <r>").desc("help.cmd.shape.hsphere").next("history undo").build())
                .cmd(CommandHelp.builder("cyl <block> <r> <h>").desc("help.cmd.shape.cyl").next("history undo").build())
                .cmd(CommandHelp.builder("hcyl <block> <r> <h>").desc("help.cmd.shape.hcyl").next("history undo").build())
                .build())
            .sub("advanced", CategoryHelp.builder()
                .desc("help.category.shape.advanced.desc")
                .cmd(CommandHelp.builder("pyramid <block> <size>").desc("help.cmd.shape.pyramid").next("history undo").build())
                .cmd(CommandHelp.builder("cone <block> <r> <h>").desc("help.cmd.shape.cone").next("history undo").build())
                .cmd(CommandHelp.builder("torus <block> <R> <r>").desc("help.cmd.shape.torus").next("history undo").build())
                .cmd(CommandHelp.builder("dome <block> <r>").desc("help.cmd.shape.dome").next("history undo").build())
                .cmd(CommandHelp.builder("ellipsoid <block> <rx> <ry> <rz>").desc("help.cmd.shape.ellipsoid").next("history undo").build())
                .build())
            .sub("nature", CategoryHelp.builder()
                .desc("help.category.shape.nature.desc")
                .cmd(CommandHelp.builder("forest <type> <radius>").desc("help.cmd.shape.forest").next("history undo").build())
                .cmd(CommandHelp.builder("pumpkins [radius]").desc("help.cmd.shape.pumpkins").next("history undo").build())
                .cmd(CommandHelp.builder("flora [radius] [density]").desc("help.cmd.edit.flora").next("history undo").build())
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

        // Brush category
        registry.put("brush", CategoryHelp.builder()
            .desc("help.category.brush.desc")
            .example("/bp brush sphere stone 5", "/bp brush smooth 3")
            .sub("shape", CategoryHelp.builder()
                .desc("help.category.brush.shape.desc")
                .cmd(CommandHelp.builder("sphere <block> <r>").desc("help.cmd.brush.sphere").next("use item").build())
                .cmd(CommandHelp.builder("cyl <block> <r> <h>").desc("help.cmd.brush.cyl").next("use item").build())
                .cmd(CommandHelp.builder("clipboard").desc("help.cmd.brush.clipboard").prev("clip copy").next("use item").build())
                .cmd(CommandHelp.builder("set <block> [r]").desc("help.cmd.brush.set").next("use item").build())
                .build())
            .sub("terrain", CategoryHelp.builder()
                .desc("help.category.brush.terrain.desc")
                .cmd(CommandHelp.builder("smooth [r]").desc("help.cmd.brush.smooth").next("use item").build())
                .cmd(CommandHelp.builder("raise [r]").desc("help.cmd.brush.raise").next("use item").build())
                .cmd(CommandHelp.builder("lower [r]").desc("help.cmd.brush.lower").next("use item").build())
                .cmd(CommandHelp.builder("gravity [r]").desc("help.cmd.brush.gravity").next("use item").build())
                .cmd(CommandHelp.builder("erosion [r]").desc("help.cmd.brush.erosion").next("use item").build())
                .build())
            .sub("utility", CategoryHelp.builder()
                .desc("help.category.brush.utility.desc")
                .cmd(CommandHelp.builder("extinguish [r]").desc("help.cmd.brush.extinguish").next("use item").build())
                .cmd(CommandHelp.builder("snow [r]").desc("help.cmd.brush.snow").next("use item").build())
                .cmd(CommandHelp.builder("butcher [r]").desc("help.cmd.brush.butcher").next("use item").build())
                .build())
            .sub("manage", CategoryHelp.builder()
                .desc("help.category.brush.manage.desc")
                .cmd(CommandHelp.builder("none").desc("help.cmd.brush.none").build())
                .cmd(CommandHelp.builder("info").desc("help.cmd.brush.info").build())
                .cmd(CommandHelp.builder("list").desc("help.cmd.brush.list").build())
                .cmd(CommandHelp.builder("mask <mask>").desc("help.cmd.brush.mask").build())
                .cmd(CommandHelp.builder("size <size>").desc("help.cmd.brush.size").build())
                .build())
            .sub("history", CategoryHelp.builder()
                .desc("help.category.history.brush.desc")
                .cmd(CommandHelp.builder("history undo").desc("help.cmd.history.brush.undo").next("history redo").build())
                .cmd(CommandHelp.builder("history redo").desc("help.cmd.history.brush.redo").prev("history undo").build())
                .build())
            .build());

        // Tool category
        registry.put("tool", CategoryHelp.builder()
            .desc("help.category.tool.desc")
            .example("/bp tool tree oak", "/bp tool repl stone")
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
            .build());

        // Utility category (player position based)
        registry.put("util", CategoryHelp.builder()
            .desc("help.category.util.desc")
            .example("/bp util drain 10", "/bp util butcher 50", "/bp util calc 2^10")
            .sub("mask", CategoryHelp.builder()
                .desc("help.category.util.mask.desc")
                .cmd(CommandHelp.builder("mask [mask]").desc("help.cmd.util.mask").build())
                .cmd(CommandHelp.builder("gmask [mask]").desc("help.cmd.util.gmask").build())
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
            .sub("remove", CategoryHelp.builder()
                .desc("help.category.util.remove.desc")
                .cmd(CommandHelp.builder("removeabove <size> [height]").desc("help.cmd.util.removeabove").build())
                .cmd(CommandHelp.builder("removebelow <size> [depth]").desc("help.cmd.util.removebelow").build())
                .cmd(CommandHelp.builder("removenear <block> <size>").desc("help.cmd.util.removenear").build())
                .cmd(CommandHelp.builder("replacenear <size> <from> <to>").desc("help.cmd.util.replacenear").build())
                .build())
            .sub("fill", CategoryHelp.builder()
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

        // Job category (async job control)
        registry.put("job", CategoryHelp.builder()
            .desc("help.category.job.desc")
            .example("/bp job status", "/bp job pause", "/bp job cancel all")
            .cmd(CommandHelp.builder("status").desc("help.cmd.job.status").build())
            .cmd(CommandHelp.builder("list").desc("help.cmd.job.list").build())
            .cmd(CommandHelp.builder("pause [id|all]").desc("help.cmd.job.pause").next("resume").build())
            .cmd(CommandHelp.builder("resume [id|all]").desc("help.cmd.job.resume").prev("pause").build())
            .cmd(CommandHelp.builder("stop [id|all]").desc("help.cmd.job.stop").build())
            .cmd(CommandHelp.builder("cancel [id|all]").desc("help.cmd.job.cancel").build())
            .cmd(CommandHelp.builder("priority <id> <1-10>").desc("help.cmd.job.priority").build())
            .build());

        // Alias category
        registry.put("alias", CategoryHelp.builder()
            .desc("help.category.alias.desc")
            .example("/bp alias add <name> <cmd>", "/bp alias list", "/bp alias run <name>")
            .sub("manage", CategoryHelp.builder()
                .desc("help.category.alias.manage.desc")
                .cmd(CommandHelp.builder("add <name> <command>").desc("help.cmd.alias.add").next("run", "list").build())
                .cmd(CommandHelp.builder("remove <name>").desc("help.cmd.alias.remove").prev("list").build())
                .cmd(CommandHelp.builder("rename <old> <new>").desc("help.cmd.alias.rename").prev("add").build())
                .cmd(CommandHelp.builder("list").desc("help.cmd.alias.list").prev("add").next("run", "remove").build())
                .cmd(CommandHelp.builder("info <name>").desc("help.cmd.alias.info").prev("list").build())
                .cmd(CommandHelp.builder("run <name>").desc("help.cmd.alias.run").prev("add").build())
                .cmd(CommandHelp.builder("clear confirm").desc("help.cmd.alias.clear").prev("remove").build())
                .build())
            .sub("share", CategoryHelp.builder()
                .desc("help.category.alias.share.desc")
                .cmd(CommandHelp.builder("share <name> <player>").desc("help.cmd.alias.share").prev("add").next("unshare").build())
                .cmd(CommandHelp.builder("unshare <name> <player>").desc("help.cmd.alias.unshare").prev("share").build())
                .cmd(CommandHelp.builder("global <name>").desc("help.cmd.alias.global").prev("add").next("unglobal").build())
                .cmd(CommandHelp.builder("unglobal <name>").desc("help.cmd.alias.unglobal").prev("global").build())
                .cmd(CommandHelp.builder("listglobal").desc("help.cmd.alias.listglobal").build())
                .build())
            .build());

        // Schematic category (3dio module placeholder)
        registry.put("schem", CategoryHelp.builder()
            .desc("help.category.schem.desc")
            .example("/bp schem load <name>", "/bp schem save <name>")
            .cmd(CommandHelp.builder("load <name>").desc("help.cmd.schem.load").next("clip paste").build())
            .cmd(CommandHelp.builder("save <name>").desc("help.cmd.schem.save").prev("sel complete").build())
            .cmd(CommandHelp.builder("list").desc("help.cmd.schem.list").build())
            .cmd(CommandHelp.builder("paste").desc("help.cmd.schem.paste").prev("load").build())
            .cmd(CommandHelp.builder("delete <name>").desc("help.cmd.schem.delete").build())
            .cmd(CommandHelp.builder("formats").desc("help.cmd.schem.formats").build())
            .cmd(CommandHelp.builder("snapshot list").desc("help.cmd.schem.snapshot.list").build())
            .cmd(CommandHelp.builder("snapshot use <name>").desc("help.cmd.schem.snapshot.use").build())
            .cmd(CommandHelp.builder("restore").desc("help.cmd.schem.restore").prev("snapshot use").build())
            .build());

        // System category
        registry.put("sys", CategoryHelp.builder()
            .desc("help.category.sys.desc")
            .example("/bp sys limit", "/bp sys config")
            .cmd("limit", "help.cmd.sys.limit")
            .cmd("mask", "help.cmd.sys.mask")
            .cmd("config", "help.cmd.sys.config")
            .cmd("info", "help.cmd.sys.info")
            .build());

        // Generation category
        registry.put("gen", CategoryHelp.builder()
            .desc("help.category.gen.desc")
            .example("/bp maze", "/bp generate stone x^2+y^2+z^2<100")
            .cmd(CommandHelp.builder("/bp maze [wallBlock] [roomSize]").desc("help.cmd.gen.maze").prev("sel complete").next("history undo").build())
            .cmd(CommandHelp.builder("/bp generate <pattern> <expression>").desc("help.cmd.gen.generate").prev("sel complete").next("history undo").build())
            .cmd(CommandHelp.builder("/bp generatebiome <biome>").desc("help.cmd.gen.generatebiome").prev("sel complete").build())
            .cmd(CommandHelp.builder("/bp heightmap <file> <pattern> [maxHeight]").desc("help.cmd.gen.heightmap").prev("sel complete").build())
            .cmd(CommandHelp.builder("/bp layers <layers>").desc("help.cmd.gen.layers").prev("sel complete").build())
            .build());

        // Args category (custom patterns/flags like WorldEdit)
        registry.put("args", CategoryHelp.builder()
            .desc("help.category.args.desc")
            .example("/bp args add blocks stone,dirt", "/bp edit set $blocks", "/bp args list")
            .sub("personal", CategoryHelp.builder()
                .desc("help.category.args.personal.desc")
                .cmd(CommandHelp.builder("add <name> <value>").desc("help.cmd.args.add").next("list").build())
                .cmd(CommandHelp.builder("remove <name>").desc("help.cmd.args.remove").build())
                .cmd(CommandHelp.builder("list").desc("help.cmd.args.list").build())
                .cmd(CommandHelp.builder("info <name>").desc("help.cmd.args.info").build())
                .cmd(CommandHelp.builder("clear").desc("help.cmd.args.clear").build())
                .build())
            .sub("global", CategoryHelp.builder()
                .desc("help.category.args.global.desc")
                .cmd(CommandHelp.builder("global add <name> <value>").desc("help.cmd.args.global.add").build())
                .cmd(CommandHelp.builder("global remove <name>").desc("help.cmd.args.global.remove").build())
                .cmd(CommandHelp.builder("global list").desc("help.cmd.args.global.list").build())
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
            .build());

        // Macro category (command recording/playback)
        registry.put("macro", CategoryHelp.builder()
            .desc("help.category.macro.desc")
            .example("/bp macro record build1", "/bp sel pos1 ...", "/bp macro stop", "/bp macro play build1")
            .sub("record", CategoryHelp.builder()
                .desc("help.category.macro.record.desc")
                .cmd(CommandHelp.builder("record <name>").desc("help.cmd.macro.record").next("stop", "cancel").build())
                .cmd(CommandHelp.builder("stop").desc("help.cmd.macro.stop").prev("record").next("play").build())
                .cmd(CommandHelp.builder("cancel").desc("help.cmd.macro.cancel").prev("record").build())
                .build())
            .sub("playback", CategoryHelp.builder()
                .desc("help.category.macro.playback.desc")
                .cmd(CommandHelp.builder("play <name>").desc("help.cmd.macro.play").prev("record").build())
                .cmd(CommandHelp.builder("list").desc("help.cmd.macro.list").build())
                .cmd(CommandHelp.builder("info <name>").desc("help.cmd.macro.info").build())
                .cmd(CommandHelp.builder("delete <name>").desc("help.cmd.macro.delete").build())
                .build())
            .build());


        return registry;
    }

    
}
