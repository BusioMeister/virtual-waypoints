# Changelog

# 2.1.0

- Carry persistent personal waypoints across connected game sectors and hide
  personal waypoint displays on Spawn without deleting player data.
- Add API support for exporting, restoring, and controlling visibility of
  personal waypoint data during network transfers.
- Add global administrator waypoint support through the aiSector integration.

# 2.0.0

- Replace the Paper-coupled integration API with a standalone Java 21 API that
  depends only on `java.base`.
- Add plugin-scoped waypoint providers for other plugins to register and manage
  their own markers.
- Add temporary session markers with player lifecycle cleanup and styling.
- Bundle the API adapter and packet runtime in the all-in-one plugin JAR.

## 1.2.1

- Keep projected waypoint displays within chunks sent to each player, including
  when the configured/API projection distance exceeds their view distance.
- Show and cycle the effective per-player projection range in the settings UI.
- Preserve the waypoint's true target distance and bearing, and use only already
  sent chunks for virtual displays.
- Publish Java 21 and Java 25 server JAR variants.

## 1.2.0

- Package the GUI engine and packet transport in the VirtualWaypoints plugin JAR.
- New installations need only `VirtualWaypoints-1.2.0.jar`; no separate
  Glyphwork or PacketEvents plugin JAR is required.
- Import existing Glyphwork settings, themes, menus, images, fonts, and pack
  files non-destructively when upgrading from the former multi-plugin setup.
- Keep the public VirtualWaypoints API available as a separate developer
  artifact.
- Provide a Java 21 compatibility build compiled against Paper 1.21.7 alongside
  the Java 25 build for Paper 26.3.
- Bundle the waypoint visual resource pack inside the plugin and merge it into
  the built-in GUI pack, removing the need for separate file hosting.

## 1.1.1

- Added the custom waypoint editor, bulk deletion, death-history screen, and
  runtime feature blocks.
- Kept personal waypoint storage compatible with the earlier format.
