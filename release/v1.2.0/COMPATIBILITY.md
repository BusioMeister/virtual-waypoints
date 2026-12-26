# VirtualWaypoints 1.2.0 build variants

| File | API baseline | Java bytecode | Use |
|---|---|---:|---|
| `VirtualWaypoints-1.2.0-paper-1.21.7-to-26.3.jar` | Paper 1.21.7 | 21 | Compatibility build for Paper 1.21.7 and newer |
| `VirtualWaypoints-1.2.0.jar` | Paper 26.3 | 25 | Current Paper 26.3 build |

Both builds pass the project test suite (15 tests total). The compatibility
build compiles against Paper 1.21.7; it uses the standard Java 21 class-file
version and the 1.21 plugin API marker. Paper 1.21.0–1.21.6 are not supported:
the GUI depends on Paper's dialog API, which is not present in those API
versions.

Both plugin JARs now contain `bundled-waypoints-pack.zip`. On first startup it
is merged into Glyphwork's generated pack and served by the plugin's built-in
pack server; no separate MediaFire/ZIP hosting is needed. Public servers still
need to expose the configured pack-server port and set a reachable `pack.url`.

The Java 21 API binary is provided as
`virtual-waypoints-api-1.2.0-java21.jar` for integrations compiling for older
servers. `virtual-waypoints-api-1.2.0.jar` is the current Java 25 binary.

`SHA256SUMS.txt` contains SHA-256 hashes for the JAR files in this directory.
