package dev.busio.virtualwaypoints;

import dev.busio.virtualwaypoints.api.WaypointFeature;
import dev.busio.virtualwaypoints.api.PersonalWaypointData;
import dev.busio.virtualwaypoints.api.WaypointMode;
import dev.busio.virtualwaypoints.api.WaypointStyle;
import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerUnloadChunk;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Personal virtual waypoints rendered only to their owning player.
 */
public final class WaypointService implements Listener, AutoCloseable {
    record PersonalWaypointView(String id, String displayName, Location target,
                                WaypointMode mode, WaypointStyle style, boolean enabled, boolean death) {}
    record DeletionCandidate(String id, int entityId, String name, WaypointTarget target) {}

    private static final double FOCUS_ANGLE_DEGREES = 4.5;
    private static final int DEFAULT_UPDATE_TICKS = 1;
    private static final int DEFAULT_TELEPORT_DURATION = 1;
    private static final double DEFAULT_PROJECTION_DISTANCE = 64.0;
    private static final int INTERPOLATION_DURATION = 0;
    private static final double MOVEMENT_THRESHOLD_SQUARED = 1.0e-4;
    private static final int DEATH_HISTORY_LIMIT = 3;
    private static final WaypointStyle DEATH_STYLE = new WaypointStyle(0xFF7070, WaypointStyle.DEFAULT.backgroundArgb());
    private static final class Instance {
        private final String id;
        private final String displayName;
        private WaypointTarget target;
        private final int entityId;
        private final boolean personal;
        private WaypointMode mode = WaypointMode.PROJECTED;
        private WaypointStyle style = WaypointStyle.DEFAULT;
        private boolean enabled = true;
        private boolean death;
        private Component customText;
        private boolean visible;
        private Location lastPosition;
        private Component lastText;
        private float lastScale = Float.NaN;
        private int lastTeleportDuration = -1;

        private Instance(String id, String displayName, WaypointTarget target, int entityId, boolean personal) {
            this.id = id;
            this.displayName = displayName;
            this.target = target;
            this.entityId = entityId;
            this.personal = personal;
        }
    }

    private final JavaPlugin plugin;
    private final PersonalWaypointStore personalStore;
    private final WaypointRenderer renderer = new WaypointRenderer();
    private final Map<UUID, Map<String, Instance>> sessions = new HashMap<>();
    private final Map<UUID, List<Instance>> loadedWaypoints = new HashMap<>();
    private final Set<UUID> hiddenDeathMarkers = new HashSet<>();
    private final Set<UUID> hiddenPersonalWaypoints = new HashSet<>();
    private final Map<UUID, EnumSet<WaypointFeature>> featureBlocks = new HashMap<>();
    private final EnumSet<WaypointFeature> serverFeatureBlocks = EnumSet.noneOf(WaypointFeature.class);
    private final int maxPersonalWaypoints;
    private final PacketListenerAbstract chunkUnloadListener;
    private double projectionDistance = DEFAULT_PROJECTION_DISTANCE;
    private int updateTicks = DEFAULT_UPDATE_TICKS;
    private int teleportDuration = DEFAULT_TELEPORT_DURATION;
    private BukkitTask updateTask;

    public WaypointService(JavaPlugin plugin) {
        this.plugin = plugin;
        this.personalStore = new PersonalWaypointStore(plugin.getDataFolder().toPath());
        this.maxPersonalWaypoints = Math.max(1, Math.min(500,
                plugin.getConfig().getInt("personal-waypoints.maximum-per-player", 50)));
        for (String configuredFeature : plugin.getConfig().getStringList("blocked-features")) {
            try {
                serverFeatureBlocks.add(WaypointFeature.valueOf(configuredFeature.strip()
                        .toUpperCase(Locale.ROOT).replace('-', '_')));
            } catch (IllegalArgumentException ex) {
                plugin.getLogger().warning("Unknown entry in blocked-features: " + configuredFeature);
            }
        }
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
        create(player, id, target, WaypointMode.PROJECTED, WaypointStyle.DEFAULT);
    }

    public void create(Player player, String id, Location target, WaypointMode mode, WaypointStyle style) {
        createPersonal(player, id, id, target, mode, style);
    }

    public void createPersonal(Player player, String id, String displayName, Location target,
                               WaypointMode mode, WaypointStyle style) {
        createPersonal(player, id, displayName, target, mode, style, false);
    }

