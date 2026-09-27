package dev.buildpali.core.logic.pos;


/**
 * Geometric operations (expand, contract, shift, inset, outset) on cuboid regions.
 */
public final class CuboidRegionOperations {

    private CuboidRegionOperations() {}

    public static Region expand(Region region, RegionOperation.Direction direction, int amount) {
        if (amount < 0) {
            return contract(region, direction.opposite(), -amount);
        }

        int minX = region.getMinX();
        int minY = region.getMinY();
        int minZ = region.getMinZ();
        int maxX = region.getMaxX();
        int maxY = region.getMaxY();
        int maxZ = region.getMaxZ();

        switch (direction) {
            case UP:    maxY += amount; break;
            case DOWN:  minY -= amount; break;
            case NORTH: minZ -= amount; break;
            case SOUTH: maxZ += amount; break;
            case EAST:  maxX += amount; break;
            case WEST:  minX -= amount; break;
        }

        return Region.of(minX, minY, minZ, maxX, maxY, maxZ);
    }

    public static Region expandBoth(Region region, RegionOperation.Direction direction, int amount) {
        Region expanded = expand(region, direction, amount);
        return expand(expanded, direction.opposite(), amount);
    }

    public static Region expandHorizontal(Region region, int amount) {
        return Region.of(
            region.getMinX() - amount,
            region.getMinY(),
            region.getMinZ() - amount,
            region.getMaxX() + amount,
            region.getMaxY(),
            region.getMaxZ() + amount
        );
    }

    public static Region expandVertical(Region region, int amount) {
        return Region.of(
            region.getMinX(),
            region.getMinY() - amount,
            region.getMinZ(),
            region.getMaxX(),
            region.getMaxY() + amount,
            region.getMaxZ()
        );
    }

    public static Region contract(Region region, RegionOperation.Direction direction, int amount) {
        if (amount < 0) {
            return expand(region, direction.opposite(), -amount);
        }

        int minX = region.getMinX();
        int minY = region.getMinY();
        int minZ = region.getMinZ();
        int maxX = region.getMaxX();
        int maxY = region.getMaxY();
        int maxZ = region.getMaxZ();

        switch (direction) {
            case UP:    maxY = Math.max(minY, maxY - amount); break;
            case DOWN:  minY = Math.min(maxY, minY + amount); break;
            case NORTH: minZ = Math.min(maxZ, minZ + amount); break;
            case SOUTH: maxZ = Math.max(minZ, maxZ - amount); break;
            case EAST:  maxX = Math.max(minX, maxX - amount); break;
            case WEST:  minX = Math.min(maxX, minX + amount); break;
        }

        return Region.of(minX, minY, minZ, maxX, maxY, maxZ);
    }

    public static Region contractBoth(Region region, RegionOperation.Direction direction, int amount) {
        Region contracted = contract(region, direction, amount);
        return contract(contracted, direction.opposite(), amount);
    }

    public static Region shift(Region region, RegionOperation.Direction direction, int amount) {
        int dx = direction.getDx() * amount;
        int dy = direction.getDy() * amount;
        int dz = direction.getDz() * amount;

        return Region.of(
            region.getMinX() + dx,
            region.getMinY() + dy,
            region.getMinZ() + dz,
            region.getMaxX() + dx,
            region.getMaxY() + dy,
            region.getMaxZ() + dz
        );
    }

    public static Region shift(Region region, int dx, int dy, int dz) {
        return Region.of(
            region.getMinX() + dx,
            region.getMinY() + dy,
            region.getMinZ() + dz,
            region.getMaxX() + dx,
            region.getMaxY() + dy,
            region.getMaxZ() + dz
        );
    }

    public static Region inset(Region region, int amount) {
        int minX = Math.min(region.getMaxX(), region.getMinX() + amount);
        int minY = Math.min(region.getMaxY(), region.getMinY() + amount);
        int minZ = Math.min(region.getMaxZ(), region.getMinZ() + amount);
        int maxX = Math.max(minX, region.getMaxX() - amount);
        int maxY = Math.max(minY, region.getMaxY() - amount);
        int maxZ = Math.max(minZ, region.getMaxZ() - amount);

        return Region.of(minX, minY, minZ, maxX, maxY, maxZ);
    }

    public static Region inset(Region region, int horizontal, int vertical) {
        int minX = Math.min(region.getMaxX(), region.getMinX() + horizontal);
        int minY = Math.min(region.getMaxY(), region.getMinY() + vertical);
        int minZ = Math.min(region.getMaxZ(), region.getMinZ() + horizontal);
        int maxX = Math.max(minX, region.getMaxX() - horizontal);
        int maxY = Math.max(minY, region.getMaxY() - vertical);
        int maxZ = Math.max(minZ, region.getMaxZ() - horizontal);

        return Region.of(minX, minY, minZ, maxX, maxY, maxZ);
    }

    public static Region outset(Region region, int amount) {
        return Region.of(
            region.getMinX() - amount,
            region.getMinY() - amount,
            region.getMinZ() - amount,
            region.getMaxX() + amount,
            region.getMaxY() + amount,
            region.getMaxZ() + amount
        );
    }

    public static Region outset(Region region, int horizontal, int vertical) {
        return Region.of(
            region.getMinX() - horizontal,
            region.getMinY() - vertical,
            region.getMinZ() - horizontal,
            region.getMaxX() + horizontal,
            region.getMaxY() + vertical,
            region.getMaxZ() + horizontal
        );
    }
}
