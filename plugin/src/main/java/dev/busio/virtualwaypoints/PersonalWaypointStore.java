package dev.busio.virtualwaypoints;

import dev.busio.virtualwaypoints.api.WaypointMode;
import dev.busio.virtualwaypoints.api.WaypointStyle;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.Base64;

final class PersonalWaypointStore {
    record PlayerData(List<Saved> waypoints, boolean showDeathMarkers) {}

    record Saved(String id, String name, String world, double x, double y, double z,
                 WaypointMode mode, WaypointStyle style, boolean enabled, boolean death) {
        Saved(String id, String name, String world, double x, double y, double z,
              WaypointMode mode, WaypointStyle style, boolean enabled) {
            this(id, name, world, x, y, z, mode, style, enabled, false);
        }

        Saved(String id, String name, String world, double x, double y, double z,
              WaypointMode mode, WaypointStyle style) {
            this(id, name, world, x, y, z, mode, style, true);
        }
    }

    private final Path directory;

    PersonalWaypointStore(Path dataDirectory) {
        this.directory = dataDirectory.resolve("players");
    }

    PlayerData load(UUID playerId) throws IOException {
        Path file = file(playerId);
        if (!Files.exists(file)) return new PlayerData(List.of(), true);
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file.toFile());
        ConfigurationSection section = yaml.getConfigurationSection("waypoints");
        boolean showDeathMarkers = yaml.getBoolean("show-death-markers", true);
        if (section == null) return new PlayerData(List.of(), showDeathMarkers);
        List<Saved> saved = new ArrayList<>();
        for (String storageKey : section.getKeys(false)) {
            ConfigurationSection entry = section.getConfigurationSection(storageKey);
            if (entry == null) continue;
            try {
                String id = entry.getString("id", "");
                if (id.isBlank()) continue;
                String world = entry.getString("world", "");
                String modeName = entry.getString("mode", "projected");
                String name = entry.getString("name", id);
                double x = entry.getDouble("x", Double.NaN);
                double y = entry.getDouble("y", Double.NaN);
                double z = entry.getDouble("z", Double.NaN);
                if (world == null || modeName == null || name == null) continue;
                WaypointMode mode = WaypointMode.parse(modeName);
                WaypointStyle style = new WaypointStyle(
                        entry.getInt("text-rgb", WaypointStyle.DEFAULT.textRgb()),
                        entry.getInt("background-argb", WaypointStyle.DEFAULT.backgroundArgb()));
                if (world.isBlank() || !Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) continue;
                saved.add(new Saved(id, name, world, x, y, z, mode, style,
                        entry.getBoolean("enabled", true), entry.getBoolean("death")));
            } catch (IllegalArgumentException ignored) {
                // Skip only the malformed waypoint; the rest of the player's file remains usable.
            }
        }
        return new PlayerData(List.copyOf(saved), showDeathMarkers);
    }

    void save(UUID playerId, PlayerData data) throws IOException {
        Files.createDirectories(directory);
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("show-death-markers", data.showDeathMarkers());
        for (Saved waypoint : data.waypoints()) {
            String storageKey = Base64.getUrlEncoder().withoutPadding()
                    .encodeToString(waypoint.id().getBytes(java.nio.charset.StandardCharsets.UTF_8));
            String path = "waypoints." + storageKey;
            yaml.set(path + ".id", waypoint.id());
            yaml.set(path + ".name", waypoint.name());
            yaml.set(path + ".world", waypoint.world());
            yaml.set(path + ".x", waypoint.x());
            yaml.set(path + ".y", waypoint.y());
            yaml.set(path + ".z", waypoint.z());
            yaml.set(path + ".mode", waypoint.mode().name().toLowerCase(java.util.Locale.ROOT));
            yaml.set(path + ".enabled", waypoint.enabled());
            if (waypoint.death()) yaml.set(path + ".death", true);
            yaml.set(path + ".text-rgb", waypoint.style().textRgb());
            yaml.set(path + ".background-argb", waypoint.style().backgroundArgb());
        }
        yaml.save(file(playerId).toFile());
    }

    private Path file(UUID playerId) {
        return directory.resolve(playerId + ".yml");
    }
}
