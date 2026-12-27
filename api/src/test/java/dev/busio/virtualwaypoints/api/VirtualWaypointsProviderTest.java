package dev.busio.virtualwaypoints.api;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;

import static org.junit.jupiter.api.Assertions.*;

class VirtualWaypointsProviderTest {
    @Test
    void onlyTheActiveHostCanUnregisterItsService() {
        var host = stub();
        var other = stub();
        assertThrows(IllegalStateException.class, VirtualWaypointsApi::get);
        VirtualWaypointsProvider.register(host);
        try {
            assertThrows(IllegalStateException.class, () -> VirtualWaypointsProvider.register(other));
            VirtualWaypointsProvider.unregister(other);
            assertSame(host, VirtualWaypointsApi.get());
        } finally {
            VirtualWaypointsProvider.unregister(host);
        }
        assertThrows(IllegalStateException.class, VirtualWaypointsApi::get);
    }

    private VirtualWaypointsApi stub() {
        return (VirtualWaypointsApi) Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class<?>[]{VirtualWaypointsApi.class}, (proxy, method, args) -> null);
    }
}