    private void createPersonal(Player player, String id, String displayName, Location target,
                                WaypointMode mode, WaypointStyle style, boolean death) {
        if (target == null || target.getWorld() == null) {
            throw new IllegalArgumentException("Waypoint needs a valid world and position");
        }
        if (mode == null || style == null) {
            throw new IllegalArgumentException("Waypoint mode and style are required");
        }
        if (id == null || id.isBlank() || id.length() > 64) {
            throw new IllegalArgumentException("Waypoint ID must contain 1 to 64 characters.");
        }
        String normalizedId = normalize(id);
        String key = personalKey(normalizedId);
        Map<String, Instance> waypoints = sessions.computeIfAbsent(
                player.getUniqueId(), ignored -> new LinkedHashMap<>());
        Instance existing = waypoints.get(key);
        WaypointFeature feature = existing == null ? WaypointFeature.CREATE : WaypointFeature.EDIT;
        if (!death && isFeatureBlocked(player, feature)) {
            throw new IllegalArgumentException("That waypoint feature is currently blocked.");
        }
        if (!death && existing == null) {
            long personalCount = waypoints.values().stream()
                    .filter(instance -> instance.personal && !instance.death).count();
            if (personalCount >= maxPersonalWaypoints) {
                throw new IllegalArgumentException("You can have at most " + maxPersonalWaypoints + " personal waypoints.");
            }
        }
        if (existing != null) hide(player, existing);
        String label = displayName == null || displayName.isBlank()
                ? automaticName(target) : displayName.trim();
        Instance instance = new Instance(normalizedId, label, WaypointTarget.at(target),
                renderer.nextEntityId(), true);
        instance.mode = mode;
        instance.style = style;
        instance.death = death || (existing != null && existing.death);
        waypoints.put(key, instance);
        savePersonal(player);
        refreshPlayer(player);
    }

    /**
     * Adds or updates a player-only projected marker. Used by guild features so they share the
     * same packet renderer, chunk-unload recovery, size and background behavior as /waypoint.
     */
    public void putMarker(Player player, String id, Location target, Component text) {
        putMarker(player, new Marker(id, target, text, WaypointMode.PROJECTED, WaypointStyle.DEFAULT));
    }

    void putMarker(Player player, Marker marker) {
        storeMarker(player, marker);
        refreshPlayer(player);
    }

    boolean removeSessionMarker(Player player, String id) {
        return removeByStorageKey(player, apiKey(id));
    }

    record Marker(String id, Location target, Component text, WaypointMode mode, WaypointStyle style) {}

    void replaceMarkers(Player player, String prefix, List<Marker> markers) {
        removeMarkers(player, prefix);
        for (Marker marker : markers) {
            storeMarker(player, marker);
        }
        if (!markers.isEmpty()) refreshPlayer(player);
    }

    private void storeMarker(Player player, Marker marker) {
        String id = marker.id();
        Location target = marker.target();
        String key = apiKey(id);
        Map<String, Instance> waypoints = sessions.computeIfAbsent(
                player.getUniqueId(), ignored -> new LinkedHashMap<>());
        Instance instance = waypoints.get(key);
        if (instance == null) {
            instance = new Instance(normalize(id), normalize(id), WaypointTarget.at(target),
                    renderer.nextEntityId(), false);
            waypoints.put(key, instance);
        } else {
            instance.target = WaypointTarget.at(target);
        }
        instance.mode = marker.mode();
        if (!instance.style.equals(marker.style())) instance.lastText = null;
        instance.style = marker.style();
        instance.customText = marker.text().color(TextColor.color(marker.style().textRgb()));
    }

    public void removeMarkers(Player player, String idPrefix) {
        Map<String, Instance> waypoints = sessions.get(player.getUniqueId());
        if (waypoints == null) return;
        String prefix = normalize(idPrefix);
        for (var entry : List.copyOf(waypoints.entrySet())) {
            if (!entry.getValue().personal && entry.getValue().id.startsWith(prefix)) {
                removeByStorageKey(player, entry.getKey());
            }
        }
    }

    public void removeMarkerEverywhere(String id) {
        String key = apiKey(id);
        for (Player player : Bukkit.getOnlinePlayers()) removeByStorageKey(player, key);
    }

