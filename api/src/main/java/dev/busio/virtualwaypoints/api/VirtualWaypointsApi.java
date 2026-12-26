package dev.busio.virtualwaypoints.api;

import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.List;

/**
 * Public service interface registered in Bukkit's ServicesManager by the
 * VirtualWaypoints Paper plugin.
 */
public interface VirtualWaypointsApi {
    /** Creates or replaces a personal waypoint with the default projected mode. */
    void create(Player player, String id, Location target);

    /** Creates or replaces a personal waypoint with an explicit mode and visual style. */
    default void create(Player player, String id, Location target, WaypointMode mode, WaypointStyle style) {
        create(player, id, target);
        setMode(player, id, mode);
        setStyle(player, id, style);
    }

    /** Creates a persistent personal waypoint with a player-facing display name. */
    default void createPersonal(Player player, String id, String displayName, Location target,
                                WaypointMode mode, WaypointStyle style) {
        create(player, id, target, mode, style);
    }

    /** Adds or updates a custom, player-only projected marker. */
    void putMarker(Player player, String id, Location target, Component text);

    /** Removes this player's markers whose IDs start with the supplied prefix. */
    void removeMarkers(Player player, String idPrefix);

    /** Removes the given marker ID from every online player. */
    void removeMarkerEverywhere(String id);

    boolean setMode(Player player, String id, WaypointMode mode);

    /** Updates label text/background colors. Returns false if the marker does not exist. */
    default boolean setStyle(Player player, String id, WaypointStyle style) {
        return false;
    }

    boolean remove(Player player, String id);

    /** Removes this player's persistent personal waypoints, leaving other plugins' markers intact. */
    int clear(Player player);

    boolean contains(Player player, String id);

    List<String> ids(Player player);

    /** IDs of persistent user-owned markers, excluding session markers from other plugins. */
    default List<String> personalIds(Player player) {
        return ids(player);
    }

    /** Sets a per-player feature block until cleared or the player disconnects. Call on the server thread. */
    void setFeatureBlocked(Player player, WaypointFeature feature, boolean blocked);

    /** Returns whether the server configuration or the player's session blocks this feature. */
    boolean isFeatureBlocked(Player player, WaypointFeature feature);

    double projectionDistance();

    void projectionDistance(double distance);

    int updateTicks();

    void updateTicks(int ticks);

    int teleportDuration();

    void teleportDuration(int duration);
}
