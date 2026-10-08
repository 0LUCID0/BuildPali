package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;
import dev.buildpali.core.logic.edit.BlockColorTable;
import dev.buildpali.core.logic.edit.BlockColors;
import dev.buildpali.core.logic.texture.FaceFeatures;
import dev.buildpali.core.logic.texture.TextureSimilarity;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.CandidateFilter;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.GradientBuilder;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.SimilarBlocks;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlockColorUpload;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlockFaceTable;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlockTextureColors;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.PaletteReplaceView;
import net.minecraft.block.Block;
import net.minecraft.client.MinecraftClient;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Direction;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld.*;

/**
 * Block picking with another mod's building blocks loaded (run with a block mod in the run folder's mods, e.g. Chipped;
 * without one the case says so and passes nothing). Many mods name a variant after its base block
 * ({@code chipped:red_concrete_tiles}, {@code mosaic_black_concrete}), which gives answers to check against:
 * <ul>
 *   <li>a variant's measured colour is near its base block's — against a control pairing each variant with a random
 *       other base, which must be much further;</li>
 *   <li>the server has this player's table with the mod's blocks, the same colours the client measured;</li>
 *   <li>told red concrete becomes blue concrete, the palette replace turns {@code chipped:red_concrete_tiles} into
 *       {@code chipped:blue_concrete_tiles} by name, and gives no name picks when the anchor changes family;</li>
 *   <li>times: the face table, the upload's longest tick, #color's pick, a ladder, similar blocks, a suggestion row.</li>
 * </ul>
 */
final class ModBlockCases {

    private ModBlockCases() {}

    private static int sentBefore;
    /** The longest a tick may spend on the upload's measuring. */
    static final double MAX_TICK_MS = 50;