    public boolean setMode(Player player, String id, WaypointMode mode) {
        Instance instance = get(player, id);
        if (instance == null || mode == null) return false;
        if (instance.personal && isFeatureBlocked(player, WaypointFeature.EDIT)) return false;
        instance.mode = mode;
        instance.lastPosition = null;
        if (instance.personal) savePersonal(player);
        refreshPlayer(player);
        return true;
    }

    boolean setEnabled(Player player, String id, boolean enabled) {
        Instance instance = get(player, id);
        if (instance == null || !instance.personal) return false;
        if (isFeatureBlocked(player, WaypointFeature.EDIT)) return false;
        if (instance.enabled == enabled) return true;
        instance.enabled = enabled;
        if (!enabled) hide(player, instance);
        savePersonal(player);
        if (enabled) refreshPlayer(player);
        return true;
    }

    public boolean setStyle(Player player, String id, WaypointStyle style) {
        Instance instance = get(player, id);
        if (instance == null || style == null) return false;
        if (instance.personal && isFeatureBlocked(player, WaypointFeature.EDIT)) return false;
        instance.style = style;
        if (instance.customText != null) {
            instance.customText = instance.customText.color(TextColor.color(style.textRgb()));
        }
        instance.lastText = null;
        if (instance.personal) savePersonal(player);
        refreshPlayer(player);
        return true;
    }

    public boolean remove(Player player, String id) {
        Map<String, Instance> waypoints = sessions.get(player.getUniqueId());
        if (waypoints == null) return false;
        String normalized = normalize(id);
        String key = waypoints.containsKey(personalKey(normalized))
                ? personalKey(normalized) : apiKey(normalized);
        if (waypoints.containsKey(personalKey(normalized)) && isFeatureBlocked(player, WaypointFeature.DELETE)) return false;
        Instance removed = waypoints.remove(key);
        if (removed == null) return false;
        hide(player, removed);
        if (removed.personal) savePersonal(player);
        if (waypoints.isEmpty()) sessions.remove(player.getUniqueId());
        return true;
    }

    public int clear(Player player) {
        if (isFeatureBlocked(player, WaypointFeature.DELETE)) return 0;
        Map<String, Instance> waypoints = sessions.get(player.getUniqueId());
        if (waypoints == null) return 0;
        List<String> personalKeys = waypoints.entrySet().stream()
                .filter(entry -> entry.getValue().personal)
                .map(Map.Entry::getKey).toList();
        for (String key : personalKeys) {
            Instance removed = waypoints.remove(key);
            hide(player, removed);
        }
        savePersonal(player);
        if (waypoints.isEmpty()) sessions.remove(player.getUniqueId());
        return personalKeys.size();
    }

    List<DeletionCandidate> deletionCandidates(Player player) {
        return sessions.getOrDefault(player.getUniqueId(), Map.of()).values().stream()
                .filter(instance -> instance.personal)
                .map(instance -> new DeletionCandidate(instance.id, instance.entityId, instance.displayName, instance.target))
                .toList();
    }

    int removeSelected(Player player, Collection<DeletionCandidate> selected) throws IOException {
        if (isFeatureBlocked(player, WaypointFeature.DELETE)) return 0;
        UUID playerId = player.getUniqueId();
        Map<String, Instance> waypoints = sessions.get(playerId);
        if (waypoints == null) return 0;

        Map<String, Instance> removing = new LinkedHashMap<>();
        for (DeletionCandidate candidate : selected) {
            Instance current = waypoints.get(personalKey(candidate.id()));
            if (current != null && current.entityId == candidate.entityId()) removing.put(candidate.id(), current);
        }
        if (removing.isEmpty()) return 0;

        PersonalWaypointStore.PlayerData snapshot = personalSnapshot(playerId);
        List<PersonalWaypointStore.Saved> remaining = snapshot.waypoints().stream()
                .filter(waypoint -> !removing.containsKey(waypoint.id())).toList();
        personalStore.save(playerId, new PersonalWaypointStore.PlayerData(remaining, snapshot.showDeathMarkers()));
        removing.forEach((id, instance) -> {
            waypoints.remove(personalKey(id));
            hide(player, instance);
        });
        if (waypoints.isEmpty()) sessions.remove(playerId);
        return removing.size();
    }

