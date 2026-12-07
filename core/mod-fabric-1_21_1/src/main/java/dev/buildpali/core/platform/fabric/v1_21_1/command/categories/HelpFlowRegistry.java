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
        flow("sel refine").prev("sel pos2").next("edit", "clip copy").related("sel adjust");
        for (String s : new String[]{"sphere", "cyl", "ellipsoid", "fuzzy", "grow"}) flow("sel " + s).next("edit", "clip copy");
        flow("sel sphere").related("sel cyl", "sel ellipsoid");
        flow("sel fuzzy").related("sel grow");

        // ---- edit: on the selection, undone like any edit
        flow("edit").prev("sel").next("history undo");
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
        flow("edit air").related("edit set");
        flow("edit light").related("world lighting");
        flow("edit deform").related("gen deform", "tool brush deform");

        // ---- clip: copy or cut the selection, turn it, paste it
        flow("clip copy").prev("sel").next("clip paste", "clip transform", "schem save", "tool brush clipboard").related("clip lazycopy", "clip cut");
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
        flow("history brush").related("tool brush history");
        flow("history brush undo").next("history brush redo");
        flow("history branches").next("history switch", "history branch");
        flow("history snapshot").next("history snapshots", "history restore");
        flow("history snapshots").next("history restore", "history delsnap");
        flow("history snap").related("history snapshots");
        flow("history tz").related("history snap");
        flow("history distr").related("sel distr");

        // ---- shape: placed where you stand, undone like an edit
        flow("shape").next("history undo");
        flow("shape sphere").related("tool brush sphere", "sel sphere");
        flow("shape cylinder").related("tool brush cylinder", "sel cyl");
        flow("shape cuboid").related("edit set");
        flow("shape circle").related("tool brush circle");
        flow("shape ellipsoid").related("sel ellipsoid");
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

        // ---- gen
        for (String g : new String[]{"maze", "generate", "generatebiome", "heightmap", "layers"}) flow("gen " + g).prev("sel");
        for (String g : new String[]{"maze", "generate", "generatebiome", "heightmap", "layers", "image", "feature", "structure",
                "surface", "blob", "ores", "tree", "ore", "noise", "caves", "recipe"}) {
            flow("gen " + g).next("history undo");
        }
        flow("gen generate").related("gen generatebiome", "sys calc");
        flow("gen generatebiome").related("world setbiome");
        flow("gen image").related("gen heightmap", "tool brush image");
        flow("gen heightmap").related("tool brush heightmap");
        flow("gen feature").related("gen structure", "tool featureplacer");
        flow("gen structure").related("tool structureplacer");
        flow("gen tree").related("tool tree", "edit forest");
        flow("gen ore").related("gen ores");
        flow("gen caves").related("gen noise");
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
        flow("schem materials").related("sel count", "sel distr");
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
        flow("tool brush smask").related("mask source");
        flow("tool brush transform").related("mask gtransform");
        flow("tool brush primary").related("tool brush secondary");
        flow("tool brush size").related("tool brush scroll");
        flow("tool brush save").next("tool brush saved", "tool brush load");
        flow("tool brush saved").next("tool brush load");
        flow("tool brush history").related("history brush");
        flow("tool brush history undo").next("tool brush history redo");

        // ---- util
        flow("mask set").related("mask syntax", "mask source", "tool brush mask");
        flow("mask source").related("tool brush smask");
        flow("mask gtransform").related("tool brush transform");
        flow("mask gtexture").related("mask set");
        flow("sys limit").next("sys job").related("sys timeout");
        flow("sys perf").related("sys physics", "sys fast", "sys speed");
        flow("sys placement").related("clip paste", "sys toggleplace");
        flow("sel count").related("sel distr", "mask syntax");
        flow("sel distr").related("schem materials");
        flow("sys calc").related("gen generate");
        flow("sys searchitem").related("edit set", "sel count", "sel distr");
        flow("world pregen").prev("sel").next("world pregen status").related("edit set", "world pregen stop");
        flow("world pregen status").related("world pregen stop", "edit set");
        flow("world pregen stop").related("world pregen status", "sys job cancel");
        flow("near drain").related("near fixwater", "near fixlava");
        flow("near fixwater").related("near fixlava");
        flow("near removeabove").related("near removebelow");
        flow("near removenear").related("near replacenear");
        flow("near replacenear").related("edit replace");
        flow("near fill").related("near fillr");
        flow("near butcher").related("near remove", "tool brush butcher");
        flow("world setbiome").prev("sel").next("history undo").related("world biomelist", "world biomeinfo", "gen generatebiome");
        flow("world biomelist").next("world setbiome");
        flow("world biomeinfo").related("world biomelist");
        flow("world setblocklight").prev("sel").next("history undo").related("world setskylight");
        flow("world setskylight").prev("sel").next("history undo");
        flow("world removelighting").prev("sel").next("world fixlighting", "history undo");
        flow("world fixlighting").related("edit light");
        flow("near extinguish").related("tool brush extinguish");

        // ---- nav
        flow("nav jumpto").related("nav thru", "tool navwand");
        flow("nav ascend").related("nav descend", "nav up");
        flow("nav up").related("nav ceil");
        flow("nav unstuck").related("nav ascend");

        // ---- sys
        flow("sys tips").related("help");
        flow("sys args clear").related("sys args remove");
        flow("sys config").related("sys info", "sys reload");
        flow("sys info").related("sys threads", "sys report");
        flow("sys gui").related("sys menu");
        flow("sys menu").related("sys gui open", "sys gui tutorial");
        flow("sys preset list").next("sys preset info", "sys preset enable", "sys preset disable", "sys preset export", "sys preset remove");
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
        flow("sys macro root").related("sys macro unroot", "sys alias root");
        flow("sys args add").next("sys args list", "pattern").related("sys args global add");
        flow("sys args list").next("sys args info", "sys args remove");
        flow("sys args builtin").related("pattern", "mask syntax");
        flow("sys args global add").next("sys args global list");
        flow("sys args global list").next("sys args global remove");
        flow("sys flag set").next("sys flag list").related("sys alias add");
        flow("sys flag list").next("sys flag remove");
        flow("sys flag remove").related("sys flag list");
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
