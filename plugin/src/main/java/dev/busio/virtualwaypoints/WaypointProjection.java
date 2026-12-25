package dev.busio.virtualwaypoints;

import org.bukkit.Location;
import org.bukkit.util.Vector;

final class WaypointProjection {
    private WaypointProjection() {}

    static Location project(Location viewer, Location target, double maximumDistance) {
        if (viewer.getWorld() == null || viewer.getWorld() != target.getWorld()) return null;
        Vector projected = project(viewer.toVector(), target.toVector(), maximumDistance);
        return new Location(viewer.getWorld(), projected.getX(), projected.getY(), projected.getZ(),
                target.getYaw(), target.getPitch());
    }

    static Vector project(Vector viewer, Vector target, double maximumDistance) {
        Vector direction = target.clone().subtract(viewer);
        double distance = direction.length();
        if (distance <= maximumDistance || distance < 1.0e-9) return target.clone();
        return viewer.clone().add(direction.multiply(maximumDistance / distance));
    }

    static double distance(Location viewer, Location target) {
        if (viewer.getWorld() == null || viewer.getWorld() != target.getWorld()) return Double.POSITIVE_INFINITY;
        return Math.sqrt(viewer.distanceSquared(target));
    }

    static boolean focused(Location eye, Location target, double maximumAngleDegrees) {
        if (eye.getWorld() == null || eye.getWorld() != target.getWorld()) return false;
        Vector toTarget = target.toVector().subtract(eye.toVector());
        if (toTarget.lengthSquared() < 1.0e-8) return true;
        double dot = eye.getDirection().normalize().dot(toTarget.normalize());
        return dot >= Math.cos(Math.toRadians(maximumAngleDegrees));
    }

    static float screenScale(double distance) {
        if (!Double.isFinite(distance)) return 1.5f;
        // Keep the marker legible at normal viewing ranges, then stop growing so it
        // remains a stable HUD-like cue instead of becoming enormous in WORLD mode.
        return (float) Math.clamp(distance * 0.1875, 1.0, 10.0);
    }
}

