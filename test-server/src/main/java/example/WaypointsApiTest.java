package example;

import dev.busio.virtualwaypoints.api.*;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;
import java.util.UUID;

public final class WaypointsApiTest extends JavaPlugin {
    private final Markers markers = new Markers();

    @Override
    public void onEnable() {
        VirtualWaypointsApi.get().register(getName(), markers);
        var spawn = getServer().getWorlds().getFirst().getSpawnLocation();
        markers.start(new WaypointPosition(spawn.getWorld().getName(),
                spawn.getX() + 40, spawn.getY() + 3, spawn.getZ()));
        getCommand("wptest").setExecutor((sender, command, label, args) -> {
            if (!(sender instanceof Player player) || args.length != 1) return false;
            var id = player.getUniqueId();
            var pos = player.getLocation();
            var target = new WaypointPosition(player.getWorld().getName(),
                    pos.getX(), pos.getY() + 3, pos.getZ() + 20);
            switch (args[0]) {
                case "add" -> markers.show(id, target, WaypointMode.PROJECTED);
                case "move" -> markers.show(id, new WaypointPosition(target.worldName(),
                        target.x() - 40, target.y(), target.z()), WaypointMode.PROJECTED);
                case "world" -> markers.show(id, target, WaypointMode.WORLD);
                case "remove" -> {
                    player.sendMessage(markers.remove(id) ? "Removed" : "Already absent");
                    return true;
                }
                case "refresh" -> markers.waypoints.refreshMarkers(id);
                case "check" -> {
                    player.sendMessage(markers.check(id, target) ? "API check PASS" : "API check FAIL");
                    return true;
                }
                default -> { return false; }
            }
            player.sendMessage("Waypoint test: " + args[0]);
            return true;
        });
        getLogger().info("API injection and automatic marker registration OK");
    }

    private static final class Markers {
        @InjectWaypoints
        private PluginWaypoints waypoints;

        void start(WaypointPosition spawn) {
            waypoints.registerMarkers(id -> List.of(new SessionMarker("camp", spawn, "Automatic camp")));
        }

        void show(UUID player, WaypointPosition target, WaypointMode mode) {
            var style = WaypointStyle.of(mode == WaypointMode.WORLD ? 0xFFAA22 : 0x44FFCC, 0xBE182030);
            waypoints.add(player, new SessionMarker("camp", target, "Dynamic " + mode, mode, style));
        }

        boolean remove(UUID player) {
            return waypoints.remove(player, "camp");
        }

        boolean check(UUID player, WaypointPosition target) {
            waypoints.add(player, new SessionMarker("probe", target, "Probe"));
            try {
                waypoints.add(player, new SessionMarker("probe", target, "Updated"));
                waypoints.refreshMarkers(player);
                return waypoints.remove(player, "probe") && !waypoints.remove(player, "probe");
            } finally {
                waypoints.remove(player, "probe");
            }
        }
    }
}
