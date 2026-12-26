package dev.busio.virtualwaypoints;

import org.bukkit.util.Vector;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WaypointProjectionTest {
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

