package dev.busio.virtualwaypoints.api;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;

/** Session operations scoped to a single integration. Use on the host's main thread. */
public final class PluginWaypoints {
    private final VirtualWaypointsApi api;
    private final String owner;

    PluginWaypoints(VirtualWaypointsApi api, String owner) {
        if (owner == null || owner.isBlank()) throw new IllegalArgumentException("Owner name is required");
        this.api = api;
        this.owner = owner;
    }

    /** Adds or replaces a dynamic waypoint by its player and case-insensitive ID. */
    public void add(UUID playerId, SessionMarker marker) {
        api.registerMarker(owner, playerId, marker);
    }

    /** Removes only a dynamic waypoint belonging to this integration. */
    public boolean remove(UUID playerId, String id) {
        return api.unregisterMarker(owner, playerId, id);
    }

    public void registerMarkers(Function<UUID, List<SessionMarker>> provider) {
        api.registerMarkers(owner, provider);
    }

    public void refreshMarkers(UUID playerId) {
        api.refreshMarkers(owner, playerId);
    }

    public void unregisterMarkers() {
        api.unregisterMarkers(owner);
    }

    PluginWaypoints inject(Object[] targets) {
        record Binding(Object target, Field field) {}
        var bindings = new ArrayList<Binding>();
        for (Object target : targets) {
            Class<?> type = Objects.requireNonNull(target, "Injection target").getClass();
            int before = bindings.size();
            for (Class<?> current = type; current != null; current = current.getSuperclass()) {
                for (Field field : current.getDeclaredFields()) {
                    if (!field.isAnnotationPresent(InjectWaypoints.class)) continue;
                    int modifiers = field.getModifiers();
                    if (field.getType() != PluginWaypoints.class || Modifier.isStatic(modifiers)
                            || Modifier.isFinal(modifiers) || !field.trySetAccessible()) {
                        throw new IllegalArgumentException(
                                "Expected a writable PluginWaypoints instance field: " + field);
                    }
                    bindings.add(new Binding(target, field));
                }
            }
            if (bindings.size() == before) {
                throw new IllegalArgumentException("Missing @InjectWaypoints field in " + type.getName());
            }
        }
        // Validate every target before mutating any of them.
        for (Binding binding : bindings) {
            try {
                binding.field().set(binding.target(), this);
            } catch (IllegalAccessException e) {
                throw new IllegalStateException("Cannot inject " + binding.field(), e);
            }
        }
        return this;
    }
}
