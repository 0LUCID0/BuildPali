package dev.buildpali.ai.logic.design;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Universal Atomic Parametric Form Synthesizer.
 * <p>
 * Generates continuous mathematical 3D manifolds, curves, and ruled surfaces:
 * <ul>
 *   <li>Catenary Suspension Curves & Inverted Parabolic Vaults</li>
 *   <li>Sinusoidal Sweeping Flared Roof Eaves & Canopies</li>
 *   <li>Helical Spirals & Winding Inclines</li>
 *   <li>Hyperboloids of One Sheet (Tapered Towers & Hourglass Columns)</li>
 *   <li>Geodesic Hemispherical Shells with Structural Rib Lattices</li>
 *   <li>Toroidal Rings & Portals</li>
 *   <li>Regular N-Gon Extrusions (Polygonal Prisms)</li>
 * </ul>
 * Supports multi-material volumetric gradients, radial mapping, and wireframe skeletal modes.
 */
public class ParametricFormSynthesizer {

    public enum FormType {
        CATENARY_SPAN,          // Catenary / parabolic arch or hanging cable
        SINUSOIDAL_EAVES,       // Flared pagoda / curved roof eave
        HELICAL_SPIRAL,         // Winding spiral staircase / minaret helix
        HYPERBOLOID_REVOLUTION, // Tapered tower / cooling tower / flared spire
        GEODESIC_SHELL,         // Ellipsoidal or hemispherical dome
        TORUS_RING,             // Donut / ring / portal circle
        EXTRUDED_POLYGON        // Regular N-gon prism (hexagonal, octagonal, etc.)
    }

    public enum StructureMode {
        SOLID_FILL,
        HOLLOW_SHELL,
        STRUCTURAL_WIREFRAME
    }

    public enum PaletteMode {
        UNIFORM,
        VERTICAL_GRADIENT,
        RADIAL_GRADIENT,
        STRIPED_LATTICE
    }

    public static class ParametricVoxel {
        public final int x, y, z;
        public final String blockState;
        public final String geometricElement;