    public boolean contains(Player player, String id) {
        return get(player, id) != null;
    }

    public List<String> ids(Player player) {
        Map<String, Instance> waypoints = sessions.get(player.getUniqueId());
        return waypoints == null ? List.of() : waypoints.values().stream().map(instance -> instance.id).toList();
    }

    public List<String> personalIds(Player player) {
        Map<String, Instance> waypoints = sessions.get(player.getUniqueId());
        return waypoints == null ? List.of() : waypoints.values().stream()
                .filter(instance -> instance.personal).map(instance -> instance.id).toList();
    }

    public List<PersonalWaypointData> personalWaypoints(Player player) {
        return personalSnapshot(player.getUniqueId()).waypoints().stream()
                .map(saved -> new PersonalWaypointData(saved.id(), saved.name(),
                        new dev.busio.virtualwaypoints.api.WaypointPosition(
                                saved.world(), saved.x(), saved.y(), saved.z()),
                        saved.mode(), saved.style(), saved.enabled(), saved.death()))
                .toList();
    }

    public void replacePersonalWaypoints(Player player, List<PersonalWaypointData> transferred) {
        if (transferred == null || transferred.size() > maxPersonalWaypoints + DEATH_HISTORY_LIMIT) {
            throw new IllegalArgumentException("Invalid transferred waypoint list");
        }
        Map<String, Instance> waypoints = sessions.computeIfAbsent(
                player.getUniqueId(), ignored -> new LinkedHashMap<>());
        waypoints.entrySet().removeIf(entry -> {
            Instance instance = entry.getValue();
            if (!instance.personal) return false;
            hide(player, instance);
            return true;
        });
        for (PersonalWaypointData data : transferred) {
            if (data == null || data.id() == null || data.id().isBlank() || data.name() == null
                    || data.position() == null || data.mode() == null || data.style() == null) {
                throw new IllegalArgumentException("Invalid transferred waypoint");
            }
            var position = data.position();
            PersonalWaypointStore.Saved saved = new PersonalWaypointStore.Saved(data.id(), data.name(),
                        position.worldName(), position.x(), position.y(), position.z(),
                    data.mode(), data.style(), data.enabled(), data.death());
            waypoints.put(personalKey(data.id()), fromSaved(saved, true));
        }
        savePersonal(player);
        refreshPlayer(player);
    }

    public void setPersonalWaypointsVisible(Player player, boolean visible) {
        UUID playerId = player.getUniqueId();
        if (visible) hiddenPersonalWaypoints.remove(playerId);
        else {
            hiddenPersonalWaypoints.add(playerId);
            sessions.getOrDefault(playerId, Map.of()).values().stream()
                    .filter(instance -> instance.personal).forEach(instance -> hide(player, instance));
            loadedWaypoints.getOrDefault(playerId, List.of()).forEach(instance -> hide(player, instance));
        }
        refreshPlayer(player);
    }

    PersonalWaypointView personalWaypoint(Player player, String id) {
        Map<String, Instance> waypoints = sessions.get(player.getUniqueId());
        if (waypoints == null) return null;
        Instance instance = waypoints.get(personalKey(normalize(id)));
        if (instance == null || !instance.personal) return null;
        org.bukkit.World world = Bukkit.getWorld(instance.target.world());
        if (world == null) return null;
        return new PersonalWaypointView(instance.id, instance.displayName,
                instance.target.in(world), instance.mode, instance.style, instance.enabled, instance.death);
    }

    public void setFeatureBlocked(Player player, WaypointFeature feature, boolean blocked) {
        UUID id = player.getUniqueId();
        if (blocked) {
            featureBlocks.computeIfAbsent(id, ignored -> EnumSet.noneOf(WaypointFeature.class)).add(feature);
        } else {
            EnumSet<WaypointFeature> features = featureBlocks.get(id);
            if (features != null && features.remove(feature) && features.isEmpty()) featureBlocks.remove(id);
        }
        if (feature == WaypointFeature.LOAD && blocked) showOwnWaypoints(player);
        if (feature == WaypointFeature.DEATH_MARKERS) refreshPlayer(player);
    }

    public boolean isFeatureBlocked(Player player, WaypointFeature feature) {
        EnumSet<WaypointFeature> features = featureBlocks.get(player.getUniqueId());
        return serverFeatureBlocks.contains(feature) || (features != null && features.contains(feature));
    }