    static void add(List<Case> CASES) {
        CASES.add(new Case("bench.dump_faces", 254,
            () -> { },
            () -> { },
            ModBlockCases::dumpFaces, 0));
        CASES.add(new Case("ui.unicode_font_scale", 254,
            () -> { },
            () -> { },
            () -> {
                // auto's pick: {max, framebuffer w, h, unicode} -> expected; the unicode font keeps to even scales
                int[][] cases = {
                    {4, 1920, 1080, 1, 2}, {4, 1920, 1080, 0, 3},   // 1080p: Korean 2 (3 stretched its strokes), English 3
                    {4, 3840, 2160, 1, 4}, {4, 3840, 2160, 0, 4},
                    {6, 3840, 2160, 1, 6}, {3, 1280, 720, 1, 2}, {3, 1280, 720, 0, 2},
                    {2, 854, 480, 1, 2}, {2, 854, 480, 0, 1}, {1, 640, 480, 1, 1}};
                List<String> wrong = new ArrayList<>();
                for (int[] c : cases) {
                    int got = dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorGuiScale.auto(c[0], c[1], c[2], c[3] == 1);
                    if (got != c[4]) wrong.add(java.util.Arrays.toString(c) + " got " + got);
                }
                // the time dial's text: three-quarters only for Latin-font lines
                String[] ko = {"12,345", "3시간 25분"}, en = {"12,345", "3h 25m"}, glyph = {"⌛ 12,345", "3h 25m"};
                java.util.function.Function<String[], Float> dialScale = dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.TimeDial::gameTimeScale;
                if (dialScale.apply(ko) != 1f || dialScale.apply(glyph) != 1f || dialScale.apply(en) != 0.75f) wrong.add("dial text scale");
                if (dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText.needsUnicodeFont("Build tool éàü")) wrong.add("Latin accents taken for unicode");
                return wrong.isEmpty() ? "PASS auto keeps the unicode font at even scales (1080p: Korean 2, English 3; 4K: 4), never 1;"
                    + " the dial's text is three-quarter size only in the Latin font" : "FAIL " + wrong;
            }, 0));
        CASES.add(new Case("ui.icons_distinct", 254,
            () -> { },
            () -> { },
            ModBlockCases::iconsDistinct, 0));
        CASES.add(new Case("bench.icon_map", 254,
            () -> { },
            () -> { },
            () -> {
                // what each 16px icon stands for where the GUI builds its lists: the tool row and the command centre
                StringBuilder out = new StringBuilder();
                for (String[] u : dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.LeftToolGlobalActionsView.iconUses()) {
                    out.append("toolrow.").append(u[0]).append('\t').append(u[1]).append('\t')
                        .append(net.minecraft.text.Text.translatable(u[2]).getString()).append('\t').append(u[3]).append('\n');
                }
                MinecraftClient mc = MinecraftClient.getInstance();
                var scr = mc.currentScreen instanceof dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen s ? s
                    : new dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen();
                int palette = 0;
                for (var e : dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.palette.PaletteCatalog.entries(scr)) {
                    if (e.icon() == null || e.kind() == dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.palette.PaletteEntry.Kind.COMMAND) continue;
                    String path = e.icon().getPath();
                    String name = path.substring(path.lastIndexOf('/') + 1).replace(".png", "");
                    out.append("palette.").append(e.kind().name().toLowerCase(Locale.ROOT)).append('\t').append(e.id()).append('\t')
                        .append(e.label()).append('\t').append(path.contains("icons16") ? name : "[" + path + "]").append('\n');
                    palette++;
                }
                try {
                    java.nio.file.Files.write(mc.runDirectory.toPath().resolve("icon-map.tsv"), out.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
                } catch (java.io.IOException e) {
                    return "FAIL " + e;
                }
                return "PASS icon map written (tool row " + dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.LeftToolGlobalActionsView.iconUses().size()
                    + ", command centre " + palette + ")";
            }, 0));
        CASES.add(new Case("bench.symbol_ui_shots", 254,
            () -> { },
            () -> {
                shotStep = 0;
                shotTicks = 0;
            },
            () -> { },
            () -> {
                MinecraftClient mc = MinecraftClient.getInstance();
                if (!(mc.currentScreen instanceof dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen scr)) {
                    if (shotTicks++ == 0) mc.setScreen(new dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen());
                    return shotTicks > 200;
                }
                shotTicks++;
                switch (shotStep) {
                    case 0 -> {
                        if (shotTicks < 20) return false;
                        scr.activateRightPanel(dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel.PanelType.AI);
                        shotStep = 1;
                        shotTicks = 0;
                    }
                    case 1 -> {
                        if (shotTicks < 10) return false;
                        HarnessUi.screenshot("symbol-ui-ai.png");
                        scr.modals().openRadialMenuModal();
                        shotStep = 2;
                        shotTicks = 0;
                    }
                    case 2 -> {
                        if (shotTicks < 10) return false;
                        HarnessUi.screenshot("symbol-ui-radial.png");
                        // the editor stays open for the cases after this one: close only the radial menu, by a fresh editor
                        mc.setScreen(new dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen());
                        return true;
                    }
                    default -> { return true; }
                }
                return false;
            },
            () -> "PASS shots: symbol-ui-ai.png, symbol-ui-radial.png", 0));
        CASES.add(new Case("bench.symbol_lab", 254,
            () -> { },
            () -> {
                symStep = 0;
                symTicks = 0;
                labScaleWas = MinecraftClient.getInstance().options.getGuiScale().getValue();
                labScreenWas = MinecraftClient.getInstance().currentScreen;
            },
            () -> { },
            ModBlockCases::symbolLabStep,
            () -> "PASS symbol lab shot at scales 1 and 2 (symbol-lab-<scale>.png, symbol-lab.json)", 0));
        CASES.add(new Case("bench.text_lab", 254,
            () -> { },
            () -> {
                labStep = -1;
                labTicks = 0;
                labScales.clear();
                labScaleWas = MinecraftClient.getInstance().options.getGuiScale().getValue();
                labScreenWas = MinecraftClient.getInstance().currentScreen;
            },
            () -> { },
            ModBlockCases::textLabStep,
            () -> "PASS text lab shot at scales " + labScales + " (text-lab-<scale>.png, text-lab.json in the run folder)", 0));
        CASES.add(new Case("bench.text_metrics", 254,
            () -> { },
            () -> { },
            ModBlockCases::textMetrics, 0));
        CASES.add(new Case("bench.human_labels", 254,
            () -> { },
            () -> { },
            ModBlockCases::humanLabels, 0));
        CASES.add(new Case("mods.many_blocks", 254,
            () -> { },
            () -> {
                BlockFaceTable.clear();
                sentBefore = BlockColorUpload.sentCount();
                BlockColorUpload.resetLongestTick();
                BlockColorUpload.resend();
            },
            () -> { },
            () -> BlockColorUpload.sentCount() > sentBefore,
            ModBlockCases::verify, 0));
        CASES.add(new Case("pack.installed", 254,
            () -> { },
            () -> {
                BlockFaceTable.clear();
                sentBefore = BlockColorUpload.sentCount();
                BlockColorUpload.resetLongestTick();
                BlockColorUpload.resend();
            },
            () -> { },
            () -> BlockColorUpload.sentCount() > sentBefore,
            ModBlockCases::verifyPack, 0));
    }

    /**
     * The resource packs the run has on (put in the run folder's options; e.g. a 32px pack that keeps vanilla's look):
     * the pack is really read (stone's sprite at its size), the faces follow it — near the default colours, block by
     * block, against a control pairing each block with a random other — the server has the same table, and the table's
     * time and the upload's longest tick.
     */
    private static String verifyPack() {
        MinecraftClient mc = MinecraftClient.getInstance();
        String me = mc.player.getUuidAsString();
        double longestTick = BlockColorUpload.longestTickMs();
        List<String> fails = new ArrayList<>();
        StringBuilder out = new StringBuilder();
        List<String> packs = new ArrayList<>();
        for (var p : mc.getResourcePackManager().getEnabledProfiles()) if (p.getId().startsWith("file/")) packs.add(p.getId());
        var quads = mc.getBlockRenderManager().getModel(net.minecraft.block.Blocks.STONE.getDefaultState())
            .getQuads(net.minecraft.block.Blocks.STONE.getDefaultState(), Direction.UP, net.minecraft.util.math.random.Random.create(42L));
        int px = quads.isEmpty() ? -1 : quads.get(0).getSprite().getContents().getWidth();
        out.append("packs ").append(packs).append(", stone sprite ").append(px).append("px");
        if (packs.isEmpty()) return "SOFT no resource pack is on (turn one on in the run folder's options to check) | " + out;
        if (px <= 16) fails.add("stone still 16px: the pack isn't read");
        long t0 = System.nanoTime();
        String text = BlockColorUpload.tableText();
        long tableMs = (System.nanoTime() - t0) / 1_000_000;
        BlockColorTable here = BlockColorTable.parse(text), base = BlockColorTable.vanilla(), mine = BlockColorTable.forPlayer(me);
        List<String> ids = new ArrayList<>();
        for (String id : base.ids()) if (here.top(id) >= 0 && base.top(id) >= 0) ids.add(id);
        List<Double> matched = new ArrayList<>(), control = new ArrayList<>(), contrastChange = new ArrayList<>();
        List<String> far = new ArrayList<>();
        Random rnd = new Random(5);
        int differ = 0, changed = 0;
        for (String id : ids) {
            double d = dist(here.top(id), base.top(id));
            matched.add(d);
            if (d > 1) changed++;
            String other = ids.get(rnd.nextInt(ids.size()));
            if (!other.equals(id)) control.add(dist(here.top(id), base.top(other)));
            if (d > 15 && far.size() < 8) far.add(id.replace("minecraft:", "") + String.format(Locale.ROOT, " %.0f", d));
            double c1 = here.contrast(id), c0 = base.contrast(id);
            if (c1 >= 0 && c0 >= 0) contrastChange.add(c1 - c0);
            if (mine.top(id) != here.top(id)) differ++;
        }
        Collections.sort(matched);
        Collections.sort(control);
        Collections.sort(contrastChange);
        out.append(String.format(Locale.ROOT, " | table %d ms; %d vanilla blocks: %d changed colour, against the default median %.1f, %.0f%% within 10;"
                + " control (random other) median %.1f; far %s | contrast change median %+.1f (%+.1f..%+.1f) | server table differing %d | upload's longest tick %.1f ms",
            tableMs, ids.size(), changed, median(matched), share(matched, 10) * 100, median(control), far,
            median(contrastChange), contrastChange.isEmpty() ? 0 : contrastChange.get(0),
            contrastChange.isEmpty() ? 0 : contrastChange.get(contrastChange.size() - 1), differ, longestTick));
        if (changed < ids.size() / 4) fails.add("the colours barely changed: the faces may not follow the pack");
        if (!(median(control) >= 2 * median(matched))) fails.add("colours don't stay near their blocks' defaults");
        if (differ > 0) fails.add("server table differs from the client's");
        if (longestTick > MAX_TICK_MS) fails.add(String.format(Locale.ROOT, "upload held a tick %.1f ms", longestTick));
        return (fails.isEmpty() ? "PASS " : "FAIL " + fails + " | ") + out;
    }

    /**
     * Writes each building block's top face, as the measures see it (the 16×16 grid), to bench-faces/ in the run folder
     * with faces.json: the ids and each one's 20 nearest by surface. For a page where a person judges which of two
     * blocks is nearer a third — labels to set the surface measure's weights by, not taken from any measure.
     */
    private static String dumpFaces() {
        java.nio.file.Path dir = MinecraftClient.getInstance().runDirectory.toPath().resolve("bench-faces");
        List<Block> blocks = new ArrayList<>();
        List<FaceFeatures> faces = new ArrayList<>();
        for (Block b : BlockTextureColors.buildingBlocks()) {
            FaceFeatures f = top(b);
            if (f == null || f.aOpen > 0) continue;
            blocks.add(b);
            faces.add(f);
        }
        try {
            java.nio.file.Files.createDirectories(dir);
            StringBuilder json = new StringBuilder("[\n");
            for (int i = 0; i < blocks.size(); i++) {
                String path = Registries.BLOCK.getId(blocks.get(i)).getPath();
                java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(16, 16, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                FaceFeatures f = faces.get(i);
                for (int y = 0; y < 16; y++) {
                    for (int x = 0; x < 16; x++) {
                        float[] c = f.cell(x, y);
                        img.setRGB(x, y, c == null ? 0 : 0xFF000000 | dev.buildpali.core.logic.edit.Oklab.toRgb(c[0], c[1], c[2]));
                    }
                }
                javax.imageio.ImageIO.write(img, "png", dir.resolve(path + ".png").toFile());
                List<Integer> near = TextureSimilarity.nearest(f, faces, 20, TextureSimilarity.Mode.TEXTURE, i);
                json.append("  {\"id\": \"").append(path).append("\", \"near\": [");
                for (int k = 0; k < near.size(); k++) {
                    if (k > 0) json.append(", ");
                    json.append('"').append(Registries.BLOCK.getId(blocks.get(near.get(k))).getPath()).append('"');
                }
                json.append("]}").append(i + 1 < blocks.size() ? ",\n" : "\n");
            }
            json.append("]\n");
            java.nio.file.Files.write(dir.resolve("faces.json"), json.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
        } catch (java.io.IOException e) {
            return "FAIL " + e;
        }
        return "PASS " + blocks.size() + " top faces written to " + dir;
    }

    /**
     * Text widths in the game's font, for planning the panels' type: glyph advances of Latin and Hangul, and the AI
     * panel's strings (gui.ai.*, gui.omni_chat.*, gui.panel.ai.*) in English and Korean, read from both lang files.
     */
    private static String textMetrics() {
        var font = MinecraftClient.getInstance().textRenderer;
        StringBuilder out = new StringBuilder();
        out.append("fontHeight ").append(font.fontHeight).append(" | advances:");
        for (String s : new String[]{"a", "e", "i", "m", "w", "W", "0", " ", "가", "한", "글", "뷁", "가나다라", "abcd", "건축 도구", "Build tool"}) {
            out.append(String.format(Locale.ROOT, " [%s]=%d", s, font.getWidth(s)));
        }
        Map<String, String> en = langFile("en_us"), ko = langFile("ko_kr");
        List<double[]> pairs = new ArrayList<>();
        List<String> widest = new ArrayList<>();
        int koLonger = 0;
        for (var e : en.entrySet()) {
            String k = e.getKey();
            if (!(k.startsWith("gui.ai.") || k.startsWith("gui.omni_chat.") || k.startsWith("gui.panel.ai."))) continue;
            String kv = ko.get(k);
            if (kv == null) continue;
            String a = e.getValue().replaceAll("§.", "").replaceAll("%(\\d\\$)?[sd]", "00"), b = kv.replaceAll("§.", "").replaceAll("%(\\d\\$)?[sd]", "00");
            int we = font.getWidth(a), wk = font.getWidth(b);
            pairs.add(new double[]{we, wk, a.length(), b.length()});
            if (wk > we) koLonger++;
            if (Math.max(we, wk) > 160 && widest.size() < 4) widest.add(k + " en " + we + " ko " + wk);
        }
        List<Double> ratio = new ArrayList<>(), perCharEn = new ArrayList<>(), perCharKo = new ArrayList<>();
        for (double[] p : pairs) {
            if (p[0] > 0) ratio.add(p[1] / p[0]);
            if (p[2] > 0) perCharEn.add(p[0] / p[2]);
            if (p[3] > 0) perCharKo.add(p[1] / p[3]);
        }
        Collections.sort(ratio);
        Collections.sort(perCharEn);
        Collections.sort(perCharKo);
        out.append(String.format(Locale.ROOT, " | AI panel strings %d: ko/en width median %.2f (%.2f..%.2f), ko wider in %d;"
                + " px per character en %.2f ko %.2f; widest %s", pairs.size(), median(ratio), ratio.isEmpty() ? 0 : ratio.get(ratio.size() / 10),
            ratio.isEmpty() ? 0 : ratio.get(ratio.size() * 9 / 10), koLonger, median(perCharEn), median(perCharKo), widest));
        return "PASS " + out;
    }

    /** Sections that share an icon on purpose: parts of one panel, or one act in two places (PanelIcons' comments). */
    static final List<java.util.Set<String>> SECTION_FAMILIES = List.of(
        java.util.Set.of("gui.panel.prop_filter.header", "gui.panel.prop_filter.actions_header"),
        java.util.Set.of("gui.panel.color.header", "gui.panel.color.actions_header"),
        java.util.Set.of("gui.panel.object.replace_header", "gui.panel.edit.replace"),
        java.util.Set.of("gui.panel.gradient.header", "gui.panel.gradient.presets_header", "gui.multi_gradient_modal.title"));

    /** An icon's covered pixels (alpha over 40), or null when it can't be read. */
    static boolean[] iconMask(String name) {
        var id = dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources.icon16(name);
        var res = MinecraftClient.getInstance().getResourceManager().getResource(id);
        if (res.isEmpty()) return null;
        try (var in = res.get().getInputStream(); var img = net.minecraft.client.texture.NativeImage.read(in)) {
            boolean[] m = new boolean[256];
            for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) m[y * 16 + x] = ((img.getColor(x, y) >>> 24) & 0xFF) > 40;
            return m;
        } catch (java.io.IOException e) {
            return null;
        }
    }

    /** The share of the larger icon's ink that differs between two masks. */
    static double maskDifference(boolean[] a, boolean[] b) {
        int diff = 0, inkA = 0, inkB = 0;
        for (int i = 0; i < 256; i++) {
            if (a[i] != b[i]) diff++;
            if (a[i]) inkA++;
            if (b[i]) inkB++;
        }
        return diff / (double) Math.max(1, Math.max(inkA, inkB));
    }

    /** Look-alike pairs among {@code names} (different icons whose pictures differ in under 15% of their ink). */
    static List<String> lookAlikes(java.util.Collection<String> names, List<String> unreadable) {
        List<String> distinct = new ArrayList<>(new java.util.TreeSet<>(names));
        Map<String, boolean[]> masks = new HashMap<>();
        for (String n : distinct) {
            boolean[] m = iconMask(n);
            if (m == null) unreadable.add(n);
            else masks.put(n, m);
        }
        List<String> out = new ArrayList<>();
        for (int i = 0; i < distinct.size(); i++) {
            for (int j = i + 1; j < distinct.size(); j++) {
                boolean[] a = masks.get(distinct.get(i)), b = masks.get(distinct.get(j));
                if (a == null || b == null) continue;
                double d = maskDifference(a, b);
                if (d < 0.15) out.add(String.format(Locale.ROOT, "%s~%s %.0f%%", distinct.get(i), distinct.get(j), d * 100));
            }
        }
        return out;
    }

    private static String iconsDistinct() {
        List<String> fails = new ArrayList<>();
        var PI = dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.dock.PanelIcons.class;
        // panels: every one has its own
        if (!dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.dock.PanelIcons.coversEveryPanel()) fails.add("a panel type has no icon");
        Map<String, List<String>> panelsByIcon = new TreeMap<>();
        for (var t : dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel.PanelType.values()) {
            String p = dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.dock.PanelIcons.of(t).getPath();
            panelsByIcon.computeIfAbsent(p.substring(p.lastIndexOf('/') + 1).replace(".png", ""), k -> new ArrayList<>()).add(t.name());
        }
        panelsByIcon.forEach((icon, types) -> { if (types.size() > 1) fails.add("panels share " + icon + ": " + types); });
        // sections: their keys exist, and an icon repeats only inside a family
        Map<String, List<String>> sectionsByIcon = new TreeMap<>();
        for (var e : dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.dock.PanelIcons.sections().entrySet()) {
            if (!net.minecraft.util.Language.getInstance().hasTranslation(e.getKey())) fails.add("section key missing: " + e.getKey());
            sectionsByIcon.computeIfAbsent(e.getValue(), k -> new ArrayList<>()).add(e.getKey());
        }
        sectionsByIcon.forEach((icon, keys) -> {
            if (keys.size() > 1 && SECTION_FAMILIES.stream().noneMatch(f -> f.containsAll(keys))) fails.add("sections share " + icon + ": " + keys);
        });
        // the tool row: groups and tools all apart
        Map<String, List<String>> rowByIcon = new TreeMap<>();
        for (String[] u : dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.LeftToolGlobalActionsView.iconUses()) {
            rowByIcon.computeIfAbsent(u[3], k -> new ArrayList<>()).add(u[1]);
        }
        rowByIcon.forEach((icon, ids) -> { if (ids.size() > 1) fails.add("tool row shares " + icon + ": " + ids); });
        // pictures: no two different icons in one list nearly alike
        List<String> unreadable = new ArrayList<>();
        List<String> panelLook = lookAlikes(panelsByIcon.keySet(), unreadable);
        List<String> rowLook = lookAlikes(rowByIcon.keySet(), unreadable);
        java.util.Set<String> sectionIcons = new java.util.TreeSet<>(sectionsByIcon.keySet());
        List<String> sectionLook = lookAlikes(sectionIcons, unreadable);
        if (!panelLook.isEmpty()) fails.add("panel icons alike: " + panelLook);
        if (!rowLook.isEmpty()) fails.add("tool row icons alike: " + rowLook);
        if (!sectionLook.isEmpty()) fails.add("section icons alike: " + sectionLook);
        if (!unreadable.isEmpty()) fails.add("icons that don't load: " + unreadable);
        // the control: the gradient tool's icon with five pixels turned is caught as alike
        boolean[] g = iconMask("t_gradient"), g2 = g == null ? null : g.clone();
        if (g2 != null) for (int i = 0; i < 5; i++) g2[i * 37 % 256] = !g2[i * 37 % 256];
        boolean controlCaught = g != null && maskDifference(g, g2) < 0.15;
        if (!controlCaught) fails.add("control: a near copy wasn't caught");
        return fails.isEmpty()
            ? "PASS " + panelsByIcon.size() + " panels, " + sectionsByIcon.size() + " section icons (families: " + SECTION_FAMILIES.size()
                + "), " + rowByIcon.size() + " tool row icons, each its own and none alike; a near copy is caught"
            : "FAIL " + fails;
    }

    private static int symStep, symTicks, shotStep, shotTicks;

    /** The symbols the GUI's text used (bench/symbols.txt), as code points. */
    static int[] benchSymbols() {
        try (var in = ModBlockCases.class.getResourceAsStream("/assets/buildpali/bench/symbols.txt")) {
            if (in == null) return new int[0];
            return new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).trim().replace("﻿", "").codePoints().toArray();
        } catch (java.io.IOException e) {
            return new int[0];
        }
    }

    /** Each symbol alone in a 16x16 GUI-pixel cell, 16 to a row, shot at the game's GUI scales 1 and 2. */
    private static boolean symbolLabStep() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (symStep >= 2) {
            mc.options.getGuiScale().setValue(labScaleWas);
            mc.setScreen(labScreenWas);
            mc.onResolutionChanged();
            return true;
        }
        if (symTicks == 0) {
            mc.setScreen(new SymbolLabScreen());
            mc.options.getGuiScale().setValue(symStep + 1);
            mc.onResolutionChanged();
        }
        if (++symTicks == 8) {
            HarnessUi.screenshot("symbol-lab-" + (int) mc.getWindow().getScaleFactor() + ".png");
            StringBuilder json = new StringBuilder("[");
            int[] cps = benchSymbols();
            for (int i = 0; i < cps.length; i++) {
                if (i > 0) json.append(", ");
                json.append(String.format(Locale.ROOT, "{\"cp\": %d, \"x\": %d, \"y\": %d, \"w\": %d}", cps[i], 4 + (i % 16) * 16, 4 + (i / 16) * 16,
                    mc.textRenderer.getWidth(new String(Character.toChars(cps[i])))));
            }
            json.append("]\n");
            try {
                java.nio.file.Files.write(mc.runDirectory.toPath().resolve("symbol-lab.json"), json.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
            } catch (java.io.IOException ignored) {
                // the shots still tell
            }
            symStep++;
            symTicks = 0;
        }
        return false;
    }

    static final class SymbolLabScreen extends net.minecraft.client.gui.screen.Screen {
        SymbolLabScreen() {
            super(net.minecraft.text.Text.literal("symbol lab"));
        }

        @Override
        public void render(net.minecraft.client.gui.DrawContext ctx, int mouseX, int mouseY, float delta) {
            ctx.fill(0, 0, width, height, 0xFF000000);
            int[] cps = benchSymbols();
            for (int i = 0; i < cps.length; i++) {
                ctx.drawText(MinecraftClient.getInstance().textRenderer, new String(Character.toChars(cps[i])), 4 + (i % 16) * 16, 4 + (i / 16) * 16, 0xFFFFFFFF, false);
            }
        }

        @Override
        public void renderBackground(net.minecraft.client.gui.DrawContext ctx, int mouseX, int mouseY, float delta) { }
    }

    private static int labStep, labTicks, labScaleWas, labWidthWas, labHeightWas;
    private static net.minecraft.client.gui.screen.Screen labScreenWas;
    private static final List<Integer> labScales = new ArrayList<>();

    /** Steps the text lab through the editor GUI scales 1..4 (those the window takes), one shot each; true when done. */
    private static boolean textLabStep() {
        // the game's own GUI scale: the editor's applies only while the editor screen is open
        MinecraftClient mc = MinecraftClient.getInstance();
        if (labStep < 0) {   // a 1920x1080 window first, so scales 3 and 4 fit
            if (labTicks == 0) {
                labWidthWas = mc.getWindow().getWidth();
                labHeightWas = mc.getWindow().getHeight();
                mc.getWindow().setWindowedSize(1920, 1080);
            }
            if (++labTicks >= 15) {
                labStep = 0;
                labTicks = 0;
            }
            return false;
        }
        if (labStep >= 4) {
            mc.options.getGuiScale().setValue(labScaleWas);
            mc.getWindow().setWindowedSize(labWidthWas, labHeightWas);
            mc.setScreen(labScreenWas);
            mc.onResolutionChanged();
            return true;
        }
        if (labTicks == 0) {
            mc.setScreen(new TextLabScreen());
            mc.options.getGuiScale().setValue(labStep + 1);
            mc.onResolutionChanged();
        }
        labTicks++;
        if (labTicks == 8) {
            int f = (int) mc.getWindow().getScaleFactor();
            if (!labScales.contains(f)) {
                labScales.add(f);
                HarnessUi.screenshot("text-lab-" + f + ".png");
                writeLabLayout();
            }
            labStep++;
            labTicks = 0;
        }
        return false;
    }

    /** The lab's rows: what each draws, where (GUI pixels), at what text scale and with or without shadow. */
    record LabRow(String id, String text, int x, int y, float scale, boolean shadow, int wrapWidth) {}

    static List<LabRow> labRows() {
        Map<String, String> en = langFile("en_us"), ko = langFile("ko_kr");
        String koPara = ko.getOrDefault("gui.panel.ai.welcome", "").replaceAll("§.", "");
        String enPara = en.getOrDefault("gui.panel.ai.welcome", "").replaceAll("§.", "");
        List<LabRow> rows = new ArrayList<>();
        int y = 4;
        rows.add(new LabRow("latin", "Build tool 0123 gjpqy", 4, y, 1, false, 0)); y += 14;
        rows.add(new LabRow("hangul", "건축 도구 뷁쀏 한글", 4, y, 1, false, 0)); y += 14;
        rows.add(new LabRow("mixed", "건축 tool 도구 Ag", 4, y, 1, false, 0)); y += 14;
        rows.add(new LabRow("symbols", "🤖 ⛰ 📦 📢 🏆 🤫 ⏳ ⌛ ➤ ⚙ ◎ 🧩 🎨 ✅ ❌", 4, y, 1, false, 0)); y += 14;
        rows.add(new LabRow("hangul_shadow", "건축 도구 뷁쀏", 4, y, 1, true, 0)); y += 14;
        rows.add(new LabRow("latin_shadow", "Build tool gjpqy", 4, y, 1, true, 0)); y += 14;
        rows.add(new LabRow("hangul_075", "1시간 30분 건축", 4, y, 0.75f, false, 0)); y += 12;
        rows.add(new LabRow("latin_075", "1h 30m build", 4, y, 0.75f, false, 0)); y += 12;
        rows.add(new LabRow("hangul_para", koPara, 4, y, 1, false, 150)); y += 50;
        rows.add(new LabRow("latin_para", enPara, 4, y, 1, false, 150));
        return rows;
    }

    private static void writeLabLayout() {
        var font = MinecraftClient.getInstance().textRenderer;
        StringBuilder json = new StringBuilder("{\"fontHeight\": " + font.fontHeight + ", \"rows\": [\n");
        List<LabRow> rows = labRows();
        for (int i = 0; i < rows.size(); i++) {
            LabRow r = rows.get(i);
            int lines = r.wrapWidth() > 0 ? font.wrapLines(net.minecraft.text.Text.literal(r.text()), r.wrapWidth()).size() : 1;
            int w = r.wrapWidth() > 0 ? r.wrapWidth() : Math.round(font.getWidth(r.text()) * r.scale());
            // segments of the mixed row: where each word starts and ends (GUI px), for the baseline check
            StringBuilder segs = new StringBuilder();
            if (r.id().equals("mixed")) {
                int x = r.x();
                for (String word : r.text().split(" ")) {
                    int ww = font.getWidth(word);
                    if (segs.length() > 0) segs.append(", ");
                    segs.append(String.format(Locale.ROOT, "[\"%s\", %d, %d]", word, x, x + ww));
                    x += ww + font.getWidth(" ");
                }
            }
            json.append(String.format(Locale.ROOT, "  {\"id\": \"%s\", \"x\": %d, \"y\": %d, \"w\": %d, \"lines\": %d, \"scale\": %.2f, \"shadow\": %b, \"segments\": [%s]}%s\n",
                r.id(), r.x(), r.y(), w, lines, r.scale(), r.shadow(), segs, i + 1 < rows.size() ? "," : ""));
        }
        json.append("]}\n");
        try {
            java.nio.file.Files.write(MinecraftClient.getInstance().runDirectory.toPath().resolve("text-lab.json"),
                json.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
        } catch (java.io.IOException ignored) {
            // the shots still tell
        }
    }

    /** A plain black screen with the lab's rows: white text drawn the game's way at each row's place and scale. */
    static final class TextLabScreen extends net.minecraft.client.gui.screen.Screen {
        TextLabScreen() {
            super(net.minecraft.text.Text.literal("text lab"));
        }

        @Override
        public void render(net.minecraft.client.gui.DrawContext ctx, int mouseX, int mouseY, float delta) {
            ctx.fill(0, 0, width, height, 0xFF000000);
            var font = MinecraftClient.getInstance().textRenderer;
            for (LabRow r : labRows()) {
                if (r.wrapWidth() > 0) {
                    ctx.drawTextWrapped(font, net.minecraft.text.Text.literal(r.text()), r.x(), r.y(), r.wrapWidth(), 0xFFFFFFFF);
                } else if (r.scale() != 1) {
                    ctx.getMatrices().push();
                    ctx.getMatrices().translate(r.x(), r.y(), 0);
                    ctx.getMatrices().scale(r.scale(), r.scale(), 1);
                    ctx.drawText(font, r.text(), 0, 0, 0xFFFFFFFF, r.shadow());
                    ctx.getMatrices().pop();
                } else {
                    ctx.drawText(font, r.text(), r.x(), r.y(), 0xFFFFFFFF, r.shadow());
                }
            }
        }

        @Override
        public void renderBackground(net.minecraft.client.gui.DrawContext ctx, int mouseX, int mouseY, float delta) { }
    }

    private static Map<String, String> langFile(String code) {
        Map<String, String> out = new java.util.LinkedHashMap<>();
        try (var in = ModBlockCases.class.getResourceAsStream("/assets/buildpali/lang/" + code + ".json")) {
            if (in == null) return out;
            var obj = com.google.gson.JsonParser.parseString(new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
            for (var e : obj.entrySet()) if (e.getValue().isJsonPrimitive()) out.put(e.getKey(), e.getValue().getAsString());
        } catch (java.io.IOException | RuntimeException e) {
            return out;
        }
        return out;
    }

    /** One judged triplet: anchor, left, right, where it came from, and the pick (b, c or same). */
    record Label(String a, String b, String c, String src, String pick) {}

    static List<Label> labels() {
        List<Label> out = new ArrayList<>();
        try (var in = ModBlockCases.class.getResourceAsStream("/assets/buildpali/bench/surface-labels.txt")) {
            if (in == null) return out;
            for (String line : new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).split("\n")) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) continue;
                String[] w = line.split(" ");
                if (w.length == 5) out.add(new Label(w[0], w[1], w[2], w[3], w[4]));
            }
        } catch (java.io.IOException e) {
            return out;
        }
        return out;
    }

