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
        flow("tool give selection").next("selection pos1", "selection pos2").related("tool bind selection");
        flow("selection pos1").next("selection pos2").related("selection pos1 ray");
        flow("selection pos2").next("edit", "clip copy", "selection adjust").related("selection pos2 ray");
        flow("selection pos1 ray").next("selection pos2 ray");
        flow("selection pos2 ray").next("edit", "clip copy");
        flow("selection adjust").prev("selection basic").next("edit", "clip copy");
        flow("selection expand").related("selection contract", "selection expandvert");
        flow("selection inset").related("selection outset");
        flow("selection trim").related("selection contract");
        flow("selection chunk").next("edit", "clip copy").related("world chunkinfo", "selection listchunks");
        flow("selection info").related("selection size", "selection region list");
        flow("selection undo").next("selection redo").related("history selection");
        flow("selection clear").related("selection undo");
        flow("selection region save").next("selection region list", "selection union").related("selection region delete", "selection region clear");
        flow("selection region list").next("selection region delete", "selection region clear").related("selection region save");
        flow("selection region delete").related("selection region list", "selection region clear");
        flow("selection region clear").related("selection region list");
        flow("selection wand").related("tool give selection", "tool bind selection", "selection wand mode");
        flow("tool bind command").related("tool info", "tool unbind");
        flow("selection union").related("selection intersect", "selection subtract", "selection wand mode");
        flow("selection lasso").related("selection lasso3d");
        flow("selection lasso3d").related("selection lasso");
        flow("selection face").next("edit", "clip copy").related("selection fuzzy");
        flow("selection lasso add").next("selection lasso finish");
        flow("selection lasso finish").next("edit", "clip copy");
        flow("selection lasso3d add").next("selection lasso3d finish");
        flow("selection lasso3d finish").next("edit", "clip copy");
        flow("selection refine").prev("selection pos2").next("edit", "clip copy").related("selection adjust");
        for (String s : new String[]{"sphere", "cylinder", "ellipsoid", "fuzzy", "grow"}) flow("selection " + s).next("edit", "clip copy");
        flow("selection sphere").related("selection cylinder", "selection ellipsoid");
        flow("selection fuzzy").related("selection grow");

        // ---- edit: on the selection, undone like any edit
        flow("edit").prev("selection").next("history undo");
        flow("edit set").related("edit replace", "pattern");
        flow("edit replace").related("edit swap", "edit remap", "mask syntax", "pattern");
        flow("edit swap").related("edit remap");
        flow("edit walls").related("edit faces");
        flow("edit faces").related("edit hollow");
        flow("edit line").related("tool brush line");
        flow("edit smooth").related("edit naturalize", "edit snowsmooth", "tool brush smooth");
        flow("edit naturalize").related("edit overlay", "edit green");
        flow("edit overlay").related("edit lay");
        flow("edit flora").related("edit forest", "near flora");
        flow("edit forest").related("near forest", "gen tree");
        flow("edit snow").related("edit thaw", "edit snowsmooth");
        flow("edit move").related("edit stack", "edit clone", "clip cut");
        flow("edit stack").related("edit clone");
        flow("edit rotate").related("edit flip", "clip rotate");
        flow("edit flip").related("clip flip");
        flow("edit extrude").related("edit move");
        flow("edit regen").related("gen");
        flow("edit fall").related("tool brush gravity");
        flow("edit relight").related("world lighting");
        flow("edit deform").related("gen deform", "tool brush deform");

        // ---- clip: copy or cut the selection, turn it, paste it
        flow("clip copy").prev("selection").next("clip paste", "clip transform", "schem save", "tool brush clipboard").related("clip lazycopy", "clip cut");
        flow("clip lazycopy").prev("selection").next("clip paste");
        flow("clip cut").prev("selection").next("clip paste").related("edit move");
        flow("clip paste").prev("schem load").next("history undo").related("clip info");
        flow("clip transform").prev("clip copy").next("clip paste");
        flow("clip rotate").related("edit rotate");
        flow("clip flip").related("edit flip");
        flow("clip scale").prev("clip copy").next("clip paste").related("clip rotate");
        flow("clip apply").prev("clip copy").next("clip paste");
        flow("clip info").related("history clip", "clip list");
        flow("clip clear").related("schem clear");
        flow("clip save").prev("clip copy").next("clip load").related("clip list", "schem save");
        flow("clip load").next("clip paste").related("schem load");
        flow("clip list").next("clip load", "clip delete");
        flow("clip share").prev("clip copy").related("schem code");

        // ---- history
        flow("history undo").next("history redo").related("history list", "history info");
        flow("history list").next("history undo").related("history find");
        flow("history find").next("history rollback");
        flow("history rollback").next("history undo").related("history rerun");
        flow("history rerun").next("history undo").related("history rollback");
        flow("history clear").related("history clearall");
        flow("history block").related("history undo");
        flow("history selection undo").next("history selection redo").related("selection undo");
        flow("history selection clear").related("selection clear");
        flow("history clip list").next("history clip slot").related("history clip clear", "clip info");
        flow("history clip undo").next("history clip redo").related("history clip list");
        flow("history clip slot").prev("history clip list").next("clip paste");
        flow("history clip clear").related("clip clear");
        flow("history brush").related("tool brush history");
        flow("history brush undo").next("history brush redo");
        flow("history branches").next("history switch");
        flow("history snapshot save").next("history snapshot list", "history snapshot restore");
        flow("history snapshot list").next("history snapshot use", "history snapshot select", "history snapshot delete");
        flow("history snapshot restore").prev("history snapshot save").related("history undo", "history snapshot use");
        flow("history snapshot delete").related("history snapshot list");
        flow("history snapshot use").next("history snapshot restore").related("history snapshot select");
        flow("history snapshot select").next("history snapshot restore").related("history snapshot use");
        flow("history snapshot before").next("history snapshot restore").related("history snapshot after", "history tz");
        flow("history snapshot after").next("history snapshot restore").related("history snapshot before", "history tz");
        flow("history tz").related("history snapshot before", "history snapshot after");
        flow("history distr").related("selection distr");

        // ---- shape: placed where you stand, undone like an edit
        flow("shape").next("history undo");
        flow("shape sphere").related("tool brush sphere", "selection sphere");
        flow("shape cylinder").related("tool brush cylinder", "selection cylinder");
        flow("shape cuboid").related("edit set");
        flow("shape circle").related("tool brush circle");
        flow("shape ellipsoid").related("selection ellipsoid");
        flow("shape pyramid").related("shape cone");
        flow("shape dome").related("shape sphere");
        flow("near forest").related("edit forest", "gen tree");
        flow("near flora").related("edit flora", "near pumpkins");
        flow("near pumpkins").related("near flora", "near forest");

        // ---- object: scan the world into objects, pick one, change it
        flow("object scan").next("object list", "object select").related("object analyze");
        flow("object list").next("object select");
        flow("object select").next("object info", "object move", "object rotate", "object flip", "object clone", "object delete",
            "object replace").related("object target", "object deselect");
        flow("object next").related("object prev", "object select");
        flow("object target").related("object next");
        flow("object recipe").related("object analyze");
        flow("object archive").next("object archive save", "object archive load", "object archive paste", "object archive list", "object archive info", "object archive delete");
        flow("object archive save").next("object archive list", "object archive load").related("object archive paste");
        flow("object archive load").prev("object archive save").next("object move").related("object archive paste");
        flow("object archive paste").prev("object archive save").next("history undo").related("object archive load");
        flow("object archive list").next("object archive info", "object archive load", "object archive paste", "object archive delete");
        flow("object archive info").prev("object archive list").related("object archive load", "object archive delete");
        flow("object archive delete").related("object archive list");

        // ---- gen
        for (String g : new String[]{"maze", "generate", "generatebiome", "heightmap", "layers"}) flow("gen " + g).prev("selection");
        for (String g : new String[]{"maze", "generate", "generatebiome", "heightmap", "layers", "image", "feature", "structure",
                "surface", "blob", "ores", "tree", "ore", "noise", "caves", "recipe"}) {
            flow("gen " + g).next("history undo");
        }
        flow("gen generate").related("gen generatebiome", "sys calc");
        flow("gen generatebiome").related("edit biome set");
        flow("gen image").related("gen heightmap", "tool brush image");
        flow("gen heightmap").related("tool brush heightmap");
        flow("gen feature").related("gen structure", "tool featureplacer");
        flow("gen structure").related("tool structureplacer");
        flow("gen tree").related("tool tree", "edit forest");
        flow("gen ore").related("gen ores");
        flow("gen caves").related("edit noise");
        flow("gen curve").related("tool brush spline");
        flow("gen curve waypoint").next("gen curve run").related("gen curve list", "gen curve clear");
        flow("gen curve run").next("history undo");
        flow("gen deform").next("history undo").related("tool brush deform", "edit deform");

        // ---- schem: the clipboard kept as files
        flow("schem save").prev("clip copy").next("schem list").related("clip save", "schem export");
        flow("schem list").next("schem load", "schem paste", "schem delete", "schem move");
        flow("schem load").next("clip paste").related("schem paste", "schem loadall");
        flow("schem paste").next("history undo");
        flow("schem loadall").next("clip paste", "tool brush clipboard").related("schem unload");
        flow("schem clear").related("schem unload");
        flow("schem code").prev("clip copy").related("clip share");
        flow("schem export").prev("clip copy").related("schem formats");
        flow("schem materials").related("selection count", "selection distr");
        // /bp schem verify is the 3D I/O module's: its steps only when that module is there to register it
        if (net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("buildpali-3dio")) {
            flow("schem verify start").next("schem verify status", "schem verify stop");
        }

        // ---- tool: a job bound to the item in hand
        flow("tool bind selection").next("selection pos1", "selection pos2").related("tool give selection", "tool farwand");
        flow("tool farwand").next("selection pos1", "selection pos2");
        flow("tool navwand").next("nav jumpto", "nav thru");
        flow("tool replace").related("tool cycler", "tool lrbuild");
        flow("tool flood").related("tool replace");
        flow("tool featureplacer").related("gen feature");
        flow("tool structureplacer").related("gen structure");
        flow("tool target").related("tool targetoffset", "tool range", "tool tracemask");
        flow("tool stacker").related("edit stack");
        flow("tool tree").related("tool deletetree", "gen tree");
        flow("tool blockinfo").related("tool inspect");
        flow("tool bind").next("tool info", "tool unbind").related("tool list");
        flow("tool none").related("tool unbind", "tool info", "tool list");
        flow("tool info").related("tool list");
        flow("tool superpickaxe").next("tool info", "tool none");

        // ---- brush: bound to the item in hand, then used; its size, mask and the rest after
        for (String g : new String[]{"tool brush shape", "tool brush terrain", "tool brush path", "tool brush utility"}) flow(g).next("tool brush manage", "history undo");
        for (String b : new String[]{"sphere", "cylinder", "stencil", "pull", "populateschematic", "surface", "command", "scattercommand",
                "structure", "recursive", "heightmap", "deform", "dilate", "morph", "snowsmooth", "feature", "extinguish", "line", "fill",
                "gradient", "splatter", "noise", "layer", "texture", "scatter"}) {
            flow("tool brush " + b).next("tool brush manage", "history undo");
        }
        flow("tool brush manage").prev("tool brush shape", "tool brush terrain", "tool brush path", "tool brush utility");
        flow("tool brush apply").prev("tool brush shape", "tool brush terrain", "tool brush path", "tool brush utility").next("history undo");
        flow("tool brush sphere").related("shape sphere");
        flow("tool brush cylinder").related("shape cylinder");
        flow("tool brush clipboard").prev("clip copy", "schem loadall");
        flow("tool brush sweep").prev("clip copy");
        flow("tool brush smooth").related("tool brush erosion", "tool brush snowsmooth", "edit smooth");
        flow("tool brush raise").related("tool brush lower");
        flow("tool brush flatten").related("tool brush cliff");
        flow("tool brush paint").related("tool brush texture", "tool brush gradient");
        flow("tool brush gravity").related("edit fall");
        flow("tool brush image").related("tool brush heightmap", "gen image");
        flow("tool brush spline").related("tool brush surfacespline", "tool brush catenary", "gen curve");
        flow("tool brush extinguish").related("near extinguish");
        flow("tool brush butcher").related("near butcher");
        flow("tool brush set").related("edit set");
        flow("tool brush line").related("edit line");
        flow("tool brush snow").related("edit snow");
        flow("tool brush mask").related("mask set", "mask syntax");
        flow("tool brush source").related("mask source");
        flow("tool brush transform").related("mask transform");
        flow("tool brush primary").related("tool brush secondary");
        flow("tool brush size").related("tool brush scroll");
        flow("tool brush save").next("tool brush list", "tool brush load");
        flow("tool brush list").next("tool brush load");
        flow("tool brush history").related("history brush");
        flow("tool brush history undo").next("tool brush history redo");

        // ---- util
        flow("mask set").related("mask syntax", "mask source", "tool brush mask");
        flow("mask source").related("tool brush source");
        flow("mask transform").related("tool brush transform");
        flow("mask texture").related("mask set");
        flow("sys limit").next("sys job").related("sys timeout");
        flow("sys perf").related("sys physics", "sys fast", "sys speed");
        flow("sys placement").related("clip paste", "sys toggleplace");
        flow("selection count").related("selection distr", "mask syntax");
        flow("selection distr").related("schem materials");
        flow("sys calc").related("gen generate");
        flow("sys searchitem").related("edit set", "selection count", "selection distr");
        flow("world pregen").prev("selection").next("world pregen status").related("edit set", "world pregen stop");
        flow("world pregen status").related("world pregen stop", "edit set");
        flow("world pregen stop").related("world pregen status", "sys job cancel");
        flow("near drain").related("near fixwater", "near fixlava");
        flow("near fixwater").related("near fixlava");
        flow("near removeabove").related("near removebelow");
        flow("near remove block").related("near replace");
        flow("near replace").related("edit replace");
        flow("near fill").related("near fillr");
        flow("near butcher").related("near remove entity", "tool brush butcher");
        flow("edit biome set").prev("selection").next("history undo").related("world biome list", "world biome info", "gen generatebiome");
        flow("world biome list").next("edit biome set");
        flow("world biome info").related("world biome list");
        flow("world setblocklight").prev("selection").next("history undo").related("world setskylight");
        flow("world setskylight").prev("selection").next("history undo");
        flow("world removelighting").prev("selection").next("world relight", "history undo");
        flow("world relight").related("edit relight");
        flow("near extinguish").related("tool brush extinguish");

        // ---- nav
        flow("nav jumpto").related("nav thru", "tool navwand");
        flow("nav ascend").related("nav descend", "nav up");
        flow("nav up").related("nav ceil");
        flow("nav unstuck").related("nav ascend");

        // ---- sys
        flow("sys tips").related("help");
        flow("sys args clear").related("sys args delete");
        flow("sys config").related("sys info", "sys reload");
        flow("sys info").related("sys threads", "sys report");
        flow("sys gui").related("sys menu");
        flow("sys menu").related("sys gui open", "sys gui tutorial");
        flow("sys preset list").next("sys preset info", "sys preset enable", "sys preset disable", "sys preset export", "sys preset delete");
        flow("sys preset import").next("sys preset list").related("sys preset export");
        flow("sys trace").related("sys report");
        flow("sys bridge connect").next("sys bridge status").related("sys bridge disconnect");
        flow("sys bridge disconnect").related("sys bridge connect");
        flow("sys bridge status").related("sys bridge connect", "sys bridge disconnect");
        flow("sys cs list").next("sys cs run");
        flow("sys cs run").next("sys cs again");
        flow("sys job status").related("sys job list");
        flow("sys job pause").next("sys job resume").related("sys job stop");
        flow("sys job stop").related("sys job cancel");
        flow("sys macro record").next("sys macro stop", "sys macro cancel");
        flow("sys macro stop").next("sys macro play", "sys macro list");
        flow("sys macro list").next("sys macro play", "sys macro info", "sys macro delete");
        flow("sys macro root").next("sys macro root add", "sys macro root delete").related("sys alias root");
        flow("sys macro root add").next("sys macro root delete").related("sys alias root add");
        flow("sys macro root delete").related("sys macro root add", "sys alias root delete");
        flow("sys args add").next("sys args list", "pattern").related("sys args global add");
        flow("sys args list").next("sys args info", "sys args delete");
        flow("sys args builtin").related("pattern", "mask syntax");
        flow("sys args global add").next("sys args global list");
        flow("sys args global list").next("sys args global delete");
        flow("sys flag set").next("sys flag list").related("sys alias add");
        flow("sys flag list").next("sys flag delete");
        flow("sys flag delete").related("sys flag list");
        flow("sys alias add").next("sys alias list", "sys alias share", "sys alias global add");
        flow("sys alias list").next("sys alias info", "sys alias delete", "sys alias rename");
        flow("sys alias share").next("sys alias unshare");
        flow("sys alias global").next("sys alias global add", "sys alias global delete", "sys alias global list");
        flow("sys alias global add").next("sys alias global list").related("sys alias global delete");
        flow("sys alias global delete").related("sys alias global list");
        flow("sys alias global list").related("sys alias list");
        flow("sys alias root").next("sys alias root add", "sys alias root delete", "sys alias root list");
        flow("sys alias root add").next("sys alias root list").related("sys alias root delete", "sys macro root add");
        flow("sys alias root delete").related("sys alias root list", "sys macro root delete");
        flow("sys alias root list").related("sys alias list");
        flow("sys alias clear").related("sys alias delete");
        flow("sys alias export").next("sys alias import").related("sys alias list");
        flow("sys alias import").next("sys alias list").related("sys alias export");

        // ---- compound history & object archives
        flow("history compound").prev("edit").next("history undo");
        flow("object").related("selection", "clip");
    }
}
