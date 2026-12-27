package dev.busio.virtualwaypoints.api;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class WaypointPositionTest {
    @Test
    void preservesWorldAndFractionalCoordinates() {
        var position = new WaypointPosition("My World", -12.5, 64.25, 0.125);
        assertEquals("My World", position.worldName());
        assertEquals(-12.5, position.x());
        assertEquals(64.25, position.y());
        assertEquals(0.125, position.z());
    }

    @Test
    void rejectsMissingWorldAndNonFiniteCoordinates() {
        assertThrows(IllegalArgumentException.class, () -> new WaypointPosition(null, 0, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new WaypointPosition(" ", 0, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new WaypointPosition("w", Double.NaN, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new WaypointPosition("w", 0, Double.POSITIVE_INFINITY, 0));
        assertThrows(IllegalArgumentException.class, () -> new WaypointPosition("w", 0, 0, Double.NEGATIVE_INFINITY));
    }
}
