package dev.busio.virtualwaypoints;

import org.bukkit.Location;

record WaypointTarget(String world, double x, double y, double z) {
    WaypointTarget {
        if (world == null || world.isBlank() || !Double.isFinite(x) || !Double.isFinite(y)
                || !Double.isFinite(z)) {
            throw new IllegalArgumentException("Invalid waypoint target");
        }
    }

    static WaypointTarget at(Location location) {
        return new WaypointTarget(location.getWorld().getName(), location.getX(), location.getY(), location.getZ());
    }

    Location in(org.bukkit.World targetWorld) {
        return new Location(targetWorld, x, y, z);
    }
}

