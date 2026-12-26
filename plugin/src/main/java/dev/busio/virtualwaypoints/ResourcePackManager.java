package dev.busio.virtualwaypoints;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;
import java.util.UUID;

final class ResourcePackManager implements Listener {
    private static final Pattern SHA1 = Pattern.compile("[0-9a-fA-F]{40}");
    private static final UUID PACK_ID = UUID.nameUUIDFromBytes(
            "virtualwaypoints:survival-cartography".getBytes(StandardCharsets.UTF_8));
    private final JavaPlugin plugin;
    private final String url;
    private final String hash;
    private final boolean required;
    private final Component prompt;
    private boolean warnedMissing;

    ResourcePackManager(JavaPlugin plugin) {
        this.plugin = plugin;
        this.url = plugin.getConfig().getString("resource-pack.url", "").trim();
        this.hash = plugin.getConfig().getString("resource-pack.sha1", "").trim();
        this.required = plugin.getConfig().getBoolean("resource-pack.required", true);
        this.prompt = Component.text(plugin.getConfig().getString(
                "resource-pack.prompt", "Virtual Waypoints resource pack required."));
        if (!url.isBlank() && !url.regionMatches(true, 0, "https://", 0, 8)) {
            throw new IllegalArgumentException("resource-pack.url must use HTTPS");
        }
        if (!url.isBlank() && !SHA1.matcher(hash).matches()) {
            throw new IllegalArgumentException("resource-pack.sha1 must contain exactly 40 hexadecimal characters");
        }
    }

    void sendToOnlinePlayers() {
        for (Player player : plugin.getServer().getOnlinePlayers()) send(player);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        send(event.getPlayer());
    }

    @EventHandler
    public void onPackStatus(PlayerResourcePackStatusEvent event) {
        if (!required || !PACK_ID.equals(event.getID())) return;
        switch (event.getStatus()) {
            case DECLINED, FAILED_DOWNLOAD, INVALID_URL, FAILED_RELOAD -> event.getPlayer().kick(
                    Component.text("The Virtual Waypoints resource pack is required to play here.",
                            NamedTextColor.RED));
            default -> { }
        }
    }

    private void send(Player player) {
        if (url.isBlank()) {
            if (required && !warnedMissing) {
                plugin.getLogger().warning("The separately configured resource pack is required but missing: configure "
                        + "resource-pack.url and resource-pack.sha1 after publishing the tested pack.");
                warnedMissing = true;
            }
            return;
        }
        player.setResourcePack(PACK_ID, url, hash, prompt, required);
    }
}