    /**
     * How often a distance agrees with a person's judgements ({@code labels()}, the decided ones, repeats left out):
     * the share of triplets where the picked block is the nearer one.
     */
    static double agreement(List<Label> ls, Distance d, Map<String, int[]> perSource) {
        double right = 0;
        int n = 0;
        for (Label l : ls) {
            if (l.src().equals("repeat") || l.pick().equals("same")) continue;
            FaceFeatures a = top(block("minecraft:" + l.a())), b = top(block("minecraft:" + l.b())), c = top(block("minecraft:" + l.c()));
            if (a == null || b == null || c == null) continue;
            double db = d.of(a, b), dc = d.of(a, c);
            // a tie says nothing: half
            double ok = db == dc ? 0.5 : (l.pick().equals("b") ? db < dc : dc < db) ? 1 : 0;
            n++;
            right += ok;
            if (perSource != null) {
                int[] s = perSource.computeIfAbsent(l.src(), k -> new int[2]);
                s[1]++;
                if (ok == 1) s[0]++;
            }
        }
        return n == 0 ? 0 : right / (double) n;
    }

    interface Distance {
        double of(FaceFeatures a, FaceFeatures b);
    }

    private static String humanLabels() {
        List<Label> ls = labels();
        if (ls.isEmpty()) return "FAIL no labels";
        int decided = 0;
        for (Label l : ls) if (!l.src().equals("repeat") && !l.pick().equals("same")) decided++;
        StringBuilder out = new StringBuilder();
        Map<String, int[]> per = new TreeMap<>();
        double tex = agreement(ls, (a, b) -> TextureSimilarity.distance(a, b, TextureSimilarity.Mode.TEXTURE), per);
        out.append(String.format(Locale.ROOT, "%d decided triplets: TEXTURE %.3f (95%% range +-%.3f;", decided, tex, 1.96 * Math.sqrt(tex * (1 - tex) / decided)));
        for (var e : per.entrySet()) out.append(String.format(Locale.ROOT, " %s %d/%d", e.getKey(), e.getValue()[0], e.getValue()[1]));
        out.append(String.format(Locale.ROOT, "), LOOK %.3f", agreement(ls, (a, b) -> TextureSimilarity.distance(a, b, TextureSimilarity.Mode.LOOK), null)));
        // the parts alone: which of them people go by
        Map<String, Distance> parts = new java.util.LinkedHashMap<>();
        parts.put("roughness", (a, b) -> Math.abs(a.dInternal - b.dInternal));
        parts.put("contrast", (a, b) -> Math.abs(a.dGlobal - b.dGlobal));
        parts.put("peak", (a, b) -> Math.abs(a.dPeak - b.dPeak));
        parts.put("skew", (a, b) -> Math.abs(a.lSkew - b.lSkew));
        parts.put("repeat", (a, b) -> Math.abs(a.pPeriod - b.pPeriod));
        parts.put("seam", (a, b) -> Math.abs(a.sSeam - b.sSeam));
        parts.put("border", (a, b) -> Math.abs(a.bevel - b.bevel));
        parts.put("signature", (a, b) -> {
            double[] sa = TextureSimilarity.signature(a), sb = TextureSimilarity.signature(b);
            double s = 0;
            for (int i = 0; i < sa.length; i++) s += (sa[i] - sb[i]) * (sa[i] - sb[i]);
            return s;
        });
        parts.put("lightness", (a, b) -> Math.abs(a.l - b.l));
        parts.put("design", (a, b) -> {
            double d = dev.buildpali.core.logic.texture.NameAnalogy.design(a, b);
            return Double.isNaN(d) ? 0.5 : 1 - d;
        });
        out.append(" | parts alone:");
        for (var e : parts.entrySet()) out.append(String.format(Locale.ROOT, " %s %.3f", e.getKey(), agreement(ls, e.getValue(), null)));
        // the person against themselves: the repeats
        int same = 0, rep = 0;
        for (Label r : ls) {
            if (!r.src().equals("repeat")) continue;
            for (Label o : ls) {
                if (o == r || o.src().equals("repeat") || !o.a().equals(r.a()) || !o.b().equals(r.c()) || !o.c().equals(r.b())) continue;
                rep++;
                String pr = r.pick().equals("same") ? "same" : r.pick().equals("b") ? r.b() : r.c();
                String po = o.pick().equals("same") ? "same" : o.pick().equals("b") ? o.b() : o.c();
                if (pr.equals(po)) same++;
            }
        }
        out.append(String.format(Locale.ROOT, " | the person's repeats %d/%d alike", same, rep));
        return "PASS " + out;
    }

