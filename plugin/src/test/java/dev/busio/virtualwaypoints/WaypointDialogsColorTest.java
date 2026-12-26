package dev.busio.virtualwaypoints;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class WaypointDialogsColorTest {
    @Test
    void parsesAndFormatsTextRgbWithoutAlpha() {
        assertEquals(0xFFF2C2, WaypointDialogs.parseTextColor("#FFF2C2"));
        assertEquals("#FFF2C2", WaypointDialogs.formatTextColor(0xFFF2C2));
    }

    @Test
    void parsesAndFormatsBackgroundArgbIncludingTransparency() {
        int color = (int) 0xA0243026L;
        assertEquals(color, WaypointDialogs.parseBackgroundColor("#A0243026"));
        assertEquals("#A0243026", WaypointDialogs.formatBackgroundColor(color));
        assertEquals(0, WaypointDialogs.parseBackgroundColor("#00000000"));
    }

    @Test
    void rejectsInvalidHexLengthAndCharacters() {
        assertThrows(IllegalArgumentException.class, () -> WaypointDialogs.parseTextColor("#123"));
        assertThrows(IllegalArgumentException.class, () -> WaypointDialogs.parseTextColor("#GGGGGG"));
        assertThrows(IllegalArgumentException.class, () -> WaypointDialogs.parseBackgroundColor("#FFFFFF"));
    }
}
