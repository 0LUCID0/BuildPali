package dev.buildpali.core.logic.clipboard.transform;

public final class OffsetParser implements TransformParser {
    @Override
    public ITransform parse(String arguments) throws IllegalArgumentException {
        if (arguments == null || arguments.trim().isEmpty()) throw new IllegalArgumentException("offset requires three integers: dx,dy,dz");
        String[] parts = arguments.split(",");
        if (parts.length != 3) throw new IllegalArgumentException("offset expects three comma-separated values");
        try {
            int dx = Integer.parseInt(parts[0].trim());
            int dy = Integer.parseInt(parts[1].trim());
            int dz = Integer.parseInt(parts[2].trim());
            return new OffsetTransform(dx, dy, dz);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid offset args: " + arguments);
        }
    }
}

