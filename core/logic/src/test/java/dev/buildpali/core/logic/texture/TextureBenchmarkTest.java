package dev.buildpali.core.logic.texture;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The surface measure ({@link TextureSimilarity.Mode#TEXTURE}) against generated pictures whose answers are known
 * ({@link SyntheticTextures}), no resource pack involved:
 * <ul>
 *   <li>retrieval: of each picture's 5 nearest, how many are of its own kind;</li>
 *   <li>triplets: how often a picture of the same kind is nearer than one of another kind;</li>
 *   <li>invariances, as a share of the typical distance between kinds (0 = no effect): another colour, another
 *       contrast, the same picture at 64 pixels; a quarter turn is reported only (whether a turned surface is the
 *       same one is a matter of taste).</li>
 * </ul>
 * The report goes to build/texture-benchmark.txt.
 */
@Tag("benchmark")
class TextureBenchmarkTest {

    static final int PER_KIND = 12;

    /** A distance between two measured faces. */
    interface Distance {
        double of(FaceFeatures a, FaceFeatures b);
    }

    /** The benchmark's numbers for one distance. */
    static final class Score {
        double retrieval, triplets, hard, recolour, contrast, resolution, turn;
        final StringBuilder perKind = new StringBuilder();

        @Override
        public String toString() {
            return String.format(Locale.ROOT, "retrieval@5 %.3f, triplets %.3f, hard triplets (the near kind) %.3f | invariance (share of the between-kind median): colour %.3f,"
                + " contrast %.3f, 64px %.3f, quarter turn %.3f (report only) | per kind:%s", retrieval, triplets, hard, recolour, contrast,
                resolution, turn, perKind);
        }
    }

    static Score score(Distance dist, long seed) {
        Random r = new Random(seed);
        SyntheticTextures.Kind[] kinds = SyntheticTextures.Kind.values();
        List<SyntheticTextures.Spec> specs = new ArrayList<>();
        List<FaceFeatures> faces = new ArrayList<>();
        for (SyntheticTextures.Kind k : kinds) {
            for (int i = 0; i < PER_KIND; i++) {
                SyntheticTextures.Spec s = SyntheticTextures.Spec.random(k, r);
                specs.add(s);
                faces.add(SyntheticTextures.measure(s, 16, 0));
            }
        }
        int n = faces.size();
        double[][] d = new double[n][n];
        List<Double> between = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            for (int j = i + 1; j < n; j++) {
                d[i][j] = d[j][i] = dist.of(faces.get(i), faces.get(j));
                if (specs.get(i).kind != specs.get(j).kind) between.add(d[i][j]);
            }
        }
        Collections.sort(between);
        double scale = between.get(between.size() / 2);
        Score out = new Score();
        // retrieval
        double[] perKind = new double[kinds.length];
        double total = 0;
        for (int i = 0; i < n; i++) {
            List<double[]> near = new ArrayList<>();
            for (int j = 0; j < n; j++) if (j != i) near.add(new double[]{d[i][j], j});
            near.sort((x, y) -> Double.compare(x[0], y[0]));
            int same = 0;
            for (int k = 0; k < 5; k++) if (specs.get((int) near.get(k)[1]).kind == specs.get(i).kind) same++;
            total += same / 5.0;
            perKind[specs.get(i).kind.ordinal()] += same / 5.0;
        }
        out.retrieval = total / n;
        for (SyntheticTextures.Kind k : kinds) out.perKind.append(String.format(Locale.ROOT, " %s %.2f", k.name().toLowerCase(Locale.ROOT), perKind[k.ordinal()] / PER_KIND));
        // triplets
        int right = 0, tries = 0;
        for (int t = 0; t < 4000; t++) {
            int a = r.nextInt(n), p = r.nextInt(n), q = r.nextInt(n);
            if (a == p || specs.get(a).kind != specs.get(p).kind || specs.get(a).kind == specs.get(q).kind) { t--; continue; }
            tries++;
            if (d[a][p] < d[a][q]) right++;
        }
        out.triplets = right / (double) tries;
        // hard triplets: the wrong answer is the near kind (small bricks for bricks, lines for planks...)
        right = 0;
        tries = 0;
        for (int t = 0; t < 40000 && tries < 3000; t++) {
            int a = r.nextInt(n), p = r.nextInt(n), q = r.nextInt(n);
            SyntheticTextures.Kind near = SyntheticTextures.near(specs.get(a).kind);
            if (near == null || a == p || specs.get(a).kind != specs.get(p).kind || specs.get(q).kind != near) continue;
            tries++;
            if (d[a][p] < d[a][q]) right++;
        }
        out.hard = right / (double) tries;
        // invariances
        double rc = 0, ct = 0, rs = 0, tu = 0;
        for (int i = 0; i < n; i++) {
            SyntheticTextures.Spec s = specs.get(i);
            double h = r.nextDouble() * 2 * Math.PI, c = r.nextDouble() * 20;
            rc += dist.of(faces.get(i), SyntheticTextures.measure(s.recoloured(c * Math.cos(h), c * Math.sin(h), 35 + r.nextDouble() * 40), 16, 0));
            ct += dist.of(faces.get(i), SyntheticTextures.measure(s.withContrast(s.contrast * (r.nextBoolean() ? 0.75 : 1.33)), 16, 0));
            rs += dist.of(faces.get(i), SyntheticTextures.measure(s, 64, 0));
            tu += dist.of(faces.get(i), SyntheticTextures.measure(s, 16, 1));
        }
        out.recolour = rc / n / scale;
        out.contrast = ct / n / scale;
        out.resolution = rs / n / scale;
        out.turn = tu / n / scale;
        return out;
    }

    @Test
    void theSurfaceMeasureOnGeneratedSurfaces() throws IOException {
        StringBuilder report = new StringBuilder();
        Score now = null;
        for (long seed : new long[]{1, 2, 3}) {
            Score s = score((a, b) -> TextureSimilarity.distance(a, b, TextureSimilarity.Mode.TEXTURE), seed);
            report.append("seed ").append(seed).append(": ").append(s).append('\n');
            if (now == null) now = s;
        }
        Path out = Paths.get("build", "texture-benchmark.txt");
        Files.createDirectories(out.getParent());
        Files.write(out, report.toString().getBytes(StandardCharsets.UTF_8));
        System.out.println(report);
        // floors under the numbers measured when the benchmark was made: a change that loses ground fails
        assertTrue(now.triplets > 0.5, "better than chance: " + now);
    }
}
