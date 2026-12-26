package dev.busio.virtualwaypoints;

import dev.busio.virtualwaypoints.api.WaypointMode;
import dev.busio.virtualwaypoints.api.WaypointStyle;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.DialogInstancesProvider;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.action.DialogActionCallback;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.input.SingleOptionDialogInput;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.event.ClickCallback;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Native no-client-mod GUI. Resource-pack glyphs decorate the vanilla dialog;
 * the dialog itself remains the client's supported native screen.
 */
final class WaypointDialogs {
    private static final ClickCallback.Options CALLBACK_OPTIONS = ClickCallback.Options.builder()
            .uses(1).lifetime(Duration.ofMinutes(2)).build();
    private record Palette(String id, String label, int color) {}

    private final WaypointService service;
    private final DialogInstancesProvider dialogs = DialogInstancesProvider.instance();
    private final GlyphworkWaypointGui glyphworkGui;

    WaypointDialogs(Plugin plugin, WaypointService service) {
        this.service = service;
        this.glyphworkGui = new GlyphworkWaypointGui(service);
        plugin.getServer().getPluginManager().registerEvents(glyphworkGui, plugin);
    }

    void open(Player player) {
        glyphworkGui.open(player);
    }

    void createHere(Player player) {
        openCreate(player, player.getLocation(), null, null);
    }

    void edit(Player player, String id) {
        WaypointService.PersonalWaypointView waypoint = service.personalWaypoint(player, id);
        if (waypoint == null) {
            open(player);
            return;
        }
        openCreate(player, waypoint.target(), id, waypoint);
    }

    private void openCreate(Player player, Location initial, String existingId,
                            WaypointService.PersonalWaypointView existing) {
        List<DialogInput> inputs = new ArrayList<>();
        inputs.add(dialogs.textBuilder("name", Component.text("Waypoint name (optional)"))
                .initial(existing == null ? "" : existing.displayName()).maxLength(32).width(300).build());
        inputs.add(dialogs.textBuilder("world", Component.text("World name"))
                .initial(initial == null ? player.getWorld().getName() : initial.getWorld().getName())
                .maxLength(64).width(300).build());
        inputs.add(dialogs.textBuilder("x", Component.text("X coordinate"))
                .initial(initial == null ? "" : format(initial.getX())).maxLength(16).width(120).build());
        inputs.add(dialogs.textBuilder("y", Component.text("Y coordinate"))
                .initial(initial == null ? "" : format(initial.getY())).maxLength(16).width(120).build());
        inputs.add(dialogs.textBuilder("z", Component.text("Z coordinate"))
                .initial(initial == null ? "" : format(initial.getZ())).maxLength(16).width(120).build());
        inputs.add(options("mode", "Display mode", List.of(
                new Palette("projected", "Projected marker", 0),
                new Palette("world", "At real location", 0)),
                existing == null ? "projected" : existing.mode().name().toLowerCase(Locale.ROOT)));
        inputs.add(dialogs.textBuilder("text_color", Component.text("Text color · #RRGGBB"))
                .initial(formatTextColor(existing == null ? WaypointStyle.DEFAULT.textRgb()
                        : existing.style().textRgb()))
                .maxLength(7).width(180).build());
        inputs.add(dialogs.textBuilder("background", Component.text("Background · #AARRGGBB"))
                .initial(formatBackgroundColor(existing == null ? WaypointStyle.DEFAULT.backgroundArgb()
                        : existing.style().backgroundArgb()))
                .maxLength(9).width(180).build());

        Component body = Component.text("Leave the name blank to use coordinates. Choose custom text and background colors in hex.\n")
                .append(Component.text("Projected markers stay on-screen; world markers sit at the target.",
                        NamedTextColor.GRAY));
        ActionButton save = button(icon("\uE001", "Save waypoint"), callback((response, audience) -> {
            if (!(audience instanceof Player target)) return;
            try {
                String worldName = required(response.getText("world"), "Enter a world name.");
                var world = Bukkit.getWorld(worldName);
                if (world == null) throw new IllegalArgumentException("That world is not available on this server.");
                Location destination = new Location(world,
                        coordinate(response.getText("x")), coordinate(response.getText("y")),
                        coordinate(response.getText("z")));
                String name = response.getText("name");
                name = name == null || name.isBlank() ? automaticName(destination) : name.trim();
                String modeValue = required(response.getText("mode"), "Choose a display mode.");
                WaypointMode mode = WaypointMode.parse(modeValue);
                int textRgb = parseTextColor(response.getText("text_color"));
                int backgroundArgb = parseBackgroundColor(response.getText("background"));
                service.createPersonal(target, existingId == null ? idFor(target, name) : existingId,
                        name, destination, mode,
                        new WaypointStyle(textRgb, backgroundArgb));
                target.sendMessage(Component.text("Waypoint saved: " + name, NamedTextColor.GREEN));
                open(target);
            } catch (IllegalArgumentException exception) {
                target.sendMessage(Component.text(exception.getMessage(), NamedTextColor.RED));
                openCreate(target, initial, existingId, existing);
            }
        }));
        List<ActionButton> actions = new ArrayList<>();
        actions.add(save);
        if (existingId != null) {
            actions.add(button(Component.text("Remove waypoint", NamedTextColor.RED),
                    callback((response, audience) -> {
                        if (audience instanceof Player target) {
                            service.remove(target, existingId);
                            open(target);
                        }
                    })));
        }
        actions.add(button(Component.text("Back"), callback((response, audience) -> {
            if (audience instanceof Player target) open(target);
        })));
        player.showDialog(createDialog(existing == null ? "Create waypoint" : "Edit waypoint",
                body, inputs, actions, 2));
    }

