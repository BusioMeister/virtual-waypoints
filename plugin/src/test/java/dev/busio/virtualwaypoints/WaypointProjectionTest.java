package dev.busio.virtualwaypoints;

import org.bukkit.util.Vector;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WaypointProjectionTest {
    @Test
    void largeSettingKeepsDisplayInsideFiveChunkViewAcrossThe95BlockBoundary() {
        int limit = WaypointProjection.limit(5, 5, 6, 17);
        assertEquals(48, limit);
        Vector target = new Vector(-157, 69, 318);
        for (int configured : new int[]{16, 48, 96, 208, 256}) {
            for (int distance : new int[]{34, 94, 95, 96, 97, 208, 1000}) {
                Vector viewer = target.clone().subtract(new Vector(distance, 0, 0));
                Vector position = WaypointProjection.projectSent(viewer, target, Math.min(configured, limit),
                        key -> Math.abs((int) key - (viewer.getBlockX() >> 4)) <= 5);
                assertEquals(Math.min(distance, Math.min(48, configured)), position.distance(viewer), 1e-8);
                assertEquals(distance, target.distance(viewer), 1e-8);
            }
        }
    }

    @Test
    void settingsCycleStaysWithinViewerLimitEvenAfterApiOverride() {
        assertEquals(16, WaypointProjection.limit(5, -1, -1, 2));
        assertEquals(32, WaypointProjection.limit(12, 10, 4, 17));
        assertEquals(48, WaypointProjection.limit(12, 5, -1, 17));
        assertEquals(256, WaypointProjection.limit(32, 32, 32, 32));
        double setting = 208;
        for (int expected : new int[]{1, 16, 32, 48, 1, 16}) {
            setting = WaypointProjection.nextDistance(setting, 48);
            assertEquals(expected, setting);
        }
    }

    @Test
    void fallsBackAlongBearingUntilChunksArriveWithoutLoadingTargetChunk() {
        Vector viewer = new Vector(-1, 70, -1);
        Vector target = new Vector(-301, 70, -401);
        long ownChunk = org.bukkit.Chunk.getChunkKey(-1, -1);
        Vector fallback = WaypointProjection.projectSent(viewer, target, 48, key -> key == ownChunk);
        assertEquals(12, fallback.distance(viewer), 1e-8);
        assertEquals(1, fallback.clone().subtract(viewer).normalize()
                .dot(target.clone().subtract(viewer).normalize()), 1e-8);
        assertNull(WaypointProjection.projectSent(viewer, target, 48, key -> false));
        assertEquals(48, WaypointProjection.projectSent(viewer, target, 48, key -> true)
                .distance(viewer), 1e-8);
    }

    @Test
    void projectedTargetStaysOnTheTrueBearingAndWithinConfiguredDistance() {
        Vector viewer = new Vector(2, 70, -5);
        Vector target = new Vector(1002, 170, 995);

        Vector projected = WaypointProjection.project(viewer, target, 24);
        Vector actualDirection = target.clone().subtract(viewer).normalize();
        Vector projectedDirection = projected.clone().subtract(viewer).normalize();

        assertEquals(24.0, projected.distance(viewer), 1.0e-9);
        assertEquals(1.0, actualDirection.dot(projectedDirection), 1.0e-9);
    }

    @Test
    void nearbyTargetIsNotPushedAwayFromItsRealLocation() {
        Vector viewer = new Vector(0, 64, 0);
        Vector target = new Vector(3, 66, 4);

        assertEquals(target, WaypointProjection.project(viewer, target, 24));
    }

    @Test
    void visualScaleGrowsUntilLongRangeCapThenStaysReadableAndStable() {
        assertEquals(1.0f, WaypointProjection.screenScale(5));
        assertEquals(3.75f, WaypointProjection.screenScale(20));
        assertEquals(9.375f, WaypointProjection.screenScale(50));
        assertEquals(10.0f, WaypointProjection.screenScale(64));
        assertEquals(10.0f, WaypointProjection.screenScale(96));
        assertEquals(10.0f, WaypointProjection.screenScale(128));
        assertEquals(10.0f, WaypointProjection.screenScale(480));
        assertTrue(WaypointProjection.screenScale(20) > WaypointProjection.screenScale(5));
    }

    @Test
    void longRangeProjectionPreservesBearingAt64To128Blocks() {
        Vector viewer = new Vector(-20, 72, 11);
        Vector target = new Vector(300, 137, 411);

        for (double range : new double[]{64, 96, 128}) {
            Vector projected = WaypointProjection.project(viewer, target, range);
            Vector actualDirection = target.clone().subtract(viewer).normalize();
            Vector projectedDirection = projected.clone().subtract(viewer).normalize();

            assertEquals(range, projected.distance(viewer), 1.0e-8);
            assertEquals(1.0, actualDirection.dot(projectedDirection), 1.0e-9);
        }
    }

    @Test
    void nearbyProjectedWaypointsKeepTheirOwnTrueBearingsWithoutScreenPush() {
        Vector viewer = new Vector(0, 0, 0);
        Vector first = new Vector(1, 0, 32);
        Vector second = new Vector(1.1, 0, 32);

        Vector projectedFirst = WaypointProjection.project(viewer, first, 24);
        Vector projectedSecond = WaypointProjection.project(viewer, second, 24);

        assertEquals(first.clone().normalize().dot(projectedFirst.clone().normalize()), 1.0, 1.0e-9);
        assertEquals(second.clone().normalize().dot(projectedSecond.clone().normalize()), 1.0, 1.0e-9);
        assertTrue(projectedFirst.distance(projectedSecond) < 0.1,
                "nearby waypoints should remain near each other instead of being pushed apart");
    }
}