    private static double dist(int x, int y) {
        double[] a = dev.buildpali.core.logic.edit.Oklab.fromRgb(x), b = dev.buildpali.core.logic.edit.Oklab.fromRgb(y);
        double dl = a[0] - b[0], da = a[1] - b[1], db = a[2] - b[2];
        return Math.sqrt(dl * dl + da * da + db * db);
    }

    private static String verify() {
        MinecraftClient mc = MinecraftClient.getInstance();
        String me = mc.player.getUuidAsString();
        double longestTick = BlockColorUpload.longestTickMs();
        List<String> fails = new ArrayList<>();
        StringBuilder out = new StringBuilder();

        // inventory
        Map<String, int[]> perNs = new TreeMap<>();
        for (Block b : Registries.BLOCK) perNs.computeIfAbsent(Registries.BLOCK.getId(b).getNamespace(), k -> new int[2])[0]++;
        List<Block> building = BlockTextureColors.buildingBlocks();
        for (Block b : building) perNs.computeIfAbsent(Registries.BLOCK.getId(b).getNamespace(), k -> new int[2])[1]++;
        String mod = null;
        int modBuilding = 0;
        for (var e : perNs.entrySet()) {
            if (e.getKey().equals("minecraft")) continue;
            if (e.getValue()[1] > modBuilding) {
                modBuilding = e.getValue()[1];
                mod = e.getKey();
            }
        }
        out.append("blocks (all/building):");
        for (var e : perNs.entrySet()) if (e.getValue()[1] > 0) out.append(' ').append(e.getKey()).append(' ').append(e.getValue()[0]).append('/').append(e.getValue()[1]);
        if (mod == null || modBuilding < 50) return "SOFT no block mod with building blocks is loaded (put one in the run folder's mods to check) | " + out;

        // face table over every building block, from empty
        BlockFaceTable.clear();
        long t0 = System.nanoTime();
        int unmeasured = 0;
        List<String> unmeasuredIds = new ArrayList<>();
        for (Block b : building) {
            FaceFeatures up = null;
            for (Direction d : Direction.values()) {
                FaceFeatures f = BlockFaceTable.face(b.getDefaultState(), d);
                if (d == Direction.UP) up = f;
            }
            if (up == null && Registries.BLOCK.getId(b).getNamespace().equals(mod)) {
                unmeasured++;
                if (unmeasuredIds.size() < 5) unmeasuredIds.add(Registries.BLOCK.getId(b).getPath());
            }
        }
        long facesMs = (System.nanoTime() - t0) / 1_000_000;
        out.append(String.format(Locale.ROOT, " | faces: %d blocks x6 in %d ms; %s tops unmeasured %d%s", building.size(), facesMs, mod,
            unmeasured, unmeasuredIds));
        if (unmeasured > modBuilding / 20) fails.add("over 5% of " + mod + "'s tops unmeasured");
        out.append(String.format(Locale.ROOT, " | upload's longest tick %.1f ms", longestTick));
        if (longestTick > MAX_TICK_MS) fails.add(String.format(Locale.ROOT, "upload held a tick %.1f ms", longestTick));

        // a variant's colour against its base's, and against a random other base (control)
        Map<String, Block> vanillaByPath = new HashMap<>();
        for (Block b : building) {
            Identifier id = Registries.BLOCK.getId(b);
            if (id.getNamespace().equals("minecraft")) vanillaByPath.put(id.getPath(), b);
        }
        List<Block> bases = new ArrayList<>(vanillaByPath.values());
        List<Double> matched = new ArrayList<>(), control = new ArrayList<>();
        List<String> worst = new ArrayList<>();
        Random rnd = new Random(7);
        for (Block b : building) {
            Identifier id = Registries.BLOCK.getId(b);
            if (!id.getNamespace().equals(mod)) continue;
            Block base = baseOf(id.getPath(), vanillaByPath);
            if (base == null) continue;
            FaceFeatures fv = top(b), fb = top(base);
            if (fv == null || fb == null) continue;
            double d = lab(fv, fb);
            matched.add(d);
            Block other = bases.get(rnd.nextInt(bases.size()));
            FaceFeatures fo = other == base ? null : top(other);
            if (fo != null) control.add(lab(fv, fo));
            if (d > 25 && worst.size() < 6) worst.add(id.getPath() + " vs " + Registries.BLOCK.getId(base).getPath() + String.format(Locale.ROOT, " %.0f", d));
        }
        Collections.sort(matched);
        Collections.sort(control);
        double medM = median(matched), medC = median(control);
        double within15 = share(matched, 15);
        out.append(String.format(Locale.ROOT, " | colour vs base (%d variants named after a vanilla block): median %.1f, %.0f%% within 15;"
            + " control (random base) median %.1f; far ones %s", matched.size(), medM, within15 * 100, medC, worst));
        if (matched.size() < 50) fails.add("too few variants named after a vanilla block: " + matched.size());
        else if (!(medM <= 10 && within15 >= 0.8 && medC >= 2 * medM)) fails.add("variants' colours don't follow their bases");

        // the server has this player's table, with the mod's blocks, the colours measured here
        BlockColorTable mine = BlockColorTable.forPlayer(me);
        BlockColorTable here = BlockColorTable.parse(BlockColorUpload.tableText());
        int modInTable = 0, differ = 0;
        for (String id : here.ids()) {
            if (!id.startsWith(mod + ":")) continue;
            modInTable++;
            if (mine.top(id) != here.top(id)) differ++;
        }
        out.append(String.format(Locale.ROOT, " | server table %d rows (client %d), %s %d, differing %d", mine.size(), here.size(), mod, modInTable, differ));
        if (mine.size() != here.size() || differ > 0 || modInTable == 0) fails.add("server table doesn't match the client's");

        // #color on the server: 16 dye colours, the pick's time, and no device
        String[] colours = FaceTableCases.COLOURS;
        int modPicks = 0, devices = 0;
        long tc = System.nanoTime();
        StringBuilder picks = new StringBuilder();
        for (String c : colours) {
            int rgb = BlockColorTable.vanilla().top("minecraft:" + c + "_concrete");
            String pick = onServer(sv -> BlockColors.nearestFlat(rgb, me), null);
            if (pick == null) { fails.add("#color picked nothing for " + c); continue; }
            if (pick.startsWith(mod + ":")) modPicks++;
            Block pb = Registries.BLOCK.get(Identifier.of(pick));
            if (CandidateFilter.isFunctional(pb)) devices++;
            if (picks.length() < 400) picks.append(' ').append(c).append("->").append(pick.replace("minecraft:", ""));
        }
        double colourMs = (System.nanoTime() - tc) / 1e6 / colours.length;
        out.append(String.format(Locale.ROOT, " | #color: %.1f ms a pick over %d blocks, %d of 16 from %s, devices %d:%s",
            colourMs, building.size(), modPicks, mod, devices, picks));
        if (devices > 0) fails.add("#color picked a device");

        // palette replace by name across namespaces: red concrete > blue concrete carries to mod:red_concrete_tiles
        Map<String, List<Block>> pools = new HashMap<>();
        int tries = 0, right = 0, byName = 0;
        List<String> missed = new ArrayList<>();
        long ts = System.nanoTime();
        int rows = 0;
        for (String x : colours) {
            for (String y : colours) {
                if (x.equals(y)) continue;
                for (String form : new String[]{"%s_concrete_tiles", "%s_concrete_bricks", "%s_terracotta_bricks", "%s_wool_tiles"}) {
                    Block src = block(mod + ":" + String.format(Locale.ROOT, form, x));
                    Block want = block(mod + ":" + String.format(Locale.ROOT, form, y));
                    if (src == null || want == null) continue;
                    tries++;
                    rows++;
                    var s = PaletteReplaceView.suggestFor(src, block("minecraft:" + x + "_concrete"), block("minecraft:" + y + "_concrete"), pools);
                    if (s != null && s.byName()) byName++;
                    if (s != null && s.block() == want) right++;
                    else if (missed.size() < 4) missed.add(String.format(Locale.ROOT, form, x) + ">" + (s == null ? "none" : Registries.BLOCK.getId(s.block()).getPath()));
                }
            }
        }
        double rowMs = rows == 0 ? 0 : (System.nanoTime() - ts) / 1e6 / rows;
        int controlByName = 0, controlTries = 0;
        for (String x : colours) {
            Block src = block(mod + ":" + x + "_concrete_tiles");
            if (src == null) continue;
            controlTries++;
            var s = PaletteReplaceView.suggestFor(src, block("minecraft:red_concrete"), block("minecraft:oak_planks"), pools);
            if (s != null && s.byName()) controlByName++;
        }
        // a row with no name to go by: the colour search over every cube
        long tn = System.nanoTime();
        Block anyMod = null;
        for (Block b : building) if (Registries.BLOCK.getId(b).getNamespace().equals(mod) && top(b) != null) { anyMod = b; break; }
        var free = anyMod == null ? null : PaletteReplaceView.suggestFor(anyMod, block("minecraft:stone"), block("minecraft:deepslate"), new HashMap<>());
        double freeMs = (System.nanoTime() - tn) / 1e6;
        // the next row of the same shape: the family's candidates are kept
        long tn2 = System.nanoTime();
        if (anyMod != null) PaletteReplaceView.suggestFor(anyMod, block("minecraft:stone"), block("minecraft:deepslate"), pools);
        if (anyMod != null) PaletteReplaceView.suggestFor(anyMod, block("minecraft:stone"), block("minecraft:deepslate"), pools);
        double nextMs = (System.nanoTime() - tn2) / 1e6 / 2;
        out.append(String.format(Locale.ROOT, " | palette by name: %d/%d right (%d by name, %.2f ms a row) missed %s; control red concrete>oak planks"
            + " %d/%d by name; a row by colour over every cube %.0f ms the first (%s>%s), %.1f ms the next", right, tries, byName, rowMs, missed, controlByName, controlTries,
            freeMs, anyMod == null ? "-" : Registries.BLOCK.getId(anyMod).getPath(), free == null ? "-" : Registries.BLOCK.getId(free.block()).getPath(), nextMs));
        if (tries == 0) fails.add("no " + mod + " colour-named variants to try the name analogy on");
        else if (right < tries * 0.9) fails.add("name analogy across namespaces under 90%");
        if (controlByName > 0) fails.add("name picks on a family change");

        // a ladder and similar blocks over the bigger pool
        long tg = System.nanoTime();
        var ladder = GradientBuilder.buildGradient(block("minecraft:white_concrete"), block("minecraft:black_concrete"), 9, null);
        double ladderMs = (System.nanoTime() - tg) / 1e6;
        int ladderMod = 0;
        StringBuilder rungs = new StringBuilder();
        for (Block b : ladder.blocks) {
            Identifier id = Registries.BLOCK.getId(b);
            if (id.getNamespace().equals(mod)) ladderMod++;
            rungs.append(' ').append(id.getNamespace().equals("minecraft") ? id.getPath() : id.toString());
        }
        double maxJump = 0;
        for (int i = 1; i < ladder.blocks.size(); i++) {
            FaceFeatures a = top(ladder.blocks.get(i - 1)), b = top(ladder.blocks.get(i));
            if (a != null && b != null) maxJump = Math.max(maxJump, Math.abs(a.l - b.l));
        }
        out.append(String.format(Locale.ROOT, " | ladder white>black 9 in %.0f ms, %d from %s, largest lightness step %.1f:%s", ladderMs, ladderMod, mod, maxJump, rungs));
        if (ladder.blocks.size() != 9) fails.add("ladder has " + ladder.blocks.size() + " rungs");
        // yellow to blue: the straight line runs through grey; with thousands of blocks the cut must keep the colourful ones
        long ty = System.nanoTime();
        var yb = GradientBuilder.buildGradient(block("minecraft:yellow_concrete"), block("minecraft:blue_concrete"), 5, null);
        double ybMs = (System.nanoTime() - ty) / 1e6;
        StringBuilder ybRungs = new StringBuilder();
        double ybMinChroma = Double.MAX_VALUE, ybMaxStep = 0;
        for (int i = 0; i < yb.blocks.size(); i++) {
            FaceFeatures f = top(yb.blocks.get(i));
            ybRungs.append(' ').append(Registries.BLOCK.getId(yb.blocks.get(i)).getPath());
            if (f == null) continue;
            if (i > 0 && i < yb.blocks.size() - 1) ybMinChroma = Math.min(ybMinChroma, dev.buildpali.core.logic.texture.GradientLadder.chroma(f));
            if (i > 0 && top(yb.blocks.get(i - 1)) != null)
                ybMaxStep = Math.max(ybMaxStep, dev.buildpali.core.logic.texture.GradientLadder.colourStep(top(yb.blocks.get(i - 1)), f));
        }
        double ends = Math.min(dev.buildpali.core.logic.texture.GradientLadder.chroma(top(block("minecraft:yellow_concrete"))),
            dev.buildpali.core.logic.texture.GradientLadder.chroma(top(block("minecraft:blue_concrete"))));
        out.append(String.format(Locale.ROOT, " | ladder yellow>blue 5 in %.0f ms, least middle chroma %.1f (ends at least %.1f), largest colour step %.1f:%s",
            ybMs, ybMinChroma, ends, ybMaxStep, ybRungs));
        if (ybMinChroma < 0.5 * ends * 0.5) fails.add("yellow>blue ladder dips through grey");
        long tsim = System.nanoTime();
        var sim = SimilarBlocks.of(block("minecraft:stone_bricks"), TextureSimilarity.Mode.TEXTURE, 6);
        double simMs = (System.nanoTime() - tsim) / 1e6;
        out.append(String.format(Locale.ROOT, " | similar to stone bricks (%.0f ms):", simMs));
        for (Block b : sim) out.append(' ').append(Registries.BLOCK.getId(b));

        boolean ok = fails.isEmpty();
        return (ok ? "PASS " : "FAIL " + fails + " | ") + out;
    }