    boolean allowFeature(Player player, WaypointFeature feature) {
        if (!isFeatureBlocked(player, feature)) return true;
        player.sendMessage(Component.text("That waypoint feature is currently blocked.", NamedTextColor.RED));
        return false;
    }

    boolean deathMarkersVisible(Player player) {
        return !hiddenDeathMarkers.contains(player.getUniqueId())
                && !isFeatureBlocked(player, WaypointFeature.DEATH_MARKERS);
    }

    void toggleDeathMarkers(Player player) {
        if (!allowFeature(player, WaypointFeature.DEATH_MARKERS)) return;
        UUID id = player.getUniqueId();
        if (!hiddenDeathMarkers.remove(id)) hiddenDeathMarkers.add(id);
        savePersonal(player);
        refreshPlayer(player);
    }

    List<WaypointTarget> deathHistory(Player player) {
        return deathEntries(sessions.getOrDefault(player.getUniqueId(), Map.of())).reversed().stream()
                .map(instance -> instance.target).toList();
    }

    private static List<Instance> deathEntries(Map<String, Instance> waypoints) {
        return waypoints.values().stream().filter(instance -> instance.death).toList();
    }

    public double projectionDistance() {
        return projectionDistance;
    }

    private int projectionLimit(Player player) {
        return WaypointProjection.limit(player.getWorld().getViewDistance(), player.getViewDistance(),
                player.getSendViewDistance(), player.getClientViewDistance());
    }

    double projectionDistance(Player player) {
        return Math.min(projectionDistance, projectionLimit(player));
    }

