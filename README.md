# VirtualWaypoints

<p align="center">
  <strong>Personal waypoints for Paper — no client mod required.</strong><br>
  Point the way, track your last deaths, and keep playing with a regular Minecraft Java client.
</p>

VirtualWaypoints adds persistent personal waypoints and clear in-world markers to Paper servers. Markers are virtual and only sent to their owner: they do not create Bukkit entities, change the world, or load destination chunks.

The clickable GUI, resource pack, and packet handling are bundled together. Install **one server JAR**; players need no Forge, Fabric, or minimap mod. If a custom GUI pack is unavailable, players can switch to a vanilla-dialog fallback.

> **Latest release: 2.0.0** · Paper **1.21.7–26.3** · Java **21+** (Java 25 for Paper 26.3)
>
> [Download from GitHub](https://github.com/BusioMeister/virtual-waypoints/releases/tag/v2.0.0) · [Source code](https://github.com/BusioMeister/virtual-waypoints)

## At a glance

- **Personal and persistent:** save, edit, color, hide, and organize your own waypoint list.
- **Two marker modes:** show the real destination or project a marker along its bearing.
- **Death recovery:** keep up to three recent death locations and hide their markers without deleting history.
- **One-JAR install:** the GUI assets and packet runtime are bundled; no client-side mod is needed.
- **Plugin API:** other server plugins can create and manage session markers using the standalone Java API.

## See it in game

| Browse waypoints | Edit a waypoint |
|---|---|
| ![Waypoint list](docs/screenshots/waypoint-list.png) | ![Waypoint editor](docs/screenshots/waypoint-editor.png) |

| Markers in the world | Find a death location |
|---|---|
| ![World waypoint markers](docs/screenshots/waypoint-markers.png) | ![Nearby death marker](docs/screenshots/death-marker-near.png) |

<details>
<summary>More screenshots: settings, inputs, distance labels, and death history</summary>

| Settings | Projection distance |
|---|---|
| ![Waypoint settings](docs/screenshots/waypoint-settings.png) | ![Projection distance setting](docs/screenshots/waypoint-settings-distance.png) |

| Enter a name | Enter coordinates |
|---|---|
| ![Waypoint name input](docs/screenshots/waypoint-name-input.png) | ![Coordinate input](docs/screenshots/waypoint-coordinates-input.png) |

| Projected marker | Marker distance label |
|---|---|
| ![Projected marker](docs/screenshots/marker-projection.png) | ![Marker distance](docs/screenshots/marker-label-distance.png) |

| Distant death marker | Death history |
|---|---|
| ![Distant death marker](docs/screenshots/death-marker-far.png) | ![Death history](docs/screenshots/death-history.png) |

</details>

## Screenshots

<details>
<summary>Waypoint GUI and in-world markers</summary>

| Waypoint list | Waypoint editor |
|---|---|
| ![Waypoint list with paging and controls](docs/screenshots/waypoint-list.png) | ![Waypoint editor with name, coordinates, mode and colors](docs/screenshots/waypoint-editor.png) |

| Edit waypoint name | Enter coordinates |
|---|---|
| ![Native name input](docs/screenshots/waypoint-name-input.png) | ![Native coordinate input](docs/screenshots/waypoint-coordinates-input.png) |

| Projection and distance | Markers in the world |
|---|---|
| ![Waypoint marker projected in front of the player](docs/screenshots/marker-projection.png) | ![Waypoint markers displayed in the world](docs/screenshots/waypoint-markers.png) |

| Marker distance | Death marker |
|---|---|
| ![Waypoint label and distance](docs/screenshots/marker-label-distance.png) | ![Death marker visible at a distance](docs/screenshots/death-marker-far.png) |

| Nearby death marker | Markers while exploring |
|---|---|
| ![Nearby death marker](docs/screenshots/death-marker-near.png) | ![Death and waypoint markers while exploring](docs/screenshots/death-marker-far.png) |

| Waypoint settings | Adjusted projection distance |
|---|---|
| ![Waypoint settings screen](docs/screenshots/waypoint-settings.png) | ![Waypoint settings with a longer projection distance](docs/screenshots/waypoint-settings-distance.png) |

| Death history |
|---|
| ![Death history screen and marker visibility toggle](docs/screenshots/death-history.png) |

</details>

## Features

- **Projected markers** stay on the true bearing to the target and appear at a configurable distance in front of the player.
- **World markers** appear at their actual coordinates.
- Personal waypoint lists, labels, colors, visibility toggles, paging, editing, and multi-select deletion.
- Up to three recent death locations; hide death markers without erasing the history.
- Load another player's waypoints temporarily until logout (can be disabled by the server).
- A custom click-and-type GUI with a plain vanilla-dialog fallback.
- Server-side API for other plugins to create, style, remove, or temporarily block markers.
- Existing waypoint YAML data remains readable. Upgrading from the former three-plugin setup imports Glyphwork settings and files without deleting the old folder.

## Requirements

- **Paper 1.21.7 through 26.3**. The 2.x build produces one plugin JAR for this range. Use the Java runtime required by your server (Java 25 for Paper 26.3).
- Players may use the regular Minecraft Java client; **no client mod or mod loader is required**.
- Install only one VirtualWaypoints JAR. PacketEvents and the built-in Glyphwork GUI are bundled; do not install separate copies alongside it.

The GUI and waypoint visual assets are bundled into one resource pack inside the plugin JAR. The plugin offers it to players automatically; you do not need to upload a separate ZIP to MediaFire. For a public server, make the plugin's built-in pack server reachable (default port `8765`) and set the public URL below. If a player's pack breaks the pixel UI, `/glyphwork display plain` switches to the vanilla dialog.

## Install

1. Download `VirtualWaypoints-2.0.0-paper-1.21.7-to-26.3.jar` from the [GitHub release](https://github.com/BusioMeister/virtual-waypoints/releases/tag/v2.0.0) or build from source.
2. Put it in the server's `plugins/` directory.
3. Restart the server.

The plugin compiles against the minimum Paper API with Java 21 bytecode. PacketEvents handles the server protocol at runtime. The bundled GUI requires the dialog features available from Paper 1.21.7. Future protocol versions may require updates.

<details>
<summary>Archived 1.2.1 downloads (legacy API)</summary>

- [Paper 1.21.7–26.3 compatibility build](release/v1.2.1/VirtualWaypoints-1.2.1-paper-1.21.7-to-26.3.jar)
- [Paper 26.3 build](release/v1.2.1/VirtualWaypoints-1.2.1.jar)

</details>

### Updating from the older multi-plugin setup

Back up the server first. Remove the old separate **Glyphwork** and **PacketEvents** JARs from `plugins/`, then replace the old VirtualWaypoints JAR with the all-in-one JAR. On first start, VirtualWaypoints copies the old Glyphwork config, menus, themes, and assets into `plugins/VirtualWaypoints/`; it does not delete the old Glyphwork data folder or existing waypoint files.

### Resource-pack URL on a public server

The GUI pack is hosted by the plugin. In `plugins/VirtualWaypoints/config.yml`, set `pack.url` to an address players can reach, for example:

```yaml
pack:
  hosting: embedded
  url: "http://play.example.com:8765/{sha1}.zip"
pack-server:
  bind: 0.0.0.0
  port: 8765
```

Allow the configured port through the firewall, or serve it through your existing HTTPS reverse proxy. The default `127.0.0.1` address is suitable only when the Minecraft client can reach that same machine. `pack.required: false` is the default, so a failed pack download does not prevent joining.

## Commands

`/wp` is an alias for `/waypoint`. The waypoint GUI and player-management commands require `virtualwaypoints.use` (granted by default).

| Command | What it does |
|---|---|
| `/wp` · `/wp gui` · `/wp menu` · `/wp list` | Open the personal waypoint GUI. |
| `/wp create <id> <x> <y> <z>` | Create a projected waypoint in your current world. IDs may contain letters, numbers, `.`, `_`, and `-` (1–32 characters); coordinates may be decimal. |
| `/wp mode <id> <world\|projected>` | Set one waypoint to its real world position or projected bearing. |
| `/wp load <player>` | Show that player's waypoints temporarily, until you log out. It does not copy them into your saved list. |
| `/wp distance` | Show the current projected-marker distance. |
| `/wp distance <blocks>` | Set the server-wide runtime projection distance (1–256 blocks; default 64). |
| `/wp update` | Show the current marker refresh interval. |
| `/wp update <ticks>` | Set the server-wide runtime refresh interval (1–20 ticks; default 1). |
| `/wp teleportduration` | Show the current display interpolation duration. |
| `/wp teleportduration <0\|1>` | Set the server-wide display interpolation duration (default 1 tick). This does **not** teleport the player. |
| `/wp remove <id>` | Remove one of your saved waypoints. |
| `/wp clear` | Remove all of your saved personal waypoints. |

The distance, update interval, and display duration settings are runtime-wide values and reset to defaults after a server restart. Console may read or set these three values; the other waypoint subcommands are player-only.

Projected displays stay inside the chunks sent to each player. The settings menu shows the effective cap for that player, leaving two chunks of margin where possible (48 blocks at view distance 5). A higher `/wp distance` or API setting still uses this cap. The label shows the actual distance to the target. `world` mode keeps the display at its real coordinates.

### Built-in GUI/resource-pack commands

| Command | Permission | What it does |
|---|---|---|
| `/glyphwork` | — | Show help. |
| `/glyphwork pack` | — | Send the GUI resource pack to yourself again (players only). |
| `/glyphwork display` | — | Open the display-mode selector. |
| `/glyphwork display <full\|no-icons\|plain>` | — | Choose the pixel GUI with icons, pixel GUI without item icons, or plain vanilla dialog. |
| `/glyphwork test [plain]` | `glyphwork.admin` | Open the built-in GUI demo; `plain` opens its fallback form. |
| `/glyphwork menu <id> [player]` | `glyphwork.admin` | Open a configured Glyphwork menu for yourself or an online player. |
| `/glyphwork item <menu> [player]` | `glyphwork.admin` | Give an online player the configured trigger item for a menu. |
| `/glyphwork status` | `glyphwork.admin` | Show the active GUI theme, pack hosting/hash, and online players' pack status. |
| `/glyphwork reload` | `glyphwork.admin` | Reload GUI config, theme, menus, and resource pack. |

## Permissions and server controls

- `virtualwaypoints.use` — use personal waypoints and the waypoint GUI; default: everyone.
- `glyphwork.admin` — run GUI test, menu/item, status, and reload commands; default: operators.

To block a feature for everyone (including operators), edit `plugins/VirtualWaypoints/config.yml` and restart:

```yaml
blocked-features:
  - LOAD
```

Supported values: `CREATE`, `EDIT`, `DELETE`, `LOAD`, `SETTINGS`, and `DEATH_MARKERS`. Blocking `LOAD` prevents `/wp load <player>`. Blocking `DEATH_MARKERS` hides the markers and locks their visibility toggle, but death history continues to be recorded. Another server plugin can also apply temporary per-player blocks through the API; those session blocks end on logout.

`personal-waypoints.maximum-per-player` sets the personal waypoint limit (default 50, accepted range 1–500).

## Standalone Java API (2.0.0)

Register once in your main class. VirtualWaypoints injects one shared `PluginWaypoints` instance into the objects you pass. Those objects can add, update and remove waypoints during gameplay without Bukkit imports, listener registration, service lookups or cleanup hooks.

The API requires Java 21 and uses only `java.base`. On Paper, install the matching VirtualWaypoints plugin built from this branch. The 1.2.1 releases linked above use the old API and cannot run this example.

### 1. Add the dependency

Install the API locally from this repository with `./mvnw -f api/pom.xml clean install` (Windows: `.\mvnw.cmd -f api/pom.xml clean install`). Add the dependency to your plugin's POM. Keep it `provided` so both plugins share the same API classes.

```xml
<dependency>
  <groupId>dev.busio</groupId>
  <artifactId>virtual-waypoints-api</artifactId>
  <version>2.0.0</version>
  <scope>provided</scope>
</dependency>
```

For this example, put the following in your plugin's `src/main/resources/plugin.yml`. The dependency ensures VirtualWaypoints is enabled first.

```yaml
name: CampPlugin
version: '1.0'
main: example.CampPlugin
api-version: '1.21'
depend: [VirtualWaypoints]
commands:
  camp:
    usage: /camp <set|remove>
```

### 2. Register once in the main class

In `example/CampPlugin.java`, create your services and pass all injection targets to one call in `onEnable()`. The command below exercises both operations. An existing plugin can call the same methods from its own game logic.

```java
package example;

import dev.busio.virtualwaypoints.api.VirtualWaypointsApi;
import dev.busio.virtualwaypoints.api.WaypointPosition;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public final class CampPlugin extends JavaPlugin {
    private final CampWaypoints camps = new CampWaypoints();

    @Override
    public void onEnable() {
        VirtualWaypointsApi.get().register(getName(), camps);

        getCommand("camp").setExecutor((sender, command, label, args) -> {
            if (!(sender instanceof Player player) || args.length != 1) return false;
            var id = player.getUniqueId();
            switch (args[0]) {
                case "set" -> {
                    var pos = player.getLocation();
                    camps.set(id, new WaypointPosition(player.getWorld().getName(),
                            pos.getX(), pos.getY(), pos.getZ()));
                    player.sendMessage("Camp waypoint set.");
                }
                case "remove" -> player.sendMessage(camps.remove(id)
                        ? "Camp waypoint removed." : "No camp waypoint.");
                default -> { return false; }
            }
            return true;
        });
    }
}
```

For several services, use `VirtualWaypointsApi.get().register(getName(), camps, quests, guilds)` once. Only the supplied instances receive the shared object. Each needs a mutable, non-static `PluginWaypoints` field annotated with `@InjectWaypoints`. Use the field after registration, never in the constructor.

### 3. Inject the field and change waypoints at runtime

In `example/CampWaypoints.java`, use the injected field directly. There is no need to pass the plugin name or API into each operation.

```java
package example;

import dev.busio.virtualwaypoints.api.*;
import java.util.UUID;

final class CampWaypoints {
    @InjectWaypoints
    private PluginWaypoints waypoints;

    void set(UUID playerId, WaypointPosition target) {
        var style = WaypointStyle.of(0x72C7B5, 0xA0243026);
        waypoints.add(playerId, new SessionMarker("camp", target, "Camp", style));
    }

    boolean remove(UUID playerId) {
        return waypoints.remove(playerId, "camp");
    }
}
```

Run `/camp set`, move away and run it again to move the same waypoint. Run `/camp remove` twice to see the difference between removal and an absent ID. IDs are case-insensitive and scoped to the player and plugin. Services within one plugin share IDs, so use distinct names such as `quest:camp` and `guild:camp`.

- Call the API on the server thread with an online player and a loaded world.
- `SessionMarker` defaults to `PROJECTED`. Use `new SessionMarker(id, target, text, WaypointMode.WORLD, style)` for a fixed position. Text uses RGB and the background uses ARGB.
- Logout or plugin disable clears dynamic waypoints. For a permanent player-owned waypoint, use `VirtualWaypointsApi.get().createPersonal(...)`. Personal waypoints are separate from the injected session operations.

### Optional automatic lists

Use the same injected field for a list that should appear for current players and on every login. Call `waypoints.registerMarkers(playerId -> List.of(...))` once per plugin. Return cached markers for that UUID, or an empty list. Registering again replaces the provider. Call `waypoints.refreshMarkers(playerId)` after data changes or `waypoints.unregisterMarkers()` to stop the provider and clear its list.

Automatic lists and dynamic waypoints are independent, even when IDs match. Refreshing a list leaves dynamic markers intact. Reserve the `managed:` and `dynamic:` prefixes when using the [lower-level API](api/src/main/java/dev/busio/virtualwaypoints/api/VirtualWaypointsApi.java).

## Build from source

The repository contains the embedded GUI engine source; no sibling checkout is needed.

```shell
./mvnw --batch-mode clean verify
```

Windows:

```powershell
.\mvnw.cmd --batch-mode clean verify
```

Build outputs:

- `plugin/target/VirtualWaypoints-2.0.0.jar` — the all-in-one server plugin.
- `api/target/virtual-waypoints-api-2.0.0.jar` — API binary.
- `api/target/virtual-waypoints-api-2.0.0-sources.jar` — API sources.

## Local test server

The [test server](test-server/README.md) runs Paper 26.3 build 278 with Java 25. Set `JAVA25_HOME` if Java 25 is not on PATH. The Maven profile adds the example integration while keeping the main plugin identical to the standard build.

```powershell
.\test-server\start.ps1 -PrepareOnly -Rebuild
.\test-server\start.cmd
```

In the server console run `whitelist add <username>` once. Connect to `127.0.0.1:25567` with Minecraft Java 26.3 and run `/wptest check`. Stop the server before rebuilding.

## License

VirtualWaypoints is MIT-licensed; see [`LICENSE`](LICENSE). The all-in-one plugin also includes the MIT-licensed Glyphwork project (its license is bundled at `META-INF/LICENSE-Glyphwork.txt` in the JAR) and PacketEvents. See [Third-party notices](THIRD_PARTY_NOTICES.md).
