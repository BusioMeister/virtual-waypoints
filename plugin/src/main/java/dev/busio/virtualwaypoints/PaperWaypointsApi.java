package dev.busio.virtualwaypoints;

import dev.busio.virtualwaypoints.api.VirtualWaypointsApi;
import dev.busio.virtualwaypoints.api.WaypointFeature;
import dev.busio.virtualwaypoints.api.WaypointMode;
import dev.busio.virtualwaypoints.api.WaypointPosition;
import dev.busio.virtualwaypoints.api.WaypointStyle;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.UUID;

final class PaperWaypointsApi implements VirtualWaypointsApi {
    private final Server server;
    private final WaypointService service;

    PaperWaypointsApi(Server server, WaypointService service) {
        this.server = server;
        this.service = service;
    }

    private Player player(UUID id) {
        Player player = server.getPlayer(id);
        if (player == null) throw new IllegalArgumentException("Player is offline: " + id);
        return player;
    }

    private Location location(WaypointPosition target) {
        World world = server.getWorld(target.worldName());
        if (world == null) throw new IllegalArgumentException("World is unavailable: " + target.worldName());
        return new Location(world, target.x(), target.y(), target.z());
    }

    @Override
    public void createPersonal(UUID playerId, String id, String displayName, WaypointPosition target, WaypointMode mode, WaypointStyle style) {
        service.createPersonal(player(playerId), id, displayName, location(target), mode, style);
    }

    @Override
    public void putMarker(UUID playerId, String id, WaypointPosition target, String text) {
        service.putMarker(player(playerId), id, location(target), Component.text(text));
    }

    @Override
    public void removeMarkers(UUID playerId, String idPrefix) {
        service.removeMarkers(player(playerId), idPrefix);
    }

    @Override
    public void removeMarkerEverywhere(String id) {
        service.removeMarkerEverywhere(id);
    }

    @Override
    public boolean setMode(UUID playerId, String id, WaypointMode mode) {
        return service.setMode(player(playerId), id, mode);
    }

    @Override
    public boolean setStyle(UUID playerId, String id, WaypointStyle style) {
        return service.setStyle(player(playerId), id, style);
    }

    @Override
    public boolean remove(UUID playerId, String id) {
        return service.remove(player(playerId), id);
    }

    @Override
    public int clear(UUID playerId) {
        return service.clear(player(playerId));
    }

    @Override
    public boolean contains(UUID playerId, String id) {
        return service.contains(player(playerId), id);
    }

    @Override
    public List<String> ids(UUID playerId) {
        return service.ids(player(playerId));
    }

    @Override
    public List<String> personalIds(UUID playerId) {
        return service.personalIds(player(playerId));
    }

    @Override
    public void setFeatureBlocked(UUID playerId, WaypointFeature feature, boolean blocked) {
        service.setFeatureBlocked(player(playerId), feature, blocked);
    }

    @Override
    public boolean isFeatureBlocked(UUID playerId, WaypointFeature feature) {
        return service.isFeatureBlocked(player(playerId), feature);
    }

    @Override
    public double projectionDistance() {
        return service.projectionDistance();
    }

    @Override
    public void projectionDistance(double distance) {
        service.projectionDistance(distance);
    }

    @Override
    public int updateTicks() {
        return service.updateTicks();
    }

    @Override
    public void updateTicks(int ticks) {
        service.updateTicks(ticks);
    }

    @Override
    public int teleportDuration() {
        return service.teleportDuration();
    }

    @Override
    public void teleportDuration(int duration) {
        service.teleportDuration(duration);
    }
}
