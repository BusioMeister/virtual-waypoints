package dev.busio.virtualwaypoints;

import dev.busio.virtualwaypoints.api.PluginWaypoints;
import dev.busio.virtualwaypoints.api.PersonalWaypointData;
import dev.busio.virtualwaypoints.api.SessionMarker;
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
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.server.PluginDisableEvent;

import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import java.util.logging.Level;

final class PaperWaypointsApi implements VirtualWaypointsApi, Listener {
    private final MarkerProviders providers;
    private final Server server;
    private final WaypointService service;

    PaperWaypointsApi(Server server, WaypointService service) {
        this.server = server;
        this.service = service;
        this.providers = new MarkerProviders(this::replaceMarkers,
                (message, error) -> server.getLogger().log(Level.WARNING, message, error));
    }

    @Override
    public PluginWaypoints register(String owner, Object... targets) {
        requireOwner(owner);
        return VirtualWaypointsApi.super.register(owner, targets);
    }

    @Override
    public void registerMarkers(String owner, Function<UUID, List<SessionMarker>> provider) {
        requireOwner(owner);
        providers.register(owner, provider, onlineIds());
    }

    @Override
    public void unregisterMarkers(String owner) {
        requireOwner(owner);
        providers.remove(owner, onlineIds());
    }

    @Override
    public void registerMarker(String owner, UUID playerId, SessionMarker marker) {
        requireOwner(owner);
        var resolved = resolve(providers.dynamicId(owner, marker.id()), marker);
        service.putMarker(player(playerId), resolved);
        providers.trackDynamic(owner);
    }

    @Override
    public boolean unregisterMarker(String owner, UUID playerId, String id) {
        requireOwner(owner);
        return service.removeSessionMarker(player(playerId), providers.dynamicId(owner, id));
    }

    private void requireOwner(String owner) {
        var plugin = server.getPluginManager().getPlugin(owner);
        if (plugin == null || !plugin.isEnabled() || !plugin.getName().equals(owner)) {
            throw new IllegalArgumentException("Expected the exact name of an enabled plugin: " + owner);
        }
    }

    @Override
    public void refreshMarkers(String owner, UUID playerId) {
        providers.refresh(owner, player(playerId).getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        providers.join(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onDisable(PluginDisableEvent event) {
        providers.disable(event.getPlugin().getName(), onlineIds());
    }

    void clearProviders() {
        providers.clear();
    }

    private List<UUID> onlineIds() {
        return server.getOnlinePlayers().stream().map(Player::getUniqueId).toList();
    }

    private void replaceMarkers(UUID playerId, String prefix, List<SessionMarker> markers) {
        Player player = player(playerId);
        var resolved = markers.stream().map(marker -> resolve(prefix + marker.id(), marker)).toList();
        service.replaceMarkers(player, prefix, resolved);
    }

    private WaypointService.Marker resolve(String id, SessionMarker marker) {
        return new WaypointService.Marker(id, location(marker.target()), Component.text(marker.text()),
                marker.mode(), marker.style());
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
    public List<PersonalWaypointData> personalWaypoints(UUID playerId) {
        return service.personalWaypoints(player(playerId));
    }

    @Override
    public void replacePersonalWaypoints(UUID playerId, List<PersonalWaypointData> waypoints) {
        service.replacePersonalWaypoints(player(playerId), waypoints);
    }

    @Override
    public void setPersonalWaypointsVisible(UUID playerId, boolean visible) {
        service.setPersonalWaypointsVisible(player(playerId), visible);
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
