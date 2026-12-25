package dev.busio.virtualwaypoints;

import dev.busio.virtualwaypoints.api.VirtualWaypointsApi;
import dev.busio.virtualwaypoints.api.WaypointMode;
import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerUnloadChunk;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Personal virtual waypoints rendered only to their owning player.
 */
public final class WaypointService implements VirtualWaypointsApi, Listener, AutoCloseable {
    private static final double FOCUS_ANGLE_DEGREES = 4.5;
    private static final int DEFAULT_UPDATE_TICKS = 1;
    private static final int DEFAULT_TELEPORT_DURATION = 1;
    private static final double DEFAULT_PROJECTION_DISTANCE = 64.0;
    private static final int INTERPOLATION_DURATION = 0;
    private static final double MOVEMENT_THRESHOLD_SQUARED = 1.0e-4;

    private static final class Instance {
        private final String id;
        private WaypointTarget target;
        private final int entityId;
        private WaypointMode mode = WaypointMode.PROJECTED;
        private Component customText;
        private boolean visible;
        private Location lastPosition;
        private Component lastText;
        private float lastScale = Float.NaN;
        private int lastTeleportDuration = -1;

        private Instance(String id, WaypointTarget target, int entityId) {
            this.id = id;
            this.target = target;
            this.entityId = entityId;
        }
    }

    private final JavaPlugin plugin;
    private final WaypointRenderer renderer = new WaypointRenderer();
    private final Map<UUID, Map<String, Instance>> sessions = new HashMap<>();
    private final PacketListenerAbstract chunkUnloadListener;
    private double projectionDistance = DEFAULT_PROJECTION_DISTANCE;
    private int updateTicks = DEFAULT_UPDATE_TICKS;
    private int teleportDuration = DEFAULT_TELEPORT_DURATION;
    private BukkitTask updateTask;

    public WaypointService(JavaPlugin plugin) {
        this.plugin = plugin;
        this.chunkUnloadListener = new PacketListenerAbstract() {
            @Override
            public void onPacketSend(PacketSendEvent event) {
                if (event.getPacketType() != PacketType.Play.Server.UNLOAD_CHUNK) return;
                Player recipient = (Player) event.getPlayer();
                if (recipient == null) return;
                UUID playerId = recipient.getUniqueId();
                WrapperPlayServerUnloadChunk packet = new WrapperPlayServerUnloadChunk(event);
                int chunkX = packet.getChunkX();
                int chunkZ = packet.getChunkZ();
                // The client removes entities when forgetting their owning chunk. Re-spawn after that
                // packet has been sent, but only when one of our current virtual displays was there.
                Bukkit.getScheduler().runTaskLater(plugin,
                        () -> restoreAfterChunkUnload(playerId, chunkX, chunkZ), 1L);
            }
        };
        PacketEvents.getAPI().getEventManager().registerListener(chunkUnloadListener);
        scheduleUpdates();
    }

    public void create(Player player, String id, Location target) {
        String key = normalize(id);
        remove(player, key);
        Instance instance = new Instance(key, WaypointTarget.at(target), renderer.nextEntityId());
        sessions.computeIfAbsent(player.getUniqueId(), ignored -> new LinkedHashMap<>()).put(key, instance);
        refresh(player, instance);
    }

    /**
     * Adds or updates a player-only projected marker. Used by guild features so they share the
     * same packet renderer, chunk-unload recovery, size and background behavior as /waypoint.
     */
    public void putMarker(Player player, String id, Location target, Component text) {
        String key = normalize(id);
        Map<String, Instance> waypoints = sessions.computeIfAbsent(
                player.getUniqueId(), ignored -> new LinkedHashMap<>());
        Instance instance = waypoints.get(key);
        if (instance == null) {
            instance = new Instance(key, WaypointTarget.at(target), renderer.nextEntityId());
            waypoints.put(key, instance);
        } else {
            instance.target = WaypointTarget.at(target);
        }
        instance.mode = WaypointMode.PROJECTED;
        instance.customText = text;
        refresh(player, instance);
    }

