package dev.busio.virtualwaypoints;

import dev.busio.virtualwaypoints.api.VirtualWaypointsApi;
import com.github.retrooper.packetevents.PacketEvents;
import de.flyingfinger.glyphwork.GlyphworkPlugin;
import io.github.retrooper.packetevents.factory.spigot.SpigotPacketEventsBuilder;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.ServicePriority;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

public final class VirtualWaypointsPlugin extends GlyphworkPlugin {
    private static final List<String> GLYPHWORK_CONFIG_KEYS = List.of(
            "config-version", "language", "fallback-language", "theme", "pack", "pack-server",
            "plain-dialog", "click-sound", "icons", "date-format", "dialog-warning", "players",
            "feeds", "heads", "fonts", "web");
    private static final List<String> GLYPHWORK_DATA_DIRS = List.of(
            "cache", "fonts", "images", "lang", "menus", "pack", "themes");

    private WaypointService waypointService;
    private ResourcePackManager resourcePackManager;

    @Override
    public void onLoad() {
        PacketEvents.setAPI(SpigotPacketEventsBuilder.build(this));
        PacketEvents.getAPI().getSettings().checkForUpdates(false).bStats(false);
        PacketEvents.getAPI().load();
    }

    @Override
    public void onEnable() {
        PacketEvents.getAPI().init();
        saveDefaultConfig();
        migrateGlyphworkData();
        super.onEnable();
        if (!isEnabled()) return;
        if (getServer().getPluginManager().getPlugin("Glyphwork") != null
                || getServer().getPluginManager().getPlugin("packetevents") != null) {
            getLogger().warning("This build includes Glyphwork and PacketEvents. Remove their separate plugin JARs.");
        }

        waypointService = new WaypointService(this);
        try {
            resourcePackManager = new ResourcePackManager(this);
        } catch (IllegalArgumentException exception) {
            getLogger().severe(exception.getMessage());
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        getServer().getServicesManager().register(
                VirtualWaypointsApi.class, waypointService, this, ServicePriority.Normal);
        getServer().getPluginManager().registerEvents(waypointService, this);
        getServer().getPluginManager().registerEvents(resourcePackManager, this);
        WaypointDialogs dialogs = new WaypointDialogs(this, waypointService);
        waypointService.loadOnlinePlayers();
        resourcePackManager.sendToOnlinePlayers();
        WaypointCommand executor = new WaypointCommand(waypointService, dialogs);
        PluginCommand command = getCommand("waypoint");
        if (command == null) {
            throw new IllegalStateException("The waypoint command is missing from plugin.yml");
        }
        command.setExecutor(executor);
        command.setTabCompleter(executor);
        getLogger().info("Virtual Waypoints enabled.");
    }

    @Override
    public void onDisable() {
        if (waypointService != null) {
            getServer().getServicesManager().unregister(VirtualWaypointsApi.class, waypointService);
            waypointService.close();
        }
        super.onDisable();
        if (PacketEvents.getAPI() != null && !PacketEvents.getAPI().isTerminated()) {
            PacketEvents.getAPI().terminate();
        }
    }

    /**
     * Keeps data from the formerly separate Glyphwork plugin when upgrading to the all-in-one JAR.
     * Existing VirtualWaypoints settings always win; only Glyphwork's own keys are imported.
     */
    private void migrateGlyphworkData() {
        Path oldFolder = getDataFolder().toPath().getParent().resolve("Glyphwork");
        if (!Files.isDirectory(oldFolder)) return;
        Path marker = getDataFolder().toPath().resolve(".glyphwork-data-migrated");
        if (Files.exists(marker)) return;
        boolean complete = true;

        for (String directory : GLYPHWORK_DATA_DIRS) {
            Path source = oldFolder.resolve(directory);
            if (!Files.isDirectory(source)) continue;
            try (Stream<Path> paths = Files.walk(source)) {
                for (Path path : paths.toList()) {
                    Path destination = getDataFolder().toPath().resolve(directory).resolve(source.relativize(path));
                    if (Files.isDirectory(path)) {
                        Files.createDirectories(destination);
                    } else if (Files.notExists(destination)) {
                        Files.createDirectories(destination.getParent());
                        Files.copy(path, destination);
                    }
                }
            } catch (IOException exception) {
                complete = false;
                getLogger().warning("Could not migrate Glyphwork data from " + source + ": "
                        + exception.getMessage());
            }
        }

        Path oldConfigPath = oldFolder.resolve("config.yml");
        Path newConfigPath = getDataFolder().toPath().resolve("config.yml");
        if (!Files.isRegularFile(oldConfigPath) || !Files.isRegularFile(newConfigPath)) return;
        YamlConfiguration oldConfig = YamlConfiguration.loadConfiguration(oldConfigPath.toFile());
        YamlConfiguration newConfig = YamlConfiguration.loadConfiguration(newConfigPath.toFile());
        boolean changed = false;
        for (String key : GLYPHWORK_CONFIG_KEYS) {
            if (!oldConfig.contains(key)) continue;
            newConfig.set(key, oldConfig.get(key));
            changed = true;
        }
        if (changed) {
            try {
                newConfig.save(newConfigPath.toFile());
                getLogger().info("Imported existing Glyphwork settings into the standalone VirtualWaypoints config.");
            } catch (IOException exception) {
                complete = false;
                getLogger().warning("Could not migrate Glyphwork config.yml: " + exception.getMessage());
            }
        }
        if (complete) {
            try {
                Files.writeString(marker, "Glyphwork data migrated to VirtualWaypoints.\n");
            } catch (IOException exception) {
                getLogger().warning("Could not write Glyphwork migration marker: " + exception.getMessage());
            }
        }
    }
}
