package dev.busio.virtualwaypoints.api;

/** Player-facing waypoint features that another plugin can block for a session. */
public enum WaypointFeature {
    CREATE,
    EDIT,
    DELETE,
    LOAD,
    SETTINGS,
    /** Hides death markers and locks their visibility setting; death history is still recorded. */
    DEATH_MARKERS
}
