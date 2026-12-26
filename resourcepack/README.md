# Virtual Waypoints resource pack

Survival-cartography glyphs and dark forest/brass widget sprites for the native
Paper dialog UI. The vanilla dialog layout remains client-controlled; the
button and text-field sprite overrides also affect those widgets in other
Minecraft screens while this pack is enabled.

Build the distributable archive with:

```powershell
python resourcepack/build_pack.py
```

The build script updates both `resourcepack/VirtualWaypoints-Survival-Map.zip`
and the copy bundled inside the plugin at
`plugin/src/main/resources/bundled-waypoints-pack.zip`. The plugin merges that
copy into its built-in GUI pack and serves it to players, so no separate file
host is needed.

Before building, regenerate the procedural assets with:

```powershell
python resourcepack/generate_icons.py
python resourcepack/generate_ui.py
```

For a public server, the plugin's built-in resource-pack server must be reachable
on its configured port (8765 by default); set `pack.url` to the server's public
hostname as described in the main README.