    /** The vanilla building block a variant is named after: the longest run of its words that is one. */
    static Block baseOf(String path, Map<String, Block> vanilla) {
        String[] w = path.split("_");
        Block best = null;
        int bestLen = 0;
        for (int i = 0; i < w.length; i++) {
            StringBuilder s = new StringBuilder();
            for (int j = i; j < w.length; j++) {
                if (j > i) s.append('_');
                s.append(w[j]);
                Block b = vanilla.get(s.toString());
                if (b != null && j - i + 1 > bestLen) {
                    best = b;
                    bestLen = j - i + 1;
                }
            }
        }
        return best;
    }

    private static double lab(FaceFeatures a, FaceFeatures b) {
        double dl = a.l - b.l, da = a.a - b.a, db = a.b - b.b;
        return Math.sqrt(dl * dl + da * da + db * db);
    }

    private static double median(List<Double> sorted) {
        return sorted.isEmpty() ? 0 : sorted.get(sorted.size() / 2);
    }

    private static double share(List<Double> v, double limit) {
        if (v.isEmpty()) return 0;
        int n = 0;
        for (double d : v) if (d <= limit) n++;
        return n / (double) v.size();
    }

    private static FaceFeatures top(Block b) {
        return BlockFaceTable.face(b.getDefaultState(), Direction.UP);
    }

    private static Block block(String id) {
        Identifier key = Identifier.tryParse(id);
        return key != null && Registries.BLOCK.containsId(key) ? Registries.BLOCK.get(key) : null;
    }
}
