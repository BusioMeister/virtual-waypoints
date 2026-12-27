package dev.busio.virtualwaypoints.api;

import org.junit.jupiter.api.Test;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class PluginWaypointsTest {
    private static class Quests {
        @InjectWaypoints private PluginWaypoints waypoints;
    }

    private static final class Guilds extends Quests {}

    private final List<List<Object>> calls = new ArrayList<>();
    private final VirtualWaypointsApi api = (VirtualWaypointsApi) Proxy.newProxyInstance(
            getClass().getClassLoader(), new Class<?>[]{VirtualWaypointsApi.class},
            (proxy, method, args) -> {
                if (method.isDefault()) return InvocationHandler.invokeDefault(proxy, method, args);
                calls.add(List.of(method.getName(), List.of(args)));
                return method.getReturnType() == boolean.class;
            });

    @Test
    void injectsTheSameHandleAndScopesDynamicChangesToTheOwner() {
        var quests = new Quests();
        Quests guilds = new Guilds();
        var handle = api.register("Example", quests, guilds);
        assertSame(handle, quests.waypoints);
        assertSame(handle, guilds.waypoints);

        var player = UUID.randomUUID();
        var marker = new SessionMarker("camp", new WaypointPosition("world", 1, 2, 3), "Camp");
        quests.waypoints.add(player, marker);
        assertTrue(guilds.waypoints.remove(player, "camp"));
        assertEquals(List.of(
                List.of("registerMarker", List.of("Example", player, marker)),
                List.of("unregisterMarker", List.of("Example", player, "camp"))), calls);
    }

    @Test
    void validatesAllTargetsBeforeInjection() {
        class Invalid {
            @InjectWaypoints private String wrongType;
        }
        var quests = new Quests();
        assertThrows(IllegalArgumentException.class, () -> api.register("Example", quests, new Invalid()));
        assertThrows(IllegalArgumentException.class, () -> api.register("Example", new Object()));
        assertThrows(IllegalArgumentException.class, () -> api.register(" ", quests));
        assertNull(quests.waypoints);
    }
}
