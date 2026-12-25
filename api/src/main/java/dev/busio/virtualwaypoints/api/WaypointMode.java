package dev.busio.virtualwaypoints.api;

public enum WaypointMode {
    WORLD,
    PROJECTED;

    public static WaypointMode parse(String value) {
        return switch (value.toLowerCase(java.util.Locale.ROOT)) {
            case "world" -> WORLD;
            case "projected" -> PROJECTED;
            default -> throw new IllegalArgumentException("Expected world or projected");
        };
    }
}

