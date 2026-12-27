package dev.busio.virtualwaypoints.api;

import java.util.Objects;

/** Projected marker with an ID local to the registering integration. */
public record SessionMarker(String id, WaypointPosition target, String text) {
    public SessionMarker {
        if (id == null || id.isBlank()) throw new IllegalArgumentException("Marker ID is required");
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(text, "text");
    }
}
