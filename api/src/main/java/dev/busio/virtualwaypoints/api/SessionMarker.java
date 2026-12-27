package dev.busio.virtualwaypoints.api;

import java.util.Objects;

/** Session marker with an ID local to the registering integration. */
public record SessionMarker(String id, WaypointPosition target, String text,
                            WaypointMode mode, WaypointStyle style) {
    public SessionMarker(String id, WaypointPosition target, String text) {
        this(id, target, text, WaypointMode.PROJECTED, WaypointStyle.DEFAULT);
    }

    public SessionMarker(String id, WaypointPosition target, String text, WaypointStyle style) {
        this(id, target, text, WaypointMode.PROJECTED, style);
    }

    public SessionMarker {
        if (id == null || id.isBlank()) throw new IllegalArgumentException("Marker ID is required");
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(text, "text");
        Objects.requireNonNull(mode, "mode");
        Objects.requireNonNull(style, "style");
    }
}
