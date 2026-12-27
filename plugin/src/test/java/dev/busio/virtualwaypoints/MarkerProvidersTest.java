package dev.busio.virtualwaypoints;

import dev.busio.virtualwaypoints.api.SessionMarker;
import dev.busio.virtualwaypoints.api.WaypointPosition;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class MarkerProvidersTest {
    private final UUID player = UUID.randomUUID();
    private final SessionMarker base = new SessionMarker("base", new WaypointPosition("world", 1, 2, 3), "Base");
    private final Map<String, List<SessionMarker>> visible = new HashMap<>();
    private final List<Throwable> errors = new ArrayList<>();
    private final MarkerProviders providers = new MarkerProviders((id, prefix, markers) -> {
        assertEquals(player, id);
        visible.put(prefix, markers);
    }, (message, error) -> errors.add(error));

    @Test
    void handlesOnlinePlayersJoinsRefreshAndDisableIndependently() {
        providers.register("Guild", id -> List.of(base), List.of(player));
        assertEquals(List.of(base), visible.get("managed:guild:"));
        var markers = new ArrayList<>(List.of(base));
        providers.register("Shop", id -> markers, List.of());
        providers.join(player);
        markers.clear();
        assertEquals(List.of(base), visible.get("managed:shop:"));
        providers.refresh("Shop", player);
        assertTrue(visible.get("managed:shop:").isEmpty());
        providers.remove("Guild", List.of(player));
        assertTrue(visible.get("managed:guild:").isEmpty());
        visible.clear();
        providers.join(player);
        assertEquals(Map.of("managed:shop:", List.of()), visible);
        assertTrue(errors.isEmpty());
    }

    @Test
    void isolatesFailureAndReplacesProviderWithoutDuplicateCallbacks() {
        providers.register("Bad", id -> { throw new IllegalStateException(); }, List.of());
        providers.register("Guild", id -> List.of(base), List.of());
        providers.join(player);
        assertEquals(1, errors.size());
        assertEquals(List.of(base), visible.get("managed:guild:"));
        providers.register("Bad", id -> List.of(base), List.of(player));
        providers.join(player);
        assertEquals(1, errors.size());
        assertEquals(List.of(base), visible.get("managed:bad:"));
        providers.clear();
        assertThrows(IllegalArgumentException.class, () -> providers.refresh("Guild", player));
    }

    @Test
    void dynamicIdsSurviveProviderRefreshAndAreCleanedUpOnDisable() {
        var id = providers.dynamicId("Guild", "Base");
        assertEquals(id, providers.dynamicId("Guild", "base"));
        assertNotEquals(id, providers.dynamicId("Shop", "base"));
        providers.trackDynamic("Guild");
        providers.trackDynamic("Shop");
        providers.register("Guild", uuid -> List.of(base), List.of(player));
        providers.refresh("Guild", player);
        providers.remove("Guild", List.of(player));
        assertTrue(visible.keySet().stream().noneMatch(id::startsWith));
        visible.clear();
        providers.disable("Guild", List.of(player));
        assertEquals(Map.of("dynamic:guild:", List.of()), visible);
        assertTrue(id.startsWith("dynamic:guild:"));
    }
}
