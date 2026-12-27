package dev.busio.virtualwaypoints;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.protocol.entity.data.EntityData;
import com.github.retrooper.packetevents.protocol.entity.data.EntityDataType;
import com.github.retrooper.packetevents.protocol.entity.data.EntityDataTypes;
import com.github.retrooper.packetevents.protocol.entity.type.EntityTypes;
import com.github.retrooper.packetevents.util.Quaternion4f;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.util.Vector3f;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerDestroyEntities;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityMetadata;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityTeleport;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSpawnEntity;
import com.github.retrooper.packetevents.wrapper.PacketWrapper;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

final class WaypointRenderer {
    private static final AtomicInteger ENTITY_IDS = new AtomicInteger(-1_500_000_000);
    private static final byte DISPLAY_FLAGS = 0x03; // bit 0 = shadow, bit 1 = see-through

    int nextEntityId() {
        int next = ENTITY_IDS.getAndDecrement();
        if (next == Integer.MIN_VALUE) {
            ENTITY_IDS.compareAndSet(Integer.MIN_VALUE, -1_500_000_000);
        }
        return next;
    }

    void spawn(Player player, int entityId, Location location, Component text, float scale,
               int interpolationDuration, int teleportDuration, int backgroundArgb) {
        send(player, new WrapperPlayServerSpawnEntity(entityId, Optional.of(UUID.randomUUID()), EntityTypes.TEXT_DISPLAY,
                vector(location), 0.0f, 0.0f, 0.0f, 0, Optional.empty()));
        sendMetadata(player, entityId, text, scale, interpolationDuration, teleportDuration, backgroundArgb);
    }

    void move(Player player, int entityId, Location location, boolean onGround) {
        send(player, new WrapperPlayServerEntityTeleport(entityId, vector(location), 0.0f, 0.0f, onGround));
    }

    void metadata(Player player, int entityId, Component text, float scale,
                  int interpolationDuration, int teleportDuration, int backgroundArgb) {
        sendMetadata(player, entityId, text, scale, interpolationDuration, teleportDuration, backgroundArgb);
    }

    void destroy(Player player, int entityId) {
        send(player, new WrapperPlayServerDestroyEntities(entityId));
    }

    private void sendMetadata(Player player, int entityId, Component text, float scale,
                              int interpolationDuration, int teleportDuration, int backgroundArgb) {
        List<EntityData<?>> metadata = new ArrayList<>(20);
        metadata.add(data(0, EntityDataTypes.BYTE, (byte) 0));
        metadata.add(data(5, EntityDataTypes.BOOLEAN, true));

        metadata.add(data(8, EntityDataTypes.INT, 0));
        metadata.add(data(9, EntityDataTypes.INT, interpolationDuration));
        metadata.add(data(10, EntityDataTypes.INT, teleportDuration));
        metadata.add(data(11, EntityDataTypes.VECTOR3F, new Vector3f(0, 0, 0)));
        metadata.add(data(12, EntityDataTypes.VECTOR3F, new Vector3f(scale, scale, scale)));
        metadata.add(data(13, EntityDataTypes.QUATERNION, new Quaternion4f(0, 0, 0, 1)));
        metadata.add(data(14, EntityDataTypes.QUATERNION, new Quaternion4f(0, 0, 0, 1)));
        metadata.add(data(15, EntityDataTypes.BYTE, (byte) 3)); // center billboard
        // In the 26.3 Display metadata schema, brightness override is a packed int (-1 = default),
        // not OptionalInt. Sending OptionalInt here makes the client reject the metadata packet.
        metadata.add(data(16, EntityDataTypes.INT, -1));
        metadata.add(data(17, EntityDataTypes.FLOAT, 8.0f));
        metadata.add(data(18, EntityDataTypes.FLOAT, 0.2f));
        metadata.add(data(19, EntityDataTypes.FLOAT, 1.0f));
        metadata.add(data(20, EntityDataTypes.FLOAT, 1.0f));
        metadata.add(data(21, EntityDataTypes.FLOAT, 1.0f));
        // Display glow-color override is a plain VarInt; encoding it as OptionalInt desyncs
        // the client's metadata reader and disconnects it as soon as the fake display spawns.
        metadata.add(data(22, EntityDataTypes.INT, -1));
        // PacketEvents decodes JSON using its own isolated Adventure version.
        metadata.add(data(23, EntityDataTypes.COMPONENT, GsonComponentSerializer.gson().serialize(text)));
        metadata.add(data(24, EntityDataTypes.INT, 240));
        metadata.add(data(25, EntityDataTypes.INT, backgroundArgb));
        metadata.add(data(26, EntityDataTypes.BYTE, (byte) -1));
        metadata.add(data(27, EntityDataTypes.BYTE, DISPLAY_FLAGS));
        send(player, new WrapperPlayServerEntityMetadata(entityId, metadata));
    }

    private static Vector3d vector(Location location) {
        return new Vector3d(location.getX(), location.getY(), location.getZ());
    }

    private static <T> EntityData<T> data(int index, EntityDataType<T> type, T value) {
        return new EntityData<>(index, type, value);
    }

    private static void send(Player player, PacketWrapper<?> packet) {
        PacketEvents.getAPI().getPlayerManager().sendPacket(player, packet);
    }
}
