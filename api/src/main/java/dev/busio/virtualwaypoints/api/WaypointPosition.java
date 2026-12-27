package dev.busio.virtualwaypoints.api;

/** Absolute coordinates in a world identified by its name. */
public record WaypointPosition(String worldName, double x, double y, double z) {
    public WaypointPosition {
        if (worldName == null || worldName.isBlank()) {
            throw new IllegalArgumentException("World name is required");
        }
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) {
            throw new IllegalArgumentException("Coordinates must be finite");
        }
    }
}
