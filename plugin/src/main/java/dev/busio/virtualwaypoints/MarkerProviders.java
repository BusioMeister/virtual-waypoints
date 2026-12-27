package dev.busio.virtualwaypoints;

import dev.busio.virtualwaypoints.api.SessionMarker;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Function;

final class MarkerProviders {
    interface Sink {
        void replace(UUID player, String prefix, List<SessionMarker> markers);
    }

    private final Map<String, Function<UUID, List<SessionMarker>>> providers = new HashMap<>();
    private final Set<String> dynamicOwners = new HashSet<>();
    private final Sink sink;
    private final BiConsumer<String, Throwable> report;

    MarkerProviders(Sink sink, BiConsumer<String, Throwable> report) {
        this.sink = sink;
        this.report = report;
    }

    void register(String owner, Function<UUID, List<SessionMarker>> provider, List<UUID> online) {
        providers.put(owner, Objects.requireNonNull(provider));
        online.forEach(player -> apply(owner, player));
    }

    void join(UUID player) {
        for (String owner : List.copyOf(providers.keySet())) apply(owner, player);
    }

    void refresh(String owner, UUID player) {
        if (!providers.containsKey(owner)) throw new IllegalArgumentException("Unknown provider: " + owner);
        apply(owner, player);
    }

    void remove(String owner, List<UUID> online) {
        if (providers.remove(owner) != null) {
            online.forEach(player -> sink.replace(player, prefix(owner), List.of()));
        }
    }

    String dynamicId(String owner, String id) {
        if (id == null || id.isBlank()) throw new IllegalArgumentException("Marker ID is required");
        return dynamicPrefix(owner) + id.toLowerCase(Locale.ROOT);
    }

    private static String dynamicPrefix(String owner) {
        return "dynamic:" + owner.toLowerCase(Locale.ROOT) + ":";
    }

    void trackDynamic(String owner) {
        dynamicOwners.add(owner);
    }

    void disable(String owner, List<UUID> online) {
        remove(owner, online);
        if (dynamicOwners.remove(owner)) {
            online.forEach(player -> sink.replace(player, dynamicPrefix(owner), List.of()));
        }
    }

    void clear() {
        dynamicOwners.clear();
        providers.clear();
    }

    private static String prefix(String owner) {
        return "managed:" + owner.toLowerCase(Locale.ROOT) + ":";
    }

    private void apply(String owner, UUID player) {
        var provider = providers.get(owner);
        if (provider == null) return;
        try {
            var markers = List.copyOf(provider.apply(player));
            if (providers.get(owner) == provider) sink.replace(player, prefix(owner), markers);
        } catch (RuntimeException | LinkageError error) {
            report.accept("Cannot load markers from " + owner + " for " + player, error);
        }
    }
}
