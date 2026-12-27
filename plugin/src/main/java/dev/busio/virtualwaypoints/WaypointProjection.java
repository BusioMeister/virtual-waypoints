package dev.busio.virtualwaypoints;

import org.bukkit.Location;
import org.bukkit.util.Vector;

import java.util.function.LongPredicate;

final class WaypointProjection {
    private WaypointProjection() {}

    // Keep two chunks of headroom for movement and the edge of the client's chunk cache.
    static int limit(int worldView, int playerView, int sendView, int clientView) {
        int chunks = worldView;
        if (playerView > 0) chunks = Math.min(chunks, playerView);
        if (sendView > 0) chunks = Math.min(chunks, sendView);
        if (clientView > 0) chunks = Math.min(chunks, clientView);
        return Math.clamp(chunks - 2, 1, 16) * 16;
    }

    static int nextDistance(double current, int limit) {
        return current >= limit ? 1 : Math.min(limit, ((int) current / 16 + 1) * 16);
    }

    static Location project(Location viewer, Location target, double maximumDistance, LongPredicate sent) {
        if (viewer.getWorld() == null || viewer.getWorld() != target.getWorld()) return null;
        Vector projected = projectSent(viewer.toVector(), target.toVector(), maximumDistance, sent);
        if (projected == null) return null;
        return new Location(viewer.getWorld(), projected.getX(), projected.getY(), projected.getZ(),
                target.getYaw(), target.getPitch());
    }

    static Vector projectSent(Vector viewer, Vector target, double maximumDistance, LongPredicate sent) {
        // After a teleport or a view-distance change even nearby chunks may still be in transit.
        // Walk back along the same bearing without loading chunks on the server.
        double range = maximumDistance;
        while (true) {
            Vector projected = project(viewer, target, range);
            if (sent.test(org.bukkit.Chunk.getChunkKey(projected.getBlockX() >> 4, projected.getBlockZ() >> 4))) {
                return projected;
            }
            if (range <= 1) return null;
            range = Math.max(1, Math.min(range, projected.distance(viewer)) / 2);
        }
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

