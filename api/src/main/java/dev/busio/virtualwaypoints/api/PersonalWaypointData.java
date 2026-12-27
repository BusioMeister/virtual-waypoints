package dev.busio.virtualwaypoints.api;

/** Serializable state for a player's persistent waypoints during a network transfer. */
public record PersonalWaypointData(String id, String name, WaypointPosition position,
                                   WaypointMode mode, WaypointStyle style,
                                   boolean enabled, boolean death) {}
