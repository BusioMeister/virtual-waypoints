package dev.busio.virtualwaypoints.api;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;

/** Lifecycle bridge for hosts. Consumers use {@link VirtualWaypointsApi#get()}. */
public final class VirtualWaypointsProvider {
    private static final AtomicReference<VirtualWaypointsApi> CURRENT = new AtomicReference<>();

    private VirtualWaypointsProvider() {}

    public static void register(VirtualWaypointsApi api) {
        if (!CURRENT.compareAndSet(null, Objects.requireNonNull(api))) {
            throw new IllegalStateException("VirtualWaypoints provider already registered");
        }
    }

    public static void unregister(VirtualWaypointsApi api) {
        CURRENT.compareAndSet(api, null);
    }

    static VirtualWaypointsApi current() {
        var api = CURRENT.get();
        if (api == null) throw new IllegalStateException("VirtualWaypoints is not enabled");
        return api;
    }
}
