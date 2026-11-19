package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import static dev.buildpali.core.platform.fabric.v1_21_1.command.categories.HelpRegistry.flow;

/**
 * Initializes and registers command workflow relationships (prev, next, related links)
 * for the BuildPali help system.
 */
final class HelpFlowRegistry {

    private HelpFlowRegistry() {}

    static void registerFlows() {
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
        // /bp schem verify is the 3D I/O module's: its steps only when that module is there to register it
        if (net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("buildpali-3dio")) {
            flow("schem verify start").next("schem verify status", "schem verify stop");
        }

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
        flow("util searchitem").related("edit set", "util count", "util distr");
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
        flow("sys alias export").next("sys alias import").related("sys alias list");
        flow("sys alias import").next("sys alias list").related("sys alias export");

        // ---- compound history & object archives
        flow("history compound").prev("edit").next("history undo");
        flow("object").related("sel", "clip");
    }
}
