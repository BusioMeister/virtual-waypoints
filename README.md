# Virtual Waypoints

Paper plugin **and public API library** for personal virtual waypoints. Markers are client-side `TextDisplay` packets sent with PacketEvents: the plugin does not spawn Bukkit entities or load the target chunk.

The repository is a Maven multi-module project:

- `api/` — `virtual-waypoints-api`, the stable integration surface for other plugins.
- `plugin/` — `virtual-waypoints-paper`, the PacketEvents-backed implementation and `/waypoint` command.

## Features

- `PROJECTED` markers stay on the true 3D bearing and are clamped to a configurable runtime distance.
- `WORLD` markers use their real coordinates.
- Per-player visibility and personal waypoint lists.
- Distance readout, target name while aiming at it, and a translucent text background.
- Re-spawns a marker after the client unloads its owning chunk.
- Live commands for projection distance, update interval, and teleport duration.
- Bukkit `ServicesManager` registration so integrations depend on the API, not implementation classes.

## Requirements

- Paper 26.3 (Java 25)
- PacketEvents 2.14.0, installed as a separate server plugin

## Install

1. Download the latest `VirtualWaypoints-*.jar` from the Releases page.
2. Put it and PacketEvents in the server's `plugins/` directory.
3. Start or restart the server.

## Use the API from another plugin

The API is registered with Bukkit's `ServicesManager` while Virtual Waypoints is enabled. Add the API module as a compile-only dependency and declare a runtime dependency on `VirtualWaypoints`.

Public JitPack Maven coordinate:

```xml
<repositories>
  <repository>
    <id>jitpack.io</id>
    <url>https://jitpack.io</url>
  </repository>
</repositories>
<dependency>
  <groupId>com.github.BusioMeister.virtual-waypoints</groupId>
  <artifactId>virtual-waypoints-api</artifactId>
  <version>v1.1.1</version>
  <scope>provided</scope>
</dependency>
```

For a local checkout, the equivalent is:

```xml
<dependency>
  <groupId>dev.busio</groupId>
  <artifactId>virtual-waypoints-api</artifactId>
  <version>1.1.1</version>
  <scope>provided</scope>
</dependency>
```

```shell
./mvnw --batch-mode -pl api install
```

Look up the service from your plugin:

```java
VirtualWaypointsApi waypoints =
    Bukkit.getServicesManager().load(VirtualWaypointsApi.class);

if (waypoints != null) {
    waypoints.putMarker(player, "my-plugin:base",
        new Location(player.getWorld(), 250, 80, -120),
        Component.text("My base"));
}
```

Declare the dependency in your `plugin.yml`:

```yaml
depend: [VirtualWaypoints]
```

Remove the marker with `waypoints.remove(player, "my-plugin:base")`. Marker IDs are per-player; prefix removal is available with `removeMarkers`.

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

The plugin JAR is written to `plugin/target/VirtualWaypoints-<version>.jar`; the API JAR is written to `api/target/virtual-waypoints-api-<version>.jar`.

## License

MIT. See [LICENSE](LICENSE).
