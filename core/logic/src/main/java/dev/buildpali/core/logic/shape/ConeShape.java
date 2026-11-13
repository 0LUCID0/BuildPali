package dev.buildpali.core.logic.shape;

import dev.buildpali.api.msg.InputException;
import dev.buildpali.api.world.BlockPos3i;

import java.util.List;
import java.util.stream.Stream;
import java.util.Locale;

/**
 * Cone shape generator.
 * Generates cones along X, Y, or Z axis.
 */
public class ConeShape extends AbstractShape {

    private final double baseRadius;
    private final int height;
    private final boolean hollow;
    private final String axis; // "x", "y", or "z" - cone direction
    private final BlockPos3i center;

    public ConeShape(double baseRadius, int height, boolean hollow) {
        this(baseRadius, height, hollow, "y", BlockPos3i.ZERO);
    }

    public ConeShape(double baseRadius, int height, boolean hollow, String axis) {
        this(baseRadius, height, hollow, axis, BlockPos3i.ZERO);
    }

    public ConeShape(double baseRadius, int height, boolean hollow, BlockPos3i center) {
        this(baseRadius, height, hollow, "y", center);
    }

    public ConeShape(double baseRadius, int height, boolean hollow, String axis, BlockPos3i center) {
        if (baseRadius <= 0) {
            throw new InputException("msg.parse.shape.base_radius_must_be_positive", "Base radius must be positive");
        }
        if (height <= 0) {
            throw new InputException("msg.parse.shape.height_must_be_positive", "Height must be positive");
        }
        this.baseRadius = baseRadius;
        this.height = height;
        this.hollow = hollow;
        this.axis = axis != null ? axis.toLowerCase(Locale.ROOT) : "y";
        this.center = center;
    }

    @Override
    public String getShapeType() {
        return "cone";
    }

    @Override
    public Stream<BlockPos3i> generatePositions() {
        List<BlockPos3i> positions = positions();
        positions.clear();

        for (int h = 0; h < height; h++) {
            // Normalize h to 0.0 ~ 1.0 range, where 0 is base and 1.0 is top
            double normalizedH = (height > 1) ? (double) h / (height - 1) : 0.0;
            double progress = 1.0 - normalizedH;  // Reverse for cone (0 at top, 1 at base)
            double currentRadius = baseRadius * progress;
            currentRadius = Math.max(0.5, currentRadius);  // Ensure at least 0.5 at tip
            double currentRadiusSquared = currentRadius * currentRadius;
            double innerRadiusSquared = Math.max(0, (currentRadius - 1) * (currentRadius - 1));
            int curR = (int) Math.ceil(currentRadius);
            boolean isHollowLayer = hollow && h > 0;

            switch (axis) {
                case "x":
                    for (int y = -curR; y <= curR; y++) {
                        double y2 = (double) y * y;
                        if (y2 > currentRadiusSquared) continue;

                        if (!isHollowLayer) {
                            int maxZ = (int) Math.sqrt(currentRadiusSquared - y2);
                            for (int z = -maxZ; z <= maxZ; z++) {
                                positions.add(center.add(h, y, z));
                            }
                        } else {
                            for (int z = -curR; z <= curR; z++) {
                                double distSquared = y2 + (double) z * z;
                                if (distSquared <= currentRadiusSquared && distSquared > innerRadiusSquared) {
                                    positions.add(center.add(h, y, z));
                                }
                            }
                        }
                    }
                    break;
                case "z":
                    for (int x = -curR; x <= curR; x++) {
                        double x2 = (double) x * x;
                        if (x2 > currentRadiusSquared) continue;

                        if (!isHollowLayer) {
                            int maxY = (int) Math.sqrt(currentRadiusSquared - x2);
                            for (int y = -maxY; y <= maxY; y++) {
                                positions.add(center.add(x, y, h));
                            }
                        } else {
                            for (int y = -curR; y <= curR; y++) {
                                double distSquared = x2 + (double) y * y;
                                if (distSquared <= currentRadiusSquared && distSquared > innerRadiusSquared) {
                                    positions.add(center.add(x, y, h));
                                }
                            }
                        }
                    }
                    break;
                default: // "y"
                    for (int x = -curR; x <= curR; x++) {
                        double x2 = (double) x * x;
                        if (x2 > currentRadiusSquared) continue;

                        if (!isHollowLayer) {
                            int maxZ = (int) Math.sqrt(currentRadiusSquared - x2);
                            for (int z = -maxZ; z <= maxZ; z++) {
                                positions.add(center.add(x, h, z));
                            }
                        } else {
                            for (int z = -curR; z <= curR; z++) {
                                double distSquared = x2 + (double) z * z;
                                if (distSquared <= currentRadiusSquared && distSquared > innerRadiusSquared) {
                                    positions.add(center.add(x, h, z));
                                }
                            }
                        }
                    }
                    break;
            }
        }

        return stream();
    }

    private boolean shouldPlace(double distSquared, double currentRadiusSquared, double innerRadiusSquared, int h) {
        if (hollow && h > 0) {
            return distSquared <= currentRadiusSquared && distSquared > innerRadiusSquared;
        } else {
            return distSquared <= currentRadiusSquared;
        }
    }

    @Override
    public Stream<BlockPos3i> generateSurface() {
        return new ConeShape(baseRadius, height, true, axis, center).generatePositions();
    }

    @Override
    public long estimateBlockCount() {
        if (hollow) {
            long base = (long) (Math.PI * baseRadius * baseRadius);
            double slantHeight = Math.sqrt(baseRadius * baseRadius + height * height);
            long lateral = (long) (Math.PI * baseRadius * slantHeight);
            return base + lateral;
        } else {
            return (long) (Math.PI * baseRadius * baseRadius * height / 3.0);
        }
    }

    @Override
    public boolean contains(BlockPos3i pos) {
        int dx = pos.getX() - center.getX();
        int dy = pos.getY() - center.getY();
        int dz = pos.getZ() - center.getZ();

        int h;
        double distSquared;
        switch (axis) {
            case "x":
                h = dx;
                distSquared = dy * dy + dz * dz;
                break;
            case "z":
                h = dz;
                distSquared = dx * dx + dy * dy;
                break;
            default: // "y"
                h = dy;
                distSquared = dx * dx + dz * dz;
                break;
        }

        if (h < 0 || h >= height) {
            return false;
        }

        double progress = 1.0 - ((double) h / height);
        double allowedRadius = baseRadius * progress;
        return distSquared <= allowedRadius * allowedRadius;
    }

    @Override
    public ShapeBounds getBounds() {
        int r = (int) Math.ceil(baseRadius);
        switch (axis) {
            case "x":
                return bounds(
                    center.getX(), center.getY() - r, center.getZ() - r,
                    center.getX() + height - 1, center.getY() + r, center.getZ() + r
                );
            case "z":
                return bounds(
                    center.getX() - r, center.getY() - r, center.getZ(),
                    center.getX() + r, center.getY() + r, center.getZ() + height - 1
                );
            default: // "y"
                return bounds(
                    center.getX() - r, center.getY(), center.getZ() - r,
                    center.getX() + r, center.getY() + height - 1, center.getZ() + r
                );
        }
    }

    public String getAxis() { return axis; }
}

