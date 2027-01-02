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
        flow("selection pos1").next("selection pos2");
        flow("selection pos2").next("edit", "clipboard copy", "selection adjust");
        flow("selection adjust").prev("selection basic").next("edit", "clipboard copy");
        flow("selection expand").related("selection contract", "selection expand max");
        flow("selection inset").related("selection outset");
        flow("selection trim").related("selection contract");
        flow("selection chunk").next("edit", "clipboard copy").related("world chunk info", "selection chunks");
        flow("selection info").related("selection region list");
        flow("selection clear").related("history undo selection");
        flow("selection region save").next("selection region list", "selection union").related("selection region delete", "selection region clear");
        flow("selection region list").next("selection region delete", "selection region clear").related("selection region save");
        flow("selection region delete").related("selection region list", "selection region clear");
        flow("selection region clear").related("selection region list");
        flow("selection wand").related("tool give selection", "tool bind selection", "selection wand mode");
        flow("tool bind command").related("tool info", "tool unbind");
        flow("selection union").related("selection intersect", "selection subtract", "selection wand mode");
        flow("selection lasso").related("selection lasso3d");
        flow("selection lasso3d").related("selection lasso");
        flow("selection face").next("edit", "clipboard copy").related("selection connected");
        flow("selection lasso add").next("selection lasso finish");
        flow("selection lasso finish").next("edit", "clipboard copy");
        flow("selection lasso3d add").next("selection lasso3d finish");
        flow("selection lasso3d finish").next("edit", "clipboard copy");
        flow("selection refine").prev("selection pos2").next("edit", "clipboard copy").related("selection adjust");
        for (String s : new String[]{"sphere", "cylinder", "ellipsoid", "connected", "grow"}) flow("selection " + s).next("edit", "clipboard copy");
        String[] checks = {"gravity", "walk", "water"};
        for (String c : checks) {
            flow("selection check " + c).related(java.util.Arrays.stream(checks).filter(o -> !o.equals(c))
                .map(o -> "selection check " + o).toArray(String[]::new));
        }
        flow("selection sphere").related("selection cylinder", "selection ellipsoid");
        flow("selection connected").related("selection grow");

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
        flow("edit light").related("world lighting");
        flow("edit light relight").related("world relight", "edit light clear");
        flow("edit light block").prev("selection").next("history undo").related("edit light sky");
        flow("edit light sky").prev("selection").next("history undo");
        flow("edit light clear").prev("selection").next("world relight", "history undo");
        flow("edit deform").related("near sculpt", "tool brush deform");
        flow("edit generate").related("edit deform", "system calculate");
        flow("edit ore").related("edit ores");
        flow("edit ores").related("edit ore", "edit caves");
        flow("edit caves").related("edit noise", "edit ores");

        // ---- clip: copy or cut the selection, turn it, paste it
        flow("clipboard copy").prev("selection").next("clipboard paste", "clipboard transform", "schematic save", "tool brush clipboard").related("clipboard cut");
        flow("clipboard cut").prev("selection").next("clipboard paste").related("edit move");
        flow("clipboard paste").prev("schematic load").next("history undo").related("clipboard info");
        flow("clipboard transform").prev("clipboard copy").next("clipboard paste");
        flow("clipboard rotate").related("edit rotate");
        flow("clipboard flip").related("edit flip");
        flow("clipboard scale").prev("clipboard copy").next("clipboard paste").related("clipboard rotate");
        flow("clipboard apply").prev("clipboard copy").next("clipboard paste");
        flow("clipboard info").related("history clipboard list");
        flow("clipboard clear").related("schematic clear");
        flow("clipboard share").prev("clipboard copy").related("schematic code");
        flow("clipboard received").next("clipboard paste").related("clipboard share");

        // ---- history
        flow("history undo").next("history redo").related("history list", "history info");
        flow("history list").next("history undo").related("history find");
        flow("history find").next("history rollback");
        flow("history rollback").next("history undo").related("history rerun");
        flow("history rerun").next("history undo").related("history rollback");
        flow("history clear").related("history clear block");
        flow("history clear block").related("history info");
        flow("history info").related("history list", "history undo");
        flow("history redo block").related("history undo block");
        flow("history redo auto").related("history undo");
        flow("history undo selection").next("history redo selection").related("history selection");
        flow("history clear selection").related("selection clear");
        flow("history clipboard list").next("history clipboard use").related("history clear clipboard", "clipboard info");
        flow("history undo clipboard").next("history redo clipboard").related("history clipboard list");
        flow("history clipboard use").prev("history clipboard list").next("clipboard paste");
        flow("history clear clipboard").related("clipboard clear");
        flow("history tool").next("history undo tool");
        flow("history undo tool").next("history redo tool");
        flow("history clear tool").related("tool unbind");
        flow("history branch list").next("history branch use");
        flow("history snapshot save").next("history snapshot list", "history snapshot restore");
        flow("history snapshot list").next("history snapshot use", "history snapshot delete");
        flow("history snapshot restore").prev("history snapshot save").related("history undo", "history snapshot use");
        flow("history snapshot delete").related("history snapshot list");
        flow("history snapshot use").next("history snapshot restore");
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
        flow("generate torus").related("generate sphere", "generate cylinder");
        flow("generate text").next("history undo");
        // the terrain edits around you: each undone like an edit, the opposites linked
        for (String n : new String[]{"fillgaps", "erode", "fill", "flatten", "gravity", "layer", "lower", "morph", "pull",
                "raise", "scatter", "splatter", "sign", "state"}) flow("near " + n).next("history undo");
        flow("near raise").related("near lower");
        flow("near lower").related("near raise");
        flow("near erode").related("near fillgaps", "edit smooth");
        flow("near fillgaps").related("near erode");
        String[] dress = {"terrain", "decorations", "crops", "clear"};
        for (String d : dress) {
            flow("near dress " + d).next("history undo").related(java.util.Arrays.stream(dress).filter(o -> !o.equals(d))
                .map(o -> "near dress " + o).toArray(String[]::new));
        }

        // ---- object: scan the world into objects, pick one, change it
        flow("object scan").next("object list", "object use").related("object analyze");
        flow("object list").next("object use");
        flow("object use").next("object info", "object move", "object rotate", "object flip", "object clone", "object delete",
            "object species", "object replace").related("object target", "object clear");
        flow("object next").related("object prev", "object use");
        flow("object target").related("object next");
        flow("object repeat").related("object analyze", "history undo");
        flow("object keep").next("history undo").related("object delete", "object list");
        flow("object species").next("history undo").related("object use", "object replace");

        // ---- entity: place a display, then change it
        flow("entity place").next("entity edit", "entity move", "entity rotate", "entity scale").related("history undo");
        flow("entity list").next("entity edit").related("near remove entity");
        flow("entity set").related("entity edit");
        flow("entity move").related("entity rotate", "entity scale", "entity clone");
        flow("entity reset").related("entity rotate", "entity scale");
        flow("entity delete").next("history undo").related("near remove entity");

        // ---- gen
        for (String g : new String[]{"heightmap"}) flow("generate " + g).prev("selection");
        for (String g : new String[]{"heightmap", "image", "feature", "structure",
                "blob", "tree", "maze"}) {
            flow("generate " + g).next("history undo");
        }
        if (net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("buildpali-terrain")) flow("generate terrain").next("history undo");
        flow("near biome").related("edit biome set");
        flow("edit maze").prev("selection").next("history undo").related("generate maze");
        flow("generate maze").next("history undo").related("edit maze");
        flow("generate image").related("generate heightmap", "tool brush image");
        flow("generate heightmap").related("tool brush heightmap");
        flow("generate feature").related("generate structure", "tool bind feature");
        flow("generate structure").related("tool bind structure");
        flow("generate tree").related("tool bind tree", "edit forest");
        flow("generate path").related("tool brush spline");
        flow("generate path point").next("generate path line").related("generate path list", "generate path clear");
        flow("generate path line").next("history undo");
        flow("generate slope").prev("selection").next("history undo").related("edit smooth", "generate path");
        flow("near sculpt").next("history undo").related("tool brush deform", "edit deform");

        // ---- schem: the clipboard and object files
        flow("schematic save").prev("clipboard copy").next("schematic list", "schematic info").related("schematic export");
        flow("schematic list").next("schematic load", "schematic paste", "schematic info", "schematic delete", "schematic move");
        flow("schematic info").prev("schematic list").related("schematic load", "schematic delete");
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
        flow("tool bind selection").next("selection pos1", "selection pos2").related("tool give selection");
        flow("tool bind navwand").next("navigate jumpto", "navigate through");
        flow("tool bind replace").related("tool bind cycler", "tool bind longrangebuild");
        flow("tool bind flood").related("tool bind replace");
        flow("tool bind feature").related("generate feature");
        flow("tool bind structure").related("generate structure");
        flow("tool target").related("tool target offset", "tool range", "tool tracemask");
        flow("tool seed").related("tool brush set", "tool bind replace", "pattern");
        flow("tool bind stacker").related("edit stack");
        flow("tool bind tree").related("tool bind deletetree", "generate tree");
        flow("tool bind blockinfo").related("tool info");
        flow("tool bind").next("tool info", "tool unbind").related("tool list");
        flow("tool unbind").related("tool info", "tool list");
        flow("tool info").related("tool list");
        flow("tool bind superpickaxe").next("tool info", "tool unbind");

        // ---- brush: bound to the item in hand, then used; its size, mask and the rest under tool
        for (String g : new String[]{"tool brush shape", "tool brush terrain", "tool brush path", "tool brush utility"}) flow(g).next("tool manage", "history undo");
        for (String b : new String[]{"sphere", "cylinder", "stencil", "pull", "scatterclipboard", "surface", "command", "scattercommand",
                "structure", "recursive", "heightmap", "deform", "fillgaps", "morph", "snowsmooth", "feature", "extinguish", "line", "fill",
                "gradient", "splatter", "noise", "layer", "texture", "scatter", "erode"}) {
            flow("tool brush " + b).next("tool manage", "history undo");
        }
        flow("tool manage").prev("tool brush shape", "tool brush terrain", "tool brush path", "tool brush utility");
        flow("tool apply").prev("tool brush shape", "tool brush terrain", "tool brush path", "tool brush utility").next("history undo");
        flow("tool brush sphere").related("generate sphere");
        flow("tool brush cylinder").related("generate cylinder");
        flow("tool brush clipboard").prev("clipboard copy", "schematic loadall");
        flow("tool brush sweep").prev("clipboard copy");
        flow("tool brush smooth").related("tool brush erode", "tool brush snowsmooth", "edit smooth");
        flow("tool brush raise").related("tool brush lower");
        flow("tool brush flatten").related("tool brush cliff");
        flow("tool brush paint").related("tool brush texture", "tool brush gradient");
        flow("tool brush gravity").related("edit fall");
        flow("tool brush image").related("tool brush heightmap", "generate image");
        flow("tool brush spline").related("tool brush surfacespline", "tool brush catenary", "generate path");
        flow("tool brush extinguish").related("near extinguish");
        flow("tool brush removemobs").related("near remove mobs");
        flow("tool brush set").related("edit set");
        flow("tool brush line").related("edit line");
        flow("tool brush snow").related("edit snow");
        flow("tool mask").related("mask set", "mask syntax");
        flow("tool source").related("mask source");
        flow("tool transform").related("mask transform");
        flow("tool primary").related("tool secondary");
        flow("tool size").related("tool scroll");
        flow("custom brush save").next("custom brush list", "custom brush load");
        flow("custom brush list").next("custom brush load");

        // ---- util
        flow("mask set").related("mask syntax", "mask source", "tool mask");
        flow("mask source").related("tool source");
        flow("mask transform").related("tool transform");
        flow("mask texture").related("mask set");
        flow("selection count").related("selection distribution", "mask syntax");
        flow("selection distribution").related("schematic materials");
        flow("system calculate").related("edit generate");
        flow("system searchitem").related("edit set", "selection count", "selection distribution");
        flow("world chunk pregenerate").prev("selection").next("world chunk pregenerate status").related("edit set", "world chunk pregenerate stop");
        flow("world chunk pregenerate status").related("world chunk pregenerate stop", "edit set");
        flow("world chunk pregenerate stop").related("world chunk pregenerate status", "system job cancel");
        flow("near drain").related("near fix water", "near fix lava", "near fix liquid");
        flow("near fix water").related("near fix lava", "near fix liquid");
        flow("near fix lava").related("near fix water", "near fix liquid");
        flow("near fix liquid").related("near drain", "near fix water", "near fix lava");
        flow("near remove above").related("near remove below");
        flow("near remove below").related("near remove above");
        flow("near remove block").related("near replace");
        flow("near replace").related("edit replace");
        flow("near remove mobs").related("near remove entity", "tool brush removemobs");
        flow("near remove entity").related("near remove mobs");
        flow("edit biome set").prev("selection").next("history undo").related("world biome list", "world biome info", "near biome");
        flow("world biome list").next("edit biome set");
        flow("world biome info").related("world biome list");
        flow("world relight").related("edit light relight");
        flow("near extinguish").related("tool brush extinguish");

        // ---- nav
        flow("navigate jumpto").related("navigate through", "tool bind navwand");
        flow("navigate ascend").related("navigate descend", "navigate up");
        flow("navigate up").related("navigate ceil");
        flow("navigate unstuck").related("navigate ascend");

        // ---- sys
        flow("system speed").related("system configuration");
        flow("system tips").related("help");
        flow("custom arguments clear").related("custom arguments delete");
        flow("system configuration").related("system info", "system reload");
        flow("system info").related("system threads", "system report");
        flow("system gui").related("system gui open", "system gui tutorial");
        flow("custom preset list").next("custom preset info", "custom preset export", "custom preset delete");
        flow("custom preset import").next("custom preset list").related("custom preset export");
        flow("system trace").related("system report");
        flow("system job status").related("system job list");
        flow("system job pause").next("system job resume").related("system job stop");
        flow("system job stop").related("system job cancel");
        flow("custom macro record").next("custom macro stop", "custom macro cancel");
        flow("custom macro stop").next("custom macro play", "custom macro list");
        flow("custom macro list").next("custom macro play", "custom macro info", "custom macro delete");
        flow("custom macro rename").next("custom macro list").related("custom macro root add");
        flow("custom macro step add").next("custom macro info", "custom macro play").related("custom macro record");
        flow("custom macro step insert").next("custom macro info").related("custom macro step add");
        flow("custom macro step set").next("custom macro info").related("custom macro step insert");
        flow("custom macro step move").next("custom macro info").related("custom macro step delete");
        flow("custom macro step delete").next("custom macro info").related("custom macro step add");
        flow("custom macro root").next("custom macro root add", "custom macro root delete").related("custom alias root");
        flow("custom macro root add").next("custom macro root delete").related("custom alias root add");
        flow("custom macro root delete").related("custom macro root add", "custom alias root delete");
        flow("custom arguments add").next("custom arguments list", "pattern").related("custom arguments global add");
        flow("custom arguments list").next("custom arguments info", "custom arguments delete");
        flow("custom arguments builtin").related("pattern", "mask syntax");
        flow("custom arguments global add").next("custom arguments global list");
        flow("custom arguments global list").next("custom arguments global delete");
        flow("custom flag set").next("custom flag list").related("custom alias add");
        flow("custom flag list").next("custom flag delete");
        flow("custom flag delete").related("custom flag list");
        flow("custom alias add").next("custom alias list", "custom alias share", "custom alias global add");
        flow("custom alias explain").related("custom alias info");
        flow("custom alias list").next("custom alias info", "custom alias explain", "custom alias delete", "custom alias rename");
        flow("custom alias share").next("custom alias unshare");
        flow("custom alias global").next("custom alias global add", "custom alias global delete", "custom alias global list");
        flow("custom alias global add").next("custom alias global list").related("custom alias global delete");
        flow("custom alias global delete").related("custom alias global list");
        flow("custom alias global list").related("custom alias list");
        flow("custom alias root").next("custom alias root add", "custom alias root delete", "custom alias root list");
        flow("custom alias root add").next("custom alias root list").related("custom alias root delete", "custom macro root add");
        flow("custom alias root delete").related("custom alias root list", "custom macro root delete");
        flow("custom alias root list").related("custom alias list");
        flow("custom alias clear").related("custom alias delete");
        flow("custom alias export").next("custom alias import").related("custom alias list");
        flow("custom alias import").next("custom alias list").related("custom alias export");

        // ---- query
        flow("query blocks where").prev("selection").next("edit replace").related("query biomes");
        flow("query biomes").prev("selection").related("query blocks where");
        flow("query history").next("history undo").related("history list");
        flow("query objects").prev("object scan").next("object use").related("object list");

        // ---- compound history & object archives
        flow("history compound").prev("edit").next("history undo");
        flow("object").related("selection", "clipboard");
    }
}
