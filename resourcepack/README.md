# Virtual Waypoints resource pack

Survival-cartography glyphs and dark forest/brass widget sprites for the native
Paper dialog UI. The vanilla dialog layout remains client-controlled; the
button and text-field sprite overrides also affect those widgets in other
Minecraft screens while this pack is enabled.

Build the distributable archive with:

```powershell
python resourcepack/build_pack.py
```

Before building, regenerate the procedural assets with:

```powershell
python resourcepack/generate_icons.py
python resourcepack/generate_ui.py
```

The archive is local build output. Publish it only after client tests; configure
its final HTTPS URL and SHA-1 in the plugin config after it has been uploaded.