    void cycleProjectionDistance(Player player) {
        projectionDistance(WaypointProjection.nextDistance(projectionDistance, projectionLimit(player)));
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

    private static String normalize(String id) {
        return id.toLowerCase(Locale.ROOT);
    }

    private void scheduleUpdates() {
        if (updateTask != null) updateTask.cancel();
        updateTask = Bukkit.getScheduler().runTaskTimer(plugin, this::refreshOnlinePlayers, updateTicks, updateTicks);
    }

    private void refreshOnlinePlayers() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            refreshPlayer(player);
        }
    }

    private void refresh(Player player, Instance instance, Location renderAt) {
        if (!instance.enabled || (instance.death && (!deathMarkersVisible(player) || player.isDead()))) {
            hide(player, instance);
            return;
        }
        if (!player.isOnline() || !instance.target.world().equalsIgnoreCase(player.getWorld().getName())) {
            hide(player, instance);
            return;
        }
        Location target = instance.target.in(player.getWorld());
        if (renderAt == null) {
            hide(player, instance);
            return;
        }

        double actualDistance = WaypointProjection.distance(player.getEyeLocation(), target);
        boolean focused = WaypointProjection.focused(player.getEyeLocation(), target, FOCUS_ANGLE_DEGREES);
        Component text = instance.customText != null
                ? instance.customText
                : component(instance.displayName, actualDistance, focused, instance.style);
        float scale = WaypointProjection.screenScale(
                WaypointProjection.distance(player.getEyeLocation(), renderAt));

        if (!instance.visible) {
            renderer.spawn(player, instance.entityId, renderAt, text,
                    scale, INTERPOLATION_DURATION, teleportDuration, instance.style.backgroundArgb());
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
                    INTERPOLATION_DURATION, teleportDuration, instance.style.backgroundArgb());
            instance.lastText = text;
            instance.lastScale = scale;
            instance.lastTeleportDuration = teleportDuration;
        }
    }

    private static Component component(String id, double distance, boolean focused, WaypointStyle style) {
        TextColor color = TextColor.color(style.textRgb());
        Component marker = Component.text("◆", focused ? NamedTextColor.GOLD : color);
        Component label = Component.text(" " + id, color);
        Component range = Component.text("  [" + Math.round(distance) + "]", color);
        return marker.append(label).append(range);
    }

    private static String automaticName(Location target) {
        return "Waypoint " + target.getBlockX() + ", " + target.getBlockY() + ", " + target.getBlockZ();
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
        Collection<Instance> waypoints = activeWaypoints(player.getUniqueId());
        if (waypoints.isEmpty()) return;
        Map<Instance, Location> positions = renderLocations(player, waypoints);
        waypoints.forEach(instance -> refresh(player, instance, positions.get(instance)));
    }

    private Collection<Instance> activeWaypoints(UUID playerId) {
        Map<String, Instance> own = sessions.getOrDefault(playerId, Map.of());
        List<Instance> loaded = loadedWaypoints.get(playerId);
        if (loaded == null) return own.values().stream()
                .filter(instance -> !instance.personal || !hiddenPersonalWaypoints.contains(playerId)).toList();

        List<Instance> active = new ArrayList<>();
        if (!hiddenPersonalWaypoints.contains(playerId)) active.addAll(loaded);
        own.values().stream().filter(instance -> !instance.personal).forEach(active::add);
        return active;
    }

    private Map<Instance, Location> renderLocations(Player player, Iterable<Instance> waypoints) {
        Map<Instance, Location> positions = new HashMap<>();
        Location eye = player.getEyeLocation();
        double range = projectionDistance(player);
        List<Instance> ordered = new ArrayList<>();
        waypoints.forEach(ordered::add);
        ordered.sort(Comparator.comparing((Instance instance) -> instance.id)
                .thenComparingInt(instance -> instance.entityId));
        for (Instance instance : ordered) {
            if (!instance.enabled) continue;
            if (!instance.target.world().equalsIgnoreCase(player.getWorld().getName())) continue;
            Location target = instance.target.in(player.getWorld());
            if (instance.mode == WaypointMode.WORLD) {
                positions.put(instance, target);
            } else {
                // Keep each marker on its true bearing. Screen-plane spacing made nearby markers
                // drift sideways as the viewer turned and moved; overlap is preferable to drift.
                positions.put(instance, WaypointProjection.project(eye, target, range, player::isChunkSent));
            }
        }
        return positions;
    }

    private void restoreAfterChunkUnload(UUID playerId, int unloadedChunkX, int unloadedChunkZ) {
        Player player = Bukkit.getPlayer(playerId);
        if (player == null || !player.isOnline()) return;
        boolean invalidated = false;
        for (Instance instance : activeWaypoints(playerId)) {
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
            invalidated = true;
        }
        if (invalidated) refreshPlayer(player);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        loadPersonal(event.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID playerId = event.getPlayer().getUniqueId();
        loadedWaypoints.remove(playerId);
        hiddenDeathMarkers.remove(playerId);
        hiddenPersonalWaypoints.remove(playerId);
        featureBlocks.remove(playerId);
        sessions.remove(playerId);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        if (!player.hasPermission("virtualwaypoints.use")) return;

        Location deathLocation = player.getLocation();
        Map<String, Instance> waypoints = sessions.computeIfAbsent(player.getUniqueId(), ignored -> new LinkedHashMap<>());
        List<Instance> history = deathEntries(waypoints);
        if (!history.isEmpty()) history.getLast().enabled = false;
        for (int i = 0; i <= history.size() - DEATH_HISTORY_LIMIT; i++) {
            Instance oldest = history.get(i);
            waypoints.remove(personalKey(oldest.id));
            hide(player, oldest);
        }
        String id = "death-" + UUID.randomUUID();
        String name = "Death " + deathLocation.getBlockX() + ", " + deathLocation.getBlockY()
                + ", " + deathLocation.getBlockZ();
        createPersonal(player, id, name, deathLocation, WaypointMode.PROJECTED, DEATH_STYLE, true);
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
        for (Player player : Bukkit.getOnlinePlayers()) {
            activeWaypoints(player.getUniqueId()).forEach(instance -> hide(player, instance));
        }
        loadedWaypoints.clear();
        hiddenDeathMarkers.clear();
        featureBlocks.clear();
        sessions.clear();
    }

    void loadOnlinePlayers() {
        for (Player player : Bukkit.getOnlinePlayers()) loadPersonal(player);
    }

    int loadWaypoints(Player viewer, OfflinePlayer owner) throws IOException {
        if (isFeatureBlocked(viewer, WaypointFeature.LOAD)) {
            throw new SecurityException("Loading other players' waypoints is blocked.");
        }
        UUID ownerId = owner.getUniqueId();
        PersonalWaypointStore.PlayerData data = owner.isOnline()
                ? personalSnapshot(ownerId) : personalStore.load(ownerId);
        List<PersonalWaypointStore.Saved> saved = data.waypoints().stream()
                .filter(waypoint -> !waypoint.death() || data.showDeathMarkers()).toList();
        if (saved.isEmpty()) return 0;

        // These instances belong only to the viewer's render session. They never enter personal storage.
        List<Instance> loaded = saved.stream().map(waypoint -> fromSaved(waypoint, false)).toList();
        UUID viewerId = viewer.getUniqueId();
        List<Instance> previous = loadedWaypoints.put(viewerId, loaded);
        if (previous != null) {
            previous.forEach(instance -> hide(viewer, instance));
        } else {
            sessions.getOrDefault(viewerId, Map.of()).values().stream()
                    .filter(instance -> instance.personal).forEach(instance -> hide(viewer, instance));
        }
        refreshPlayer(viewer);
        return loaded.size();
    }

    void showOwnWaypoints(Player viewer) {
        List<Instance> loaded = loadedWaypoints.remove(viewer.getUniqueId());
        if (loaded == null) return;
        loaded.forEach(instance -> hide(viewer, instance));
        refreshPlayer(viewer);
    }

    private void loadPersonal(Player player) {
        Map<String, Instance> waypoints = sessions.computeIfAbsent(
                player.getUniqueId(), ignored -> new LinkedHashMap<>());
        try {
            PersonalWaypointStore.PlayerData data = personalStore.load(player.getUniqueId());
            if (!data.showDeathMarkers()) hiddenDeathMarkers.add(player.getUniqueId());
            for (PersonalWaypointStore.Saved saved : data.waypoints()) {
                if (waypoints.containsKey(personalKey(saved.id()))) continue;
                Instance instance = fromSaved(saved, true);
                waypoints.put(personalKey(instance.id), instance);
            }
            refreshPlayer(player);
        } catch (java.io.IOException exception) {
            plugin.getLogger().log(java.util.logging.Level.SEVERE,
                    "Could not load personal waypoints for " + player.getUniqueId(), exception);
        }
    }

    private Instance fromSaved(PersonalWaypointStore.Saved saved, boolean personal) {
        Instance instance = new Instance(saved.id(), saved.name(),
                new WaypointTarget(saved.world(), saved.x(), saved.y(), saved.z()),
                renderer.nextEntityId(), personal);
        instance.mode = saved.mode();
        instance.style = saved.style();
        instance.enabled = saved.enabled();
        instance.death = saved.death();
        return instance;
    }

    private PersonalWaypointStore.PlayerData personalSnapshot(UUID playerId) {
        List<PersonalWaypointStore.Saved> saved = sessions.getOrDefault(playerId, Map.of()).values().stream()
                .filter(instance -> instance.personal)
                .map(instance -> new PersonalWaypointStore.Saved(instance.id, instance.displayName,
                        instance.target.world(), instance.target.x(), instance.target.y(), instance.target.z(),
                        instance.mode, instance.style, instance.enabled, instance.death))
                .toList();
        return new PersonalWaypointStore.PlayerData(saved, !hiddenDeathMarkers.contains(playerId));
    }

    private void savePersonal(Player player) {
        try {
            personalStore.save(player.getUniqueId(), personalSnapshot(player.getUniqueId()));
        } catch (java.io.IOException exception) {
            plugin.getLogger().log(java.util.logging.Level.SEVERE,
                    "Could not save personal waypoints for " + player.getUniqueId(), exception);
        }
    }

    private boolean removeByStorageKey(Player player, String storageKey) {
        Map<String, Instance> waypoints = sessions.get(player.getUniqueId());
        if (waypoints == null) return false;
        Instance removed = waypoints.remove(storageKey);
        if (removed == null) return false;
        hide(player, removed);
        if (removed.personal) savePersonal(player);
        if (waypoints.isEmpty()) sessions.remove(player.getUniqueId());
        return true;
    }

    private Instance get(Player player, String id) {
        Map<String, Instance> waypoints = sessions.get(player.getUniqueId());
        if (waypoints == null) return null;
        String normalized = normalize(id);
        Instance personal = waypoints.get(personalKey(normalized));
        return personal != null ? personal : waypoints.get(apiKey(normalized));
    }

    private static String personalKey(String id) {
        return "personal:" + id;
    }

    private static String apiKey(String id) {
        return "api:" + normalize(id);
    }
}

