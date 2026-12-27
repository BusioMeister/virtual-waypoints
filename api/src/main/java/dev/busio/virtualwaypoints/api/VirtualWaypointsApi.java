package dev.busio.virtualwaypoints.api;

import java.util.List;
import java.util.UUID;
import java.util.function.Function;

/**
 * Waypoint operations for online players. Invoke on the host's main thread.
 * Unknown players and unavailable worlds cause IllegalArgumentException.
 */
public interface VirtualWaypointsApi {
    /** Returns the active host service, or throws IllegalStateException if unavailable. */
    static VirtualWaypointsApi get() {
        return VirtualWaypointsProvider.current();
    }

    /**
     * Binds the owner once and injects the same handle into all supplied instances.
     * Each target must declare or inherit a mutable @InjectWaypoints PluginWaypoints field.
     */
    default PluginWaypoints register(String owner, Object... targets) {
        return new PluginWaypoints(this, owner).inject(targets);
    }

    /**
     * Supplies session markers for current players and each new session.
     * Register once per integration using its exact name. Registering again replaces
     * the previous provider. The host removes its markers when the integration stops.
     */
    void registerMarkers(String owner, Function<UUID, List<SessionMarker>> provider);

    /** Stops the provider and clears its list, preserving individually registered markers. */
    void unregisterMarkers(String owner);

    /**
     * Adds or replaces one marker for an online player until logout or owner shutdown.
     * The case-insensitive ID is independent of the list supplied by registerMarkers.
     */
    void registerMarker(String owner, UUID playerId, SessionMarker marker);

    /** Removes only the individually registered marker. Returns false if absent. */
    boolean unregisterMarker(String owner, UUID playerId, String id);

    /** Re-evaluates one integration's markers after its data changes. */
    void refreshMarkers(String owner, UUID playerId);

    /** Creates or replaces a personal waypoint with the default projected mode. */
    default void create(UUID playerId, String id, WaypointPosition target) {
        create(playerId, id, target, WaypointMode.PROJECTED, WaypointStyle.DEFAULT);
    }

    /** Creates or replaces a personal waypoint with an explicit mode and visual style. */
    default void create(UUID playerId, String id, WaypointPosition target, WaypointMode mode, WaypointStyle style) {
        createPersonal(playerId, id, id, target, mode, style);
    }

    /** Creates a persistent personal waypoint with a player-facing display name. */
    void createPersonal(UUID playerId, String id, String displayName, WaypointPosition target,
                        WaypointMode mode, WaypointStyle style);

    /** Adds or updates a custom, player-only projected marker with a plain-text label. */
    void putMarker(UUID playerId, String id, WaypointPosition target, String text);

    /** Removes this player's markers whose IDs start with the supplied prefix. */
    void removeMarkers(UUID playerId, String idPrefix);

    /** Removes the given marker ID from every online player. */
    void removeMarkerEverywhere(String id);

    boolean setMode(UUID playerId, String id, WaypointMode mode);

    /** Updates label text/background colors. Returns false if the marker does not exist. */
    boolean setStyle(UUID playerId, String id, WaypointStyle style);

    boolean remove(UUID playerId, String id);

    /** Removes this player's persistent personal waypoints, leaving other plugins' markers intact. */
    int clear(UUID playerId);

    boolean contains(UUID playerId, String id);

    List<String> ids(UUID playerId);

    /** IDs of persistent user-owned markers, excluding session markers from other plugins. */
    List<String> personalIds(UUID playerId);

    /** Returns a copy of the player's persistent waypoint data for a network transfer. */
    List<PersonalWaypointData> personalWaypoints(UUID playerId);

    /** Replaces persistent personal waypoints with transfer data, preserving other integrations' markers. */
    void replacePersonalWaypoints(UUID playerId, List<PersonalWaypointData> waypoints);

    /** Controls rendering only; hidden personal waypoints remain stored and transferable. */
    void setPersonalWaypointsVisible(UUID playerId, boolean visible);

    /** Sets a per-player feature block until cleared or the player disconnects. Call on the server thread. */
    void setFeatureBlocked(UUID playerId, WaypointFeature feature, boolean blocked);

    /** Returns whether the server configuration or the player's session blocks this feature. */
    boolean isFeatureBlocked(UUID playerId, WaypointFeature feature);

    double projectionDistance();

    void projectionDistance(double distance);

    int updateTicks();

    void updateTicks(int ticks);

    int teleportDuration();

    void teleportDuration(int duration);
}
