# VirtualWaypoints — Paper 1.21.7–26.3

<p align="center">
  <strong>One server plugin. No Forge. No client-side minimap mod.</strong><br>
  Add waypoint markers to a Paper server and keep playing with a regular Java client.
</p>

VirtualWaypoints adds personal, persistent waypoints to Minecraft. Markers are virtual text displays sent only to the player who owns them: they are not saved as Bukkit entities, do not modify the world, and do not load the destination chunk.

The custom clickable GUI and packet handling are bundled into the plugin. A server owner installs **one JAR**; players do not need Forge, Fabric, or a client mod. The GUI resource pack is offered by the server and can fall back to a plain vanilla dialog.

## Screenshots

<details open>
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

- **Paper 1.21.7 through 26.3**. Choose the matching JAR below:
  - For Paper **1.21.7 or newer**, use the Java 21 compatibility build.
  - For Paper **26.3**, the current Java 25 build is also available.
- Players may use the regular Minecraft Java client; **no client mod or mod loader is required**.
- Install only one VirtualWaypoints JAR. PacketEvents and the built-in Glyphwork GUI are bundled; do not install separate copies alongside it.

The GUI and waypoint visual assets are bundled into one resource pack inside the plugin JAR. The plugin offers it to players automatically; you do not need to upload a separate ZIP to MediaFire. For a public server, make the plugin's built-in pack server reachable (default port `8765`) and set the public URL below. If a player's pack breaks the pixel UI, `/glyphwork display plain` switches to the vanilla dialog.

## Install

1. Download the JAR that matches your server:
   - **Paper 1.21.7–26.3, Java 21+:** [`VirtualWaypoints-1.2.1-paper-1.21.7-to-26.3.jar`](release/v1.2.1/VirtualWaypoints-1.2.1-paper-1.21.7-to-26.3.jar)
   - **Paper 26.3, Java 25:** [`VirtualWaypoints-1.2.1.jar`](release/v1.2.1/VirtualWaypoints-1.2.1.jar)
2. Put it in the server's `plugins/` directory.
3. Restart the server.

The oldest buildable version is **Paper 1.21.7**. Paper 1.21.0–1.21.6 do not expose the dialog API required by the bundled GUI, so those versions are not supported by these builds. The compatibility JAR is compiled and tested against the Paper 1.21.7 API; the current JAR is built against Paper 26.3.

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

## API for plugin developers

The regular server install needs only the main plugin JAR. The separate API JAR below is for developers compiling another plugin against the public service:

- [API binary — `virtual-waypoints-api-1.2.0.jar`](release/v1.2.0/virtual-waypoints-api-1.2.0.jar)
- [Java 21 API binary — `virtual-waypoints-api-1.2.0-java21.jar`](release/v1.2.0/virtual-waypoints-api-1.2.0-java21.jar) for integrations targeting Paper 1.21.7–26.3
- [API source — `virtual-waypoints-api-1.2.0-sources.jar`](release/v1.2.0/virtual-waypoints-api-1.2.0-sources.jar)

Install the downloaded API into your local Maven repository:

```shell
mvn install:install-file \
  -Dfile=release/v1.2.0/virtual-waypoints-api-1.2.0.jar \
  -DgroupId=dev.busio \
  -DartifactId=virtual-waypoints-api \
  -Dversion=1.2.0 \
  -Dpackaging=jar \
  -DgeneratePom=true
```

Then use it as a `provided` dependency:

```xml
<dependency>
  <groupId>dev.busio</groupId>
  <artifactId>virtual-waypoints-api</artifactId>
  <version>1.2.0</version>
  <scope>provided</scope>
</dependency>
```

Declare the runtime dependency in the integrating plugin's `plugin.yml`:

```yaml
depend: [VirtualWaypoints]
```

Example service usage:

```java
VirtualWaypointsApi waypoints = Bukkit.getServicesManager().load(VirtualWaypointsApi.class);
if (waypoints != null) {
    waypoints.putMarker(player, "myplugin:base",
        new Location(player.getWorld(), 250, 80, -120),
        Component.text("My base"));

    waypoints.createPersonal(player, "guild.home", "Guild home",
        new Location(player.getWorld(), 250, 80, -120),
        WaypointMode.PROJECTED,
        new WaypointStyle(0xFFF2C2, 0xA0243026));
}
```

`putMarker` creates a session-only marker owned by the integrating plugin; `createPersonal` creates a persistent player waypoint. The API also supports mode/style changes, removal, listing IDs, and session feature blocks. See [`api/src/main/java`](api/src/main/java/dev/busio/virtualwaypoints/api) for the full interface and enums.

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

- `plugin/target/VirtualWaypoints-1.2.1.jar` — the all-in-one server plugin.
- `api/target/virtual-waypoints-api-1.2.1.jar` — API binary.
- `api/target/virtual-waypoints-api-1.2.1-sources.jar` — API sources.

For the Java 21 compatibility build, build against Paper 1.21.7:

```powershell
.\mvnw.cmd --batch-mode clean verify `
  "-Dpaper.version=1.21.7-R0.1-SNAPSHOT" `
  "-Dmaven.compiler.release=21" `
  "-Dplugin.api-version=1.21"
```

## License

VirtualWaypoints is MIT-licensed; see [`LICENSE`](LICENSE). The all-in-one plugin also includes the MIT-licensed Glyphwork project (its license is bundled at `META-INF/LICENSE-Glyphwork.txt` in the JAR) and PacketEvents. See [Third-party notices](THIRD_PARTY_NOTICES.md).