    public void removeMarkers(Player player, String idPrefix) {
        Map<String, Instance> waypoints = sessions.get(player.getUniqueId());
        if (waypoints == null) return;
        String prefix = normalize(idPrefix);
        for (String id : List.copyOf(waypoints.keySet())) {
            if (id.startsWith(prefix)) remove(player, id);
        }
    }

    public void removeMarkerEverywhere(String id) {
        String key = normalize(id);
        for (Player player : Bukkit.getOnlinePlayers()) remove(player, key);
    }

    public boolean setMode(Player player, String id, WaypointMode mode) {
        Instance instance = get(player, id);
        if (instance == null) return false;
        instance.mode = mode;
        instance.lastPosition = null;
        refresh(player, instance);
        return true;
    }

    public boolean remove(Player player, String id) {
        Map<String, Instance> waypoints = sessions.get(player.getUniqueId());
        if (waypoints == null) return false;
        Instance removed = waypoints.remove(normalize(id));
        if (removed == null) return false;
        hide(player, removed);
        if (waypoints.isEmpty()) sessions.remove(player.getUniqueId());
        return true;
    }

    public int clear(Player player) {
        Map<String, Instance> waypoints = sessions.remove(player.getUniqueId());
        if (waypoints == null) return 0;
        waypoints.values().forEach(instance -> hide(player, instance));
        return waypoints.size();
    }

    public boolean contains(Player player, String id) {
        return get(player, id) != null;
    }

    public List<String> ids(Player player) {
        Map<String, Instance> waypoints = sessions.get(player.getUniqueId());
        return waypoints == null ? List.of() : List.copyOf(waypoints.keySet());
    }

    public double projectionDistance() {
        return projectionDistance;
    }

    public void projectionDistance(double distance) {
        if (!Double.isFinite(distance) || distance < 1.0 || distance > 256.0) {
            throw new IllegalArgumentException("Projection distance must be between 1 and 256 blocks");
        }
        projectionDistance = distance;
        refreshOnlinePlayers();
    }

    public int updateTicks() {
        return updateTicks;
    }

    public int teleportDuration() {
        return teleportDuration;
    }

    public void teleportDuration(int duration) {
        if (duration < 0 || duration > 1) {
            throw new IllegalArgumentException("Teleport duration must be 0 or 1 tick");
        }
        if (teleportDuration == duration) return;
        teleportDuration = duration;
        refreshOnlinePlayers();
    }

    public void updateTicks(int ticks) {
        if (ticks < 1 || ticks > 20) throw new IllegalArgumentException("Update interval must be 1..20 ticks");
        if (updateTicks == ticks) return;
        updateTicks = ticks;
        scheduleUpdates();
        refreshOnlinePlayers();
    }

    private Instance get(Player player, String id) {
        Map<String, Instance> waypoints = sessions.get(player.getUniqueId());
        return waypoints == null ? null : waypoints.get(normalize(id));
    }

    private static String normalize(String id) {
        return id.toLowerCase(Locale.ROOT);
    }

    private void scheduleUpdates() {
        if (updateTask != null) updateTask.cancel();
        updateTask = Bukkit.getScheduler().runTaskTimer(plugin, this::refreshOnlinePlayers, updateTicks, updateTicks);
    }

