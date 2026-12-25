package dev.busio.virtualwaypoints;

import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public final class VirtualWaypointsPlugin extends JavaPlugin {
    private WaypointService waypointService;

    @Override
    public void onEnable() {
        if (!getServer().getPluginManager().isPluginEnabled("packetevents")) {
            getLogger().severe("PacketEvents is required. Install PacketEvents 2.14.0 or newer.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        waypointService = new WaypointService(this);
        getServer().getPluginManager().registerEvents(waypointService, this);
        WaypointCommand executor = new WaypointCommand(waypointService);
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
        if (waypointService != null) waypointService.close();
    }
}
