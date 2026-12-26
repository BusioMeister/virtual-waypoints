package dev.busio.virtualwaypoints;

import dev.busio.virtualwaypoints.api.WaypointMode;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Six-row native inventory menu: real client mouse, with all item movement blocked.
 */
final class WaypointInventoryGui implements Listener {
    private static final int INVENTORY_SIZE = 54;
    private static final int PAGE_SIZE = 28;
    private static final int[] WAYPOINT_SLOTS = {
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25,
            28, 29, 30, 31, 32, 33, 34,
            37, 38, 39, 40, 41, 42, 43
    };

    private final WaypointService service;
    private final WaypointDialogs dialogs;

    WaypointInventoryGui(WaypointService service, WaypointDialogs dialogs) {
        this.service = service;
        this.dialogs = dialogs;
    }

    void open(Player player) {
        open(player, 0);
    }

    private void open(Player player, int requestedPage) {
        List<String> ids = service.personalIds(player);
        int pageCount = Math.max(1, (ids.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        int page = Math.max(0, Math.min(requestedPage, pageCount - 1));
        MenuHolder holder = new MenuHolder(page);
        Inventory inventory = Bukkit.createInventory(holder, INVENTORY_SIZE,
                Component.text("Waypoint Atlas", NamedTextColor.GOLD));
        holder.inventory = inventory;

        ItemStack filler = item(Material.GRAY_STAINED_GLASS_PANE,
                Component.text(" ", NamedTextColor.DARK_GRAY), List.of());
        for (int slot = 0; slot < INVENTORY_SIZE; slot++) inventory.setItem(slot, filler);

        inventory.setItem(4, item(Material.COMPASS,
                Component.text("WAYPOINT ATLAS", NamedTextColor.GOLD),
                List.of(
                        Component.text(player.getWorld().getName(), NamedTextColor.GRAY),
                        Component.text(ids.size() + " saved waypoint(s)", NamedTextColor.DARK_GRAY)
                )));

        int start = page * PAGE_SIZE;
        int end = Math.min(ids.size(), start + PAGE_SIZE);
        for (int index = start; index < end; index++) {
            String id = ids.get(index);
            WaypointService.PersonalWaypointView waypoint = service.personalWaypoint(player, id);
            if (waypoint == null) continue;
            int slot = WAYPOINT_SLOTS[index - start];
            inventory.setItem(slot, waypointItem(waypoint));
            holder.actions.put(slot, id);
        }

        inventory.setItem(45, item(page == 0 ? Material.GRAY_STAINED_GLASS_PANE : Material.ARROW,
                Component.text("← Previous page", page == 0 ? NamedTextColor.DARK_GRAY : NamedTextColor.YELLOW),
                List.of()));
        inventory.setItem(49, item(Material.WRITABLE_BOOK,
                Component.text("＋ Add waypoint", NamedTextColor.GREEN),
                List.of(Component.text("Opens waypoint details", NamedTextColor.GRAY))));
        inventory.setItem(50, item(Material.PAPER,
                Component.text("Page " + (page + 1) + " / " + pageCount, NamedTextColor.GOLD),
                List.of(Component.text("Up to " + PAGE_SIZE + " markers per page", NamedTextColor.GRAY))));
        inventory.setItem(53, item(page + 1 >= pageCount
                        ? Material.GRAY_STAINED_GLASS_PANE : Material.ARROW,
                Component.text("Next page →",
                        page + 1 >= pageCount ? NamedTextColor.DARK_GRAY : NamedTextColor.YELLOW),
                List.of()));

        player.openInventory(inventory);
    }

    private ItemStack waypointItem(WaypointService.PersonalWaypointView waypoint) {
        Material icon = waypoint.mode() == WaypointMode.PROJECTED ? Material.COMPASS : Material.FILLED_MAP;
        TextColor nameColor = TextColor.color(waypoint.style().textRgb());
        String coordinates = waypoint.target().getBlockX() + ", "
                + waypoint.target().getBlockY() + ", " + waypoint.target().getBlockZ();
        return item(icon, Component.text(waypoint.displayName(), nameColor), List.of(
                Component.text("⌖ " + coordinates, NamedTextColor.GRAY),
                Component.text("World: " + waypoint.target().getWorld().getName(), NamedTextColor.DARK_GRAY),
                Component.text(waypoint.mode() == WaypointMode.PROJECTED
                        ? "Projected marker" : "Marker at destination", NamedTextColor.YELLOW),
                Component.empty(),
                Component.text("Click to edit", NamedTextColor.GREEN)
        ));
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof MenuHolder holder)) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)
                || event.getClickedInventory() != event.getView().getTopInventory()) return;

        int slot = event.getRawSlot();
        String id = holder.actions.get(slot);
        if (id != null) {
            dialogs.edit(player, id);
            return;
        }
        if (slot == 49) {
            dialogs.createHere(player);
        } else if (slot == 45 && holder.page > 0) {
            open(player, holder.page - 1);
        } else if (slot == 53) {
            open(player, holder.page + 1);
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof MenuHolder) {
            event.setCancelled(true);
        }
    }

    private static ItemStack item(Material material, Component name, List<Component> lore) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        meta.displayName(name);
        meta.lore(lore);
        stack.setItemMeta(meta);
        return stack;
    }

    private static final class MenuHolder implements InventoryHolder {
        private final int page;
        private final Map<Integer, String> actions = new HashMap<>();
        private Inventory inventory;

        private MenuHolder(int page) {
            this.page = page;
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }
}
