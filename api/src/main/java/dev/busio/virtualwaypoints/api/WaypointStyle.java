package dev.busio.virtualwaypoints.api;

/**
 * Visual style for a waypoint label.
 *
 * @param textRgb opaque RGB text color (0xRRGGBB)
 * @param backgroundArgb ARGB text background color (0xAARRGGBB)
 */
public record WaypointStyle(int textRgb, int backgroundArgb) {
    public static final WaypointStyle DEFAULT = new WaypointStyle(0xFFF2C2, 0xA0243026);

    public WaypointStyle {
        if ((textRgb & 0xFF000000) != 0) {
            throw new IllegalArgumentException("Text color must be RGB (0xRRGGBB)");
        }
    }

    public static WaypointStyle of(int textRgb, int backgroundArgb) {
        return new WaypointStyle(textRgb, backgroundArgb);
    }
}
