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

    /** Adds or updates a custom, player-only projected marker. */
    void putMarker(Player player, String id, Location target, Component text);

    /** Removes this player's markers whose IDs start with the supplied prefix. */
    void removeMarkers(Player player, String idPrefix);

    /** Removes the given marker ID from every online player. */
    void removeMarkerEverywhere(String id);

    boolean setMode(Player player, String id, WaypointMode mode);

    boolean remove(Player player, String id);

    int clear(Player player);

    boolean contains(Player player, String id);

    List<String> ids(Player player);

    double projectionDistance();

    void projectionDistance(double distance);

    int updateTicks();

    void updateTicks(int ticks);

    int teleportDuration();

    void teleportDuration(int duration);
}
