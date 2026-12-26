package dev.busio.virtualwaypoints.api;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class WaypointStyleTest {
    @Test
    void keepsRgbTextAndArgbBackgroundIndependent() {
        WaypointStyle style = new WaypointStyle(0x72C7B5, 0xA0243026);
        assertEquals(0x72C7B5, style.textRgb());
        assertEquals(0xA0243026, style.backgroundArgb());
    }

    @Test
    void rejectsAlphaBitsInTheTextRgbColor() {
        assertThrows(IllegalArgumentException.class, () -> new WaypointStyle(0xFF72C7B5, 0xA0243026));
    }
}
