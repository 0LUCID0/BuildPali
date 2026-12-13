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
        flow("selection pos2").next("edit", "clipboard copy", "selection adjust").related("selection pos2 ray");
        flow("selection pos1 ray").next("selection pos2 ray");
        flow("selection pos2 ray").next("edit", "clipboard copy");
        flow("selection adjust").prev("selection basic").next("edit", "clipboard copy");
        flow("selection expand").related("selection contract", "selection expand vertical");
        flow("selection inset").related("selection outset");
        flow("selection trim").related("selection contract");
        flow("selection chunk").next("edit", "clipboard copy").related("world chunkinfo", "selection listchunks");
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
        flow("selection face").next("edit", "clipboard copy").related("selection fuzzy");
        flow("selection lasso add").next("selection lasso finish");
        flow("selection lasso finish").next("edit", "clipboard copy");
        flow("selection lasso3d add").next("selection lasso3d finish");
        flow("selection lasso3d finish").next("edit", "clipboard copy");
        flow("selection refine").prev("selection pos2").next("edit", "clipboard copy").related("selection adjust");
        for (String s : new String[]{"sphere", "cylinder", "ellipsoid", "fuzzy", "grow"}) flow("selection " + s).next("edit", "clipboard copy");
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
        flow("edit overlay").related("edit surface");
        flow("edit flora").related("edit forest", "near flora");
        flow("edit forest").related("near forest", "generate tree");
        flow("edit snow").related("edit thaw", "edit snowsmooth");
        flow("edit move").related("edit stack", "edit clone", "clipboard cut");
        flow("edit stack").related("edit clone");
        flow("edit rotate").related("edit flip", "clipboard rotate");
        flow("edit flip").related("clipboard flip");
        flow("edit extrude").related("edit move");
        flow("edit regenerate").related("generate");
        flow("edit fall").related("tool brush gravity");
        flow("edit relight").related("world lighting");
        flow("edit deform").related("near sculpt", "tool brush deform");
        flow("edit generate").related("edit deform", "system calculate");
        flow("edit ore").related("edit ores");
        flow("edit ores").related("edit ore", "edit caves");
        flow("edit caves").related("edit noise", "edit ores");

        // ---- clip: copy or cut the selection, turn it, paste it
        flow("clipboard copy").prev("selection").next("clipboard paste", "clipboard transform", "schematic save", "tool brush clipboard").related("clipboard lazycopy", "clipboard cut");
        flow("clipboard lazycopy").prev("selection").next("clipboard paste");
        flow("clipboard cut").prev("selection").next("clipboard paste").related("edit move");
        flow("clipboard paste").prev("schematic load").next("history undo").related("clipboard info");
        flow("clipboard transform").prev("clipboard copy").next("clipboard paste");
        flow("clipboard rotate").related("edit rotate");
        flow("clipboard flip").related("edit flip");
        flow("clipboard scale").prev("clipboard copy").next("clipboard paste").related("clipboard rotate");
        flow("clipboard apply").prev("clipboard copy").next("clipboard paste");
        flow("clipboard info").related("history clip", "clipboard list");
        flow("clipboard clear").related("schematic clear");
        flow("clipboard save").prev("clipboard copy").next("clipboard load").related("clipboard list", "schematic save");
        flow("clipboard load").next("clipboard paste").related("schematic load");
        flow("clipboard list").next("clipboard load", "clipboard delete");
        flow("clipboard share").prev("clipboard copy").related("schematic code");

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
        flow("history clip list").next("history clip slot").related("history clip clear", "clipboard info");
        flow("history clip undo").next("history clip redo").related("history clip list");
        flow("history clip slot").prev("history clip list").next("clipboard paste");
        flow("history clip clear").related("clipboard clear");
        flow("history brush").related("tool brush history");
        flow("history brush undo").next("history brush redo");
        flow("history branches").next("history switch");
        flow("history snapshot save").next("history snapshot list", "history snapshot restore");
        flow("history snapshot list").next("history snapshot use", "history snapshot select", "history snapshot delete");
        flow("history snapshot restore").prev("history snapshot save").related("history undo", "history snapshot use");
        flow("history snapshot delete").related("history snapshot list");
        flow("history snapshot use").next("history snapshot restore").related("history snapshot select");
        flow("history snapshot select").next("history snapshot restore").related("history snapshot use");
        flow("history snapshot before").next("history snapshot restore").related("history snapshot after", "history timezone");
        flow("history snapshot after").next("history snapshot restore").related("history snapshot before", "history timezone");
        flow("history timezone").related("history snapshot before", "history snapshot after");
        flow("history distribution").related("selection distribution");

        // ---- shapes: placed where you stand, undone like an edit
        flow("generate sphere").related("tool brush sphere", "selection sphere");
        flow("generate cylinder").related("tool brush cylinder", "selection cylinder");
        flow("generate cuboid").related("edit set");
        flow("generate circle").related("tool brush circle");
        flow("generate ellipsoid").related("selection ellipsoid");
        flow("generate pyramid").related("generate cone");
        flow("generate dome").related("generate sphere");
        flow("near forest").related("edit forest", "generate tree");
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
        for (String g : new String[]{"heightmap"}) flow("generate " + g).prev("selection");
        for (String g : new String[]{"heightmap", "image", "feature", "structure",
                "surface", "blob", "tree"}) {
            flow("generate " + g).next("history undo");
        }
        flow("near biome").related("edit biome set");
        flow("edit maze").prev("selection").next("history undo");
        flow("generate image").related("generate heightmap", "tool brush image");
        flow("generate heightmap").related("tool brush heightmap");
        flow("generate feature").related("generate structure", "tool featureplacer");
        flow("generate structure").related("tool structureplacer");
        flow("generate tree").related("tool tree", "edit forest");
        flow("generate path").related("tool brush spline");
        flow("generate path point").next("generate path line").related("generate path list", "generate path clear");
        flow("generate path line").next("history undo");
        flow("near sculpt").next("history undo").related("tool brush deform", "edit deform");

        // ---- schem: the clipboard kept as files
        flow("schematic save").prev("clipboard copy").next("schematic list").related("clipboard save", "schematic export");
        flow("schematic list").next("schematic load", "schematic paste", "schematic delete", "schematic move");
        flow("schematic load").next("clipboard paste").related("schematic paste", "schematic loadall");
        flow("schematic paste").next("history undo");
        flow("schematic loadall").next("clipboard paste", "tool brush clipboard").related("schematic unload");
        flow("schematic clear").related("schematic unload");
        flow("schematic code").prev("clipboard copy").related("clipboard share");
        flow("schematic export").prev("clipboard copy").related("schematic formats");
        flow("schematic materials").related("selection count", "selection distribution");
        // /bp schematic verify is the 3D I/O module's: its steps only when that module is there to register it
        if (net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("buildpali-3dio")) {
            flow("schematic verify start").next("schematic verify status", "schematic verify stop");
        }

        // ---- tool: a job bound to the item in hand
        flow("tool bind selection").next("selection pos1", "selection pos2").related("tool give selection", "tool farwand");
        flow("tool farwand").next("selection pos1", "selection pos2");
        flow("tool navwand").next("navigate jumpto", "navigate through");
        flow("tool replace").related("tool cycler", "tool longrangebuild");
        flow("tool flood").related("tool replace");
        flow("tool featureplacer").related("generate feature");
        flow("tool structureplacer").related("generate structure");
        flow("tool target").related("tool targetoffset", "tool range", "tool tracemask");
        flow("tool seed").related("tool brush set", "tool replace", "pattern");
        flow("tool stacker").related("edit stack");
        flow("tool tree").related("tool deletetree", "generate tree");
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
        flow("tool brush sphere").related("generate sphere");
        flow("tool brush cylinder").related("generate cylinder");
        flow("tool brush clipboard").prev("clipboard copy", "schematic loadall");
        flow("tool brush sweep").prev("clipboard copy");
        flow("tool brush smooth").related("tool brush erosion", "tool brush snowsmooth", "edit smooth");
        flow("tool brush raise").related("tool brush lower");
        flow("tool brush flatten").related("tool brush cliff");
        flow("tool brush paint").related("tool brush texture", "tool brush gradient");
        flow("tool brush gravity").related("edit fall");
        flow("tool brush image").related("tool brush heightmap", "generate image");
        flow("tool brush spline").related("tool brush surfacespline", "tool brush catenary", "generate path");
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
        flow("system limit").next("system job").related("system timeout");
        flow("system performance").related("system physics", "system fast", "system speed");
        flow("system placement").related("clipboard paste", "system toggleplace");
        flow("selection count").related("selection distribution", "mask syntax");
        flow("selection distribution").related("schematic materials");
        flow("system calculate").related("edit generate");
        flow("system searchitem").related("edit set", "selection count", "selection distribution");
        flow("world pregenerate").prev("selection").next("world pregenerate status").related("edit set", "world pregenerate stop");
        flow("world pregenerate status").related("world pregenerate stop", "edit set");
        flow("world pregenerate stop").related("world pregenerate status", "system job cancel");
        flow("near drain").related("near fixwater", "near fixlava");
        flow("near fixwater").related("near fixlava");
        flow("near removeabove").related("near removebelow");
        flow("near remove block").related("near replace");
        flow("near replace").related("edit replace");
        flow("near fill").related("near fillr");
        flow("near butcher").related("near remove entity", "tool brush butcher");
        flow("edit biome set").prev("selection").next("history undo").related("world biome list", "world biome info", "near biome");
        flow("world biome list").next("edit biome set");
        flow("world biome info").related("world biome list");
        flow("world setblocklight").prev("selection").next("history undo").related("world setskylight");
        flow("world setskylight").prev("selection").next("history undo");
        flow("world removelighting").prev("selection").next("world relight", "history undo");
        flow("world relight").related("edit relight");
        flow("near extinguish").related("tool brush extinguish");

        // ---- nav
        flow("navigate jumpto").related("navigate through", "tool navwand");
        flow("navigate ascend").related("navigate descend", "navigate up");
        flow("navigate up").related("navigate ceil");
        flow("navigate unstuck").related("navigate ascend");

        // ---- sys
        flow("system tips").related("help");
        flow("system arguments clear").related("system arguments delete");
        flow("system configuration").related("system info", "system reload");
        flow("system info").related("system threads", "system report");
        flow("system gui").related("system menu");
        flow("system menu").related("system gui open", "system gui tutorial");
        flow("system preset list").next("system preset info", "system preset enable", "system preset disable", "system preset export", "system preset delete");
        flow("system preset import").next("system preset list").related("system preset export");
        flow("system trace").related("system report");
        flow("system bridge connect").next("system bridge status").related("system bridge disconnect");
        flow("system bridge disconnect").related("system bridge connect");
        flow("system bridge status").related("system bridge connect", "system bridge disconnect");
        flow("system job status").related("system job list");
        flow("system job pause").next("system job resume").related("system job stop");
        flow("system job stop").related("system job cancel");
        flow("system macro record").next("system macro stop", "system macro cancel");
        flow("system macro stop").next("system macro play", "system macro list");
        flow("system macro list").next("system macro play", "system macro info", "system macro delete");
        flow("system macro root").next("system macro root add", "system macro root delete").related("system alias root");
        flow("system macro root add").next("system macro root delete").related("system alias root add");
        flow("system macro root delete").related("system macro root add", "system alias root delete");
        flow("system arguments add").next("system arguments list", "pattern").related("system arguments global add");
        flow("system arguments list").next("system arguments info", "system arguments delete");
        flow("system arguments builtin").related("pattern", "mask syntax");
        flow("system arguments global add").next("system arguments global list");
        flow("system arguments global list").next("system arguments global delete");
        flow("system flag set").next("system flag list").related("system alias add");
        flow("system flag list").next("system flag delete");
        flow("system flag delete").related("system flag list");
        flow("system alias add").next("system alias list", "system alias share", "system alias global add");
        flow("system alias list").next("system alias info", "system alias delete", "system alias rename");
        flow("system alias share").next("system alias unshare");
        flow("system alias global").next("system alias global add", "system alias global delete", "system alias global list");
        flow("system alias global add").next("system alias global list").related("system alias global delete");
        flow("system alias global delete").related("system alias global list");
        flow("system alias global list").related("system alias list");
        flow("system alias root").next("system alias root add", "system alias root delete", "system alias root list");
        flow("system alias root add").next("system alias root list").related("system alias root delete", "system macro root add");
        flow("system alias root delete").related("system alias root list", "system macro root delete");
        flow("system alias root list").related("system alias list");
        flow("system alias clear").related("system alias delete");
        flow("system alias export").next("system alias import").related("system alias list");
        flow("system alias import").next("system alias list").related("system alias export");

        // ---- compound history & object archives
        flow("history compound").prev("edit").next("history undo");
        flow("object").related("selection", "clipboard");
    }
}
