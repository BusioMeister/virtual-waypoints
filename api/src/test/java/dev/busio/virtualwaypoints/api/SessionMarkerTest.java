package dev.busio.virtualwaypoints.api;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SessionMarkerTest {
    private final WaypointPosition target = new WaypointPosition("world", 1, 2, 3);

    @Test
    void supportsDefaultAndCustomStylesInBothModes() {
        var style = WaypointStyle.of(0x12AB34, 0x80000000);
        var plain = new SessionMarker("id", target, "label");
        assertEquals(WaypointMode.PROJECTED, plain.mode());
        assertEquals(WaypointStyle.DEFAULT, plain.style());
        assertEquals(style, new SessionMarker("id", target, "label", style).style());
        var world = new SessionMarker("id", target, "label", WaypointMode.WORLD, style);
        assertEquals(WaypointMode.WORLD, world.mode());
        assertEquals(style, world.style());
    }

    @Test
    void rejectsBlankIdsAndMissingStyle() {
        assertThrows(IllegalArgumentException.class, () -> new SessionMarker(" ", target, "label"));
        assertThrows(NullPointerException.class, () -> new SessionMarker("id", target, "label", null));
    }
}