    private Dialog createDialog(String title, Component body, List<DialogInput> inputs,
                                List<ActionButton> buttons, int columns) {
        DialogBase base = DialogBase.builder(Component.text(title))
                .externalTitle(Component.text("Virtual Waypoints · Survival map"))
                .canCloseWithEscape(true)
                .pause(false)
                .afterAction(DialogBase.DialogAfterAction.CLOSE)
                .body(List.of(dialogs.plainMessageDialogBody(body, 300)))
                .inputs(inputs)
                .build();
        DialogType type = dialogs.multiAction(buttons).columns(columns).build();
        return Dialog.create(factory -> factory.empty().base(base).type(type));
    }

    private ActionButton button(Component label, DialogAction action) {
        return dialogs.actionButtonBuilder(label).width(180).action(action).build();
    }

    private DialogAction callback(DialogActionCallback callback) {
        return dialogs.register(callback, CALLBACK_OPTIONS);
    }

    private SingleOptionDialogInput options(String key, String title, List<Palette> values, String initial) {
        List<SingleOptionDialogInput.OptionEntry> entries = values.stream()
                .map(value -> dialogs.singleOptionEntry(value.id(), Component.text(value.label()),
                        value.id().equals(initial)))
                .toList();
        return dialogs.singleOptionBuilder(key, Component.text(title), entries)
                .width(300).labelVisible(true).build();
    }

    private static Component icon(String glyph, String label) {
        return Component.text(glyph).font(Key.key("virtualwaypoints", "ui"))
                .append(Component.text("  " + label).font(Key.key("minecraft", "default")));
    }

    static int parseTextColor(String input) {
        return parseHex(input, 6, "Text color must use #RRGGBB, for example #FFF2C2.");
    }

    static int parseBackgroundColor(String input) {
        return parseHex(input, 8, "Background must use #AARRGGBB, for example #A0243026.");
    }

    static String formatTextColor(int color) {
        return String.format(Locale.ROOT, "#%06X", color & 0xFFFFFF);
    }

    static String formatBackgroundColor(int color) {
        return String.format(Locale.ROOT, "#%08X", color);
    }

    private static int parseHex(String input, int digits, String error) {
        if (input == null) throw new IllegalArgumentException(error);
        String hex = input.trim();
        if (hex.startsWith("#")) hex = hex.substring(1);
        if (hex.length() != digits || !hex.matches("[0-9a-fA-F]+")) {
            throw new IllegalArgumentException(error);
        }
        try {
            long parsed = Long.parseLong(hex, 16);
            return digits == 6 ? (int) parsed : (int) (parsed & 0xFFFFFFFFL);
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException(error);
        }
    }

    private static String required(String value, String message) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException(message);
        return value.trim();
    }

    static double coordinate(String input) {
        try {
            double value = Double.parseDouble(required(input, "Enter all three coordinates."));
            if (!Double.isFinite(value) || Math.abs(value) > 30_000_000) {
                throw new IllegalArgumentException("Coordinates must be within world limits.");
            }
            return value;
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Coordinates must be valid numbers.");
        }
    }

    private static String format(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }

    private static String automaticName(Location target) {
        return "Waypoint " + target.getBlockX() + ", " + target.getBlockY() + ", " + target.getBlockZ();
    }

    private String idFor(Player player, String displayName) {
        String base = displayName.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9._-]+", "-")
                .replaceAll("^-+|-+$", "");
        if (base.isBlank()) base = "waypoint";
        if (base.length() > 48) base = base.substring(0, 48);
        String id = base;
        int suffix = 2;
        while (service.contains(player, id)) {
            String tail = "-" + suffix++;
            id = base.substring(0, Math.min(base.length(), 64 - tail.length())) + tail;
        }
        return id;
    }
}
