package dev.busio.virtualwaypoints;

import dev.busio.virtualwaypoints.api.WaypointMode;
import dev.busio.virtualwaypoints.api.WaypointStyle;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.nio.file.Files;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class PersonalWaypointStoreTest {
    @TempDir
    Path directory;

    @Test
    void roundTripsNamespacedIdsUnicodeNamesCoordinatesAndStyle() throws Exception {
        PersonalWaypointStore store = new PersonalWaypointStore(directory);
        UUID playerId = UUID.randomUUID();
        var saved = new PersonalWaypointStore.Saved(
                "forest.home.base", "Baza w lesie", "world", -123.25, 72.5, 987.75,
                WaypointMode.WORLD, new WaypointStyle(0xA9C38A, 0xA0243026));

        store.save(playerId, new PersonalWaypointStore.PlayerData(List.of(saved), true));

        assertEquals(List.of(saved), store.load(playerId).waypoints());
    }

    @Test
    void savingAnEmptyListClearsThePersonalFileContents() throws Exception {
        PersonalWaypointStore store = new PersonalWaypointStore(directory);
        UUID playerId = UUID.randomUUID();
        var saved = new PersonalWaypointStore.Saved("mine", "Mine", "world", 1, 2, 3,
                WaypointMode.PROJECTED, WaypointStyle.DEFAULT);
        store.save(playerId, new PersonalWaypointStore.PlayerData(List.of(saved), true));

        store.save(playerId, new PersonalWaypointStore.PlayerData(List.of(), false));

        assertEquals(List.of(), store.load(playerId).waypoints());
        assertFalse(store.load(playerId).showDeathMarkers());
    }

    @Test
    void legacyWaypointFilesDefaultToEnabledAndDisabledStateRoundTrips() throws Exception {
        PersonalWaypointStore store = new PersonalWaypointStore(directory);
        UUID playerId = UUID.randomUUID();
        Path players = directory.resolve("players");
        Files.createDirectories(players);
        Files.writeString(players.resolve(playerId + ".yml"),
                "waypoints:\n  bWluZQ:\n    id: mine\n    name: Mine\n    world: world\n"
                        + "    x: -4.5\n    y: 64\n    z: 8\n    mode: projected\n");

        var legacy = store.load(playerId);
        var oldWaypoint = legacy.waypoints().getFirst();
        assertEquals(true, oldWaypoint.enabled());
        assertEquals(true, legacy.showDeathMarkers());
        assertFalse(oldWaypoint.death());
        var disabled = new PersonalWaypointStore.Saved(oldWaypoint.id(), oldWaypoint.name(),
                oldWaypoint.world(), oldWaypoint.x(), oldWaypoint.y(), oldWaypoint.z(),
                oldWaypoint.mode(), oldWaypoint.style(), false);
        store.save(playerId, new PersonalWaypointStore.PlayerData(List.of(disabled), true));

        assertEquals(false, store.load(playerId).waypoints().getFirst().enabled());
    }

    @Test
    void deathWaypointRetainsItsIdentityAndDimensionAfterReload() throws Exception {
        PersonalWaypointStore store = new PersonalWaypointStore(directory);
        UUID playerId = UUID.randomUUID();
        var death = new PersonalWaypointStore.Saved("last-death-2", "Last death", "world_nether",
                -12.25, 68.5, 340.75, WaypointMode.PROJECTED, WaypointStyle.DEFAULT, true, true);

        store.save(playerId, new PersonalWaypointStore.PlayerData(List.of(death), false));

        var reloaded = store.load(playerId);
        assertEquals(List.of(death), reloaded.waypoints());
        assertFalse(reloaded.showDeathMarkers());
    }
}