    private void refreshOnlinePlayers() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            Map<String, Instance> waypoints = sessions.get(player.getUniqueId());
            if (waypoints != null) waypoints.values().forEach(instance -> refresh(player, instance));
        }
    }

    private void refresh(Player player, Instance instance) {
        if (!player.isOnline() || !instance.target.world().equalsIgnoreCase(player.getWorld().getName())) {
            hide(player, instance);
            return;
        }
        Location target = instance.target.in(player.getWorld());
        Location renderAt = instance.mode == WaypointMode.WORLD
                ? target
                : WaypointProjection.project(player.getEyeLocation(), target, projectionDistance);
        if (renderAt == null) {
            hide(player, instance);
            return;
        }

        double actualDistance = WaypointProjection.distance(player.getEyeLocation(), target);
        boolean focused = WaypointProjection.focused(player.getEyeLocation(), target, FOCUS_ANGLE_DEGREES);
        Component text = instance.customText != null
                ? instance.customText
                : component(instance.id, actualDistance, focused);
        float scale = WaypointProjection.screenScale(
                WaypointProjection.distance(player.getEyeLocation(), renderAt));

        if (!instance.visible) {
            renderer.spawn(player, instance.entityId, renderAt, text,
                    scale, INTERPOLATION_DURATION, teleportDuration);
            instance.visible = true;
            instance.lastPosition = renderAt.clone();
            instance.lastText = text;
            instance.lastScale = scale;
            instance.lastTeleportDuration = teleportDuration;
            return;
        }

        // Absolute teleport packets keep this virtual entity client-side and do not touch target chunks.
        if (instance.lastPosition == null
                || instance.lastPosition.distanceSquared(renderAt) > MOVEMENT_THRESHOLD_SQUARED) {
            renderer.move(player, instance.entityId, renderAt, false);
            instance.lastPosition = renderAt.clone();
        }
        if (!text.equals(instance.lastText) || Math.abs(scale - instance.lastScale) > 0.01f
                || instance.lastTeleportDuration != teleportDuration) {
            renderer.metadata(player, instance.entityId, text, scale,
                    INTERPOLATION_DURATION, teleportDuration);
            instance.lastText = text;
            instance.lastScale = scale;
            instance.lastTeleportDuration = teleportDuration;
        }
    }

    private static Component component(String id, double distance, boolean focused) {
        Component marker = Component.text("◆", focused ? NamedTextColor.AQUA : NamedTextColor.GOLD);
        Component label = focused ? Component.text(" " + id, NamedTextColor.WHITE) : Component.empty();
        Component range = Component.text("  " + Math.round(distance) + " blocks", NamedTextColor.YELLOW);
        return marker.append(label).append(range);
    }

    private void hide(Player player, Instance instance) {
        if (!instance.visible) return;
        if (player.isOnline()) renderer.destroy(player, instance.entityId);
        instance.visible = false;
        instance.lastPosition = null;
        instance.lastText = null;
        instance.lastScale = Float.NaN;
        instance.lastTeleportDuration = -1;
    }

    private void refreshPlayer(Player player) {
        Map<String, Instance> waypoints = sessions.get(player.getUniqueId());
        if (waypoints != null) waypoints.values().forEach(instance -> refresh(player, instance));
    }

    private void restoreAfterChunkUnload(UUID playerId, int unloadedChunkX, int unloadedChunkZ) {
        Player player = Bukkit.getPlayer(playerId);
        if (player == null || !player.isOnline()) return;
        Map<String, Instance> waypoints = sessions.get(playerId);
        if (waypoints == null) return;
        for (Instance instance : waypoints.values()) {
            Location previous = instance.lastPosition;
            if (!instance.visible || previous == null
                    || (previous.getBlockX() >> 4) != unloadedChunkX
                    || (previous.getBlockZ() >> 4) != unloadedChunkZ) {
                continue;
            }
            // Forget-level-chunk removed this fake entity client-side. Do not send destroy here;
            // mark it absent and let refresh compute the latest projection and spawn it again.
            instance.visible = false;
            instance.lastPosition = null;
            instance.lastText = null;
            instance.lastScale = Float.NaN;
            instance.lastTeleportDuration = -1;
            refresh(player, instance);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        sessions.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        Bukkit.getScheduler().runTaskLater(plugin, () -> refreshPlayer(event.getPlayer()), 1L);
    }

    @EventHandler
    public void onWorldChange(PlayerChangedWorldEvent event) {
        Bukkit.getScheduler().runTaskLater(plugin, () -> refreshPlayer(event.getPlayer()), 1L);
    }

    @Override
    public void close() {
        if (updateTask != null) updateTask.cancel();
        PacketEvents.getAPI().getEventManager().unregisterListener(chunkUnloadListener);
        for (Player player : Bukkit.getOnlinePlayers()) clear(player);
        sessions.clear();
    }
}

