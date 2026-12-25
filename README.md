# Virtual Waypoints

Small, standalone Paper plugin for personal virtual waypoints. Markers are client-side `TextDisplay` packets sent with PacketEvents: the plugin does not spawn Bukkit entities or load the target chunk.

## Features

- `PROJECTED` markers stay on the true 3D bearing and are clamped to a configurable runtime distance.
- `WORLD` markers use their real coordinates.
- Per-player visibility and personal waypoint lists.
- Distance readout, target name while aiming at it, and a translucent text background.
- Re-spawns a marker after the client unloads its owning chunk.
- Live commands for projection distance, update interval, and teleport duration.
- Small public API (`WaypointService#putMarker`) for other plugins to add a custom projected marker for one player.

## Requirements

- Paper 26.3 (Java 25)
- PacketEvents 2.14.0, installed as a separate server plugin

## Install

1. Download the latest `VirtualWaypoints-*.jar` from the Releases page.
2. Put it and PacketEvents in the server's `plugins/` directory.
3. Start or restart the server.

## Commands

| Command | Description |
| --- | --- |
| `/waypoint create <id> <x> <y> <z>` | Create a personal projected waypoint in your current world |
| `/waypoint mode <id> <world\|projected>` | Change how one waypoint is rendered |
| `/waypoint distance [blocks]` | Read or change projection distance (1–256) |
| `/waypoint update [ticks]` | Read or change update interval (1–20 ticks) |
| `/waypoint teleportduration [0\|1]` | Read or change client teleport interpolation |
| `/waypoint remove <id>` | Remove one waypoint |
| `/waypoint clear` | Remove all of your waypoints |

Settings changed with commands apply immediately and reset to defaults after a server restart. Waypoints are personal and session-only; they are cleared when the player disconnects or the server stops.

Default projection distance is 64 blocks, update interval is 1 tick, and teleport duration is 1 tick. Use `/waypoint teleportduration 0` to compare no teleport interpolation.

## Build

```shell
./mvnw --batch-mode verify
```

On Windows:

```powershell
.\mvnw.cmd --batch-mode verify
```

The plugin JAR is written to `target/VirtualWaypoints-<version>.jar`.

## License

MIT. See [LICENSE](LICENSE).
