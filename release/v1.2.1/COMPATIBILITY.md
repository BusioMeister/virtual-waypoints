# VirtualWaypoints 1.2.1 build variants

| File | API baseline | Java bytecode | Use |
|---|---|---:|---|
| `VirtualWaypoints-1.2.1-paper-1.21.7-to-26.3.jar` | Paper 1.21.7 | 21 | Hangar-compatible build for Paper 1.21.7 through 26.3 |
| `VirtualWaypoints-1.2.1.jar` | Paper 26.3 | 25 | Paper 26.3 build |

Both variants contain the same 1.2.1 waypoint and GUI changes. The Java 21
variant is suitable for the full advertised Paper range; Paper 1.21.0–1.21.6
remain unsupported because they do not have the dialog API required by the
bundled GUI.

Both builds pass the 18-test suite. `SHA256SUMS.txt` lists the SHA-256 hashes.