        public ParametricVoxel(int x, int y, int z, String blockState, String geometricElement) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.blockState = blockState;
            this.geometricElement = geometricElement;
        }
    }

    public static class SynthesisResult {
        private final List<ParametricVoxel> voxels;
        private final List<String> commands;
        private final FormType formType;
        private final int totalBlocks;
        private final int estimatedSurfaceArea;
        private final String formulaDescription;

        public SynthesisResult(List<ParametricVoxel> voxels, List<String> commands,
                               FormType formType, int totalBlocks, int estimatedSurfaceArea,
                               String formulaDescription) {
            this.voxels = Collections.unmodifiableList(new ArrayList<ParametricVoxel>(voxels));
            this.commands = Collections.unmodifiableList(new ArrayList<String>(commands));
            this.formType = formType;
            this.totalBlocks = totalBlocks;
            this.estimatedSurfaceArea = estimatedSurfaceArea;
            this.formulaDescription = formulaDescription;
        }

        public List<ParametricVoxel> getVoxels() { return voxels; }
        public List<String> getCommands() { return commands; }
        public FormType getFormType() { return formType; }
        public int getTotalBlocks() { return totalBlocks; }
        public int getEstimatedSurfaceArea() { return estimatedSurfaceArea; }
        public String getFormulaDescription() { return formulaDescription; }

        public String formatSummary() {
            StringBuilder sb = new StringBuilder();
            sb.append("Parametric Atomic Synthesis Summary:\n");
            sb.append("  • Form Classification: ").append(formType.name()).append('\n');
            sb.append("  • Mathematical Function: ").append(formulaDescription).append('\n');
            sb.append(String.format(Locale.ROOT, "  • Synthesized Volume: %d blocks (Est. Surface: %d blocks²)\n", totalBlocks, estimatedSurfaceArea));
            sb.append("  • Generated Placement Commands: ").append(commands.size());
            return sb.toString().trim();
        }
    }

    public SynthesisResult synthesize(int originX, int originY, int originZ,
                                      int spanX, int heightY, int spanZ,
                                      FormType formType, StructureMode structMode,
                                      PaletteMode palMode, List<String> palette,
                                      double parameterA, double parameterB) {
        if (formType == null) formType = FormType.CATENARY_SPAN;
        if (structMode == null) structMode = StructureMode.HOLLOW_SHELL;
        if (palMode == null) palMode = PaletteMode.UNIFORM;

        if (palette == null || palette.isEmpty()) {
            throw new IllegalArgumentException("palette must not be null or empty (no hardcoded default block).");
        }

        List<ParametricVoxel> voxels = new ArrayList<ParametricVoxel>();
        List<String> commands = new ArrayList<String>();
        String formula = "";

        switch (formType) {
            case CATENARY_SPAN:
                formula = "y = y0 + sag * (4 * (x / spanX) * (1 - x / spanX))";
                synthesizeCatenary(originX, originY, originZ, spanX, heightY, spanZ, structMode, palMode, palette, parameterA, voxels, commands);
                break;

            case SINUSOIDAL_EAVES:
                formula = "y = y0 + slope * dist + flare * (dist / maxDist)^2";
                synthesizeSinusoidalEaves(originX, originY, originZ, spanX, heightY, spanZ, structMode, palMode, palette, parameterA, voxels, commands);
                break;

            case HELICAL_SPIRAL:
                formula = "x = r * cos(theta), z = r * sin(theta), y = c * theta";
                synthesizeHelicalSpiral(originX, originY, originZ, spanX, heightY, spanZ, structMode, palMode, palette, parameterA, parameterB, voxels, commands);
                break;

            case HYPERBOLOID_REVOLUTION:
                formula = "r(y)^2 = r_waist^2 + (y - y_mid)^2 * (flaring_ratio)";
                synthesizeHyperboloid(originX, originY, originZ, spanX, heightY, spanZ, structMode, palMode, palette, parameterA, voxels, commands);
                break;

            case GEODESIC_SHELL:
                formula = "(x/a)^2 + (y/b)^2 + (z/c)^2 <= 1";
                synthesizeGeodesicShell(originX, originY, originZ, spanX, heightY, spanZ, structMode, palMode, palette, voxels, commands);
                break;

            case TORUS_RING:
                formula = "(R - sqrt(x^2 + z^2))^2 + y^2 <= r^2";
                synthesizeTorusRing(originX, originY, originZ, spanX, heightY, spanZ, structMode, palMode, palette, parameterA, voxels, commands);
                break;

            case EXTRUDED_POLYGON:
                int sides = (int) Math.round(parameterA);
                if (sides < 3) sides = 6; // default hexagon
                formula = "r <= R * cos(pi/n) / cos((theta mod (2pi/n)) - pi/n)";
                synthesizeExtrudedPolygon(originX, originY, originZ, spanX, heightY, spanZ, sides, structMode, palMode, palette, voxels, commands);
                break;
        }

        int surfaceEst = (int) Math.round(voxels.size() * 0.75);
        return new SynthesisResult(voxels, commands, formType, voxels.size(), surfaceEst, formula);
    }

    // --- Specific Parametric Math Kernels ---

    private void synthesizeCatenary(int ox, int oy, int oz, int spanX, int heightY, int spanZ,
                                    StructureMode structMode, PaletteMode palMode, List<String> palette,
                                    double sagParam, List<ParametricVoxel> voxels, List<String> commands) {
        int steps = Math.max(spanX, 4);
        int zWidth = Math.max(spanZ, 1);
        double maxSag = heightY > 0 ? heightY : 6.0;

        for (int i = 0; i <= steps; i++) {
            double u = (double) i / steps; // 0.0 to 1.0
            // Inverted parabolic arch / catenary sag
            double archY = oy + (sagParam <= 0.0 ? (4.0 * maxSag * u * (1.0 - u)) : (maxSag * (1.0 - 4.0 * (u - 0.5) * (u - 0.5))));
            int cy = (int) Math.round(archY);
            int cx = ox + i;

            for (int dz = 0; dz < zWidth; dz++) {
                int cz = oz + dz;
                boolean isEdge = (dz == 0 || dz == zWidth - 1 || i == 0 || i == steps);

                if (structMode == StructureMode.STRUCTURAL_WIREFRAME && !isEdge && (i % 3 != 0)) {
                    continue;
                }

                String block = pickBlock(palette, palMode, cy, oy, oy + heightY, i, steps, dz, zWidth);
                add(voxels, commands, cx, cy, cz, block, "CATENARY_RIB");

                if (structMode == StructureMode.SOLID_FILL && cy > oy) {
                    for (int fillY = oy; fillY < cy; fillY++) {
                        String fillBlock = pickBlock(palette, palMode, fillY, oy, oy + heightY, i, steps, dz, zWidth);
                        add(voxels, commands, cx, fillY, cz, fillBlock, "CATENARY_INFILL");
                    }
                }
            }
        }
    }

    private void synthesizeSinusoidalEaves(int ox, int oy, int oz, int spanX, int heightY, int spanZ,
                                          StructureMode structMode, PaletteMode palMode, List<String> palette,
                                          double flareCoeff, List<ParametricVoxel> voxels, List<String> commands) {
        if (flareCoeff <= 0.0) flareCoeff = 1.5;
        int halfX = spanX / 2;
        int halfZ = spanZ / 2;

        for (int dx = -halfX; dx <= halfX; dx++) {
            for (int dz = -halfZ; dz <= halfZ; dz++) {
                double normDist = Math.max(Math.abs(dx) / (double) halfX, Math.abs(dz) / (double) halfZ);
                // Roof slope rises toward center, flaring gently up at the extreme tips
                double slope = (1.0 - normDist) * heightY;
                double cornerFlare = Math.pow(normDist, 3.0) * flareCoeff;
                int cy = oy + (int) Math.round(slope + cornerFlare);

                int cx = ox + dx;
                int cz = oz + dz;

                boolean isRim = (Math.abs(dx) == halfX || Math.abs(dz) == halfZ);
                if (structMode == StructureMode.STRUCTURAL_WIREFRAME && !isRim && (dx % 2 != 0 || dz % 2 != 0)) {
                    continue;
                }

                String block = pickBlock(palette, palMode, cy, oy, oy + heightY, Math.abs(dx), halfX, Math.abs(dz), halfZ);
                add(voxels, commands, cx, cy, cz, block, isRim ? "CURVED_EAVE_RIM" : "ROOF_FACET");
            }
        }
    }

    private void synthesizeHelicalSpiral(int ox, int oy, int oz, int radiusX, int heightY, int radiusZ,
                                         StructureMode structMode, PaletteMode palMode, List<String> palette,
                                         double revolutions, double stepWidth,
                                         List<ParametricVoxel> voxels, List<String> commands) {
        if (revolutions <= 0.0) revolutions = 2.0;
        if (stepWidth < 1.0) stepWidth = 2.0;

        int totalSteps = heightY * 8;
        int rx = Math.max(radiusX, 3);
        int rz = Math.max(radiusZ, 3);

        for (int step = 0; step < totalSteps; step++) {
            double t = (double) step / totalSteps;
            double theta = t * revolutions * 2.0 * Math.PI;
            double curY = oy + t * heightY;
            int cy = (int) Math.round(curY);

            double cos = Math.cos(theta);
            double sin = Math.sin(theta);

            for (int w = 0; w < (int) Math.round(stepWidth); w++) {
                int cx = ox + (int) Math.round((rx - w) * cos);
                int cz = oz + (int) Math.round((rz - w) * sin);

                String block = pickBlock(palette, palMode, cy, oy, oy + heightY, step, totalSteps, w, (int) stepWidth);
                add(voxels, commands, cx, cy, cz, block, "HELICAL_TREAD");

                // Central spindle in solid fill mode
                if (structMode == StructureMode.SOLID_FILL && w == 0) {
                    add(voxels, commands, ox, cy, oz, palette.get(0), "HELICAL_SPINDLE");
                }
            }
        }
    }

    private void synthesizeHyperboloid(int ox, int oy, int oz, int maxRadius, int heightY, int waistRadius,
                                       StructureMode structMode, PaletteMode palMode, List<String> palette,
                                       double flaring, List<ParametricVoxel> voxels, List<String> commands) {
        if (waistRadius <= 0) waistRadius = maxRadius / 2;
        if (waistRadius < 2) waistRadius = 2;
        if (flaring <= 0.0) flaring = 1.0;

        int midY = oy + heightY / 2;

        for (int y = oy; y <= oy + heightY; y++) {
            double normalizedY = (double) (y - midY) / (heightY / 2.0);
            double r = waistRadius * Math.sqrt(1.0 + flaring * normalizedY * normalizedY);
            int intR = (int) Math.round(r);

            for (int dx = -intR; dx <= intR; dx++) {
                for (int dz = -intR; dz <= intR; dz++) {
                    double d2 = dx * dx + dz * dz;
                    double r2 = intR * intR;

                    boolean onShell = (d2 <= r2 && d2 >= (intR - 1) * (intR - 1));
                    boolean isInside = (d2 < (intR - 1) * (intR - 1));

                    if (structMode == StructureMode.STRUCTURAL_WIREFRAME) {
                        boolean isRib = (dx == 0 || dz == 0 || Math.abs(dx) == Math.abs(dz) || y % 3 == 0);
                        if (!onShell || !isRib) continue;
                    } else if (structMode == StructureMode.HOLLOW_SHELL) {
                        if (!onShell) continue;
                    }

                    String block = pickBlock(palette, palMode, y, oy, oy + heightY, dx + intR, intR * 2, dz + intR, intR * 2);
                    add(voxels, commands, ox + dx, y, oz + dz, block, onShell ? "HYPERBOLOID_SHELL" : "HYPERBOLOID_INFILL");
                }
            }
        }
    }

    private void synthesizeGeodesicShell(int ox, int oy, int oz, int rx, int ry, int rz,
                                         StructureMode structMode, PaletteMode palMode, List<String> palette,
                                         List<ParametricVoxel> voxels, List<String> commands) {
        if (rx < 2) rx = 6;
        if (ry < 2) ry = 6;
        if (rz < 2) rz = 6;

        for (int dy = 0; dy <= ry; dy++) {
            int y = oy + dy;
            double ny = (double) dy / ry;

            for (int dx = -rx; dx <= rx; dx++) {
                double nx = (double) dx / rx;
                for (int dz = -rz; dz <= rz; dz++) {
                    double nz = (double) dz / rz;

                    double distSq = nx * nx + ny * ny + nz * nz;
                    boolean onShell = (distSq <= 1.05 && distSq >= 0.80);

                    if (structMode == StructureMode.STRUCTURAL_WIREFRAME) {
                        boolean isRib = (dx == 0 || dz == 0 || Math.abs(dx) == Math.abs(dz) || dy % 3 == 0);
                        if (!onShell || !isRib) continue;
                    } else if (structMode == StructureMode.HOLLOW_SHELL) {
                        if (!onShell) continue;
                    } else if (distSq > 1.05) {
                        continue;
                    }

                    String block = pickBlock(palette, palMode, y, oy, oy + ry, dx + rx, rx * 2, dz + rz, rz * 2);
                    add(voxels, commands, ox + dx, y, oz + dz, block, onShell ? "DOME_FACET" : "DOME_CORE");
                }
            }
        }
    }

    private void synthesizeTorusRing(int ox, int oy, int oz, int majorRadius, int heightTube, int minorRadius,
                                     StructureMode structMode, PaletteMode palMode, List<String> palette,
                                     double orientationAxis, List<ParametricVoxel> voxels, List<String> commands) {
        if (majorRadius < 4) majorRadius = 8;
        if (minorRadius < 1) minorRadius = 2;

        int maxExt = majorRadius + minorRadius;
        for (int dx = -maxExt; dx <= maxExt; dx++) {
            for (int dz = -maxExt; dz <= maxExt; dz++) {
                double dCenter = Math.hypot(dx, dz);
                double dFromRing = dCenter - majorRadius;

                for (int dy = -minorRadius; dy <= minorRadius; dy++) {
                    double tubeDistSq = dFromRing * dFromRing + dy * dy;
                    boolean insideTube = tubeDistSq <= minorRadius * minorRadius;
                    boolean onTubeShell = insideTube && tubeDistSq >= (minorRadius - 1) * (minorRadius - 1);

                    if (structMode == StructureMode.STRUCTURAL_WIREFRAME) {
                        boolean isRib = (Math.abs(dx) == Math.abs(dz) || dx == 0 || dz == 0);
                        if (!onTubeShell || !isRib) continue;
                    } else if (structMode == StructureMode.HOLLOW_SHELL) {
                        if (!onTubeShell) continue;
                    } else if (!insideTube) {
                        continue;
                    }

                    int cy = oy + dy;
                    String block = pickBlock(palette, palMode, cy, oy - minorRadius, oy + minorRadius, dx + maxExt, maxExt * 2, dz + maxExt, maxExt * 2);
                    add(voxels, commands, ox + dx, cy, oz + dz, block, "TORUS_VOXEL");
                }
            }
        }
    }

    private void synthesizeExtrudedPolygon(int ox, int oy, int oz, int radius, int heightY, int spanZ,
                                           int sides, StructureMode structMode, PaletteMode palMode,
                                           List<String> palette, List<ParametricVoxel> voxels, List<String> commands) {
        if (sides < 3) sides = 6;
        double sideAngle = 2.0 * Math.PI / sides;

        for (int y = oy; y <= oy + heightY; y++) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    double dist = Math.hypot(dx, dz);
                    if (dist > radius) continue;

                    double angle = Math.atan2(dz, dx);
                    if (angle < 0) angle += 2.0 * Math.PI;

                    double sectorAngle = angle % sideAngle;
                    double cosVal = Math.cos(sectorAngle - sideAngle / 2.0);
                    double maxRAtAngle = radius * Math.cos(sideAngle / 2.0) / cosVal;

                    boolean insidePoly = dist <= maxRAtAngle;
                    boolean onShell = insidePoly && dist >= maxRAtAngle - 1.2;

                    if (structMode == StructureMode.STRUCTURAL_WIREFRAME) {
                        boolean isCorner = Math.abs(cosVal - Math.cos(sideAngle / 2.0)) < 0.05;
                        if (!onShell || (!isCorner && y != oy && y != oy + heightY)) continue;
                    } else if (structMode == StructureMode.HOLLOW_SHELL) {
                        if (!onShell) continue;
                    } else if (!insidePoly) {
                        continue;
                    }

                    String block = pickBlock(palette, palMode, y, oy, oy + heightY, dx + radius, radius * 2, dz + radius, radius * 2);
                    add(voxels, commands, ox + dx, y, oz + dz, block, onShell ? "POLYGON_FACET" : "POLYGON_CORE");
                }
            }
        }
    }

    // --- Material Selection Helper ---

    private static String pickBlock(List<String> palette, PaletteMode mode,
                                   int y, int minY, int maxY,
                                   int u, int maxU, int v, int maxV) {
        if (palette == null || palette.isEmpty()) {
            throw new IllegalArgumentException("palette must not be null or empty.");
        }
        if (palette.size() == 1 || mode == PaletteMode.UNIFORM) return palette.get(0);

        int n = palette.size();

        if (mode == PaletteMode.VERTICAL_GRADIENT) {
            double fraction = (maxY > minY) ? (double) (y - minY) / (maxY - minY) : 0.0;
            if (fraction < 0.0) fraction = 0.0;
            if (fraction > 1.0) fraction = 1.0;
            int idx = (int) (fraction * n);
            if (idx >= n) idx = n - 1;
            return palette.get(idx);
        } else if (mode == PaletteMode.RADIAL_GRADIENT) {
            double du = (maxU > 0) ? (double) u / maxU : 0.0;
            double dv = (maxV > 0) ? (double) v / maxV : 0.0;
            double rad = Math.sqrt(du * du + dv * dv);
            int idx = (int) (rad * n);
            if (idx >= n) idx = n - 1;
            return palette.get(idx);
        } else if (mode == PaletteMode.STRIPED_LATTICE) {
            int sum = u + v + y;
            return palette.get(Math.abs(sum) % n);
        }

        return palette.get(0);
    }

    private static void add(List<ParametricVoxel> voxels, List<String> commands,
                            int x, int y, int z, String blockState, String role) {
        voxels.add(new ParametricVoxel(x, y, z, blockState, role));
        commands.add("setblock " + x + " " + y + " " + z + " " + blockState);
    }
}
