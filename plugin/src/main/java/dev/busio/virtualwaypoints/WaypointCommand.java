package dev.busio.virtualwaypoints;

import dev.busio.virtualwaypoints.api.WaypointFeature;
import dev.busio.virtualwaypoints.api.WaypointMode;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class WaypointCommand implements CommandExecutor, TabCompleter {
    private final WaypointService service;
    private final WaypointDialogs dialogs;

    public WaypointCommand(WaypointService service, WaypointDialogs dialogs) {
        this.service = service;
        this.dialogs = dialogs;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        return run(sender, args);
    }

    private boolean run(CommandSender sender, String[] args) {
        if (args.length == 0) return gui(sender);
        return switch (args[0].toLowerCase(Locale.ROOT)) {
            case "gui", "menu", "list" -> gui(sender);
            case "load" -> load(sender, args);
            case "create" -> create(sender, args);
            case "mode" -> mode(sender, args);
            case "distance" -> distance(sender, args);
            case "update" -> update(sender, args);
            case "teleportduration" -> teleportDuration(sender, args);
            case "remove" -> remove(sender, args);
            case "clear" -> clear(sender, args);
            default -> usage(sender);
        };
    }

    private boolean gui(CommandSender sender) {
        if (!(sender instanceof Player player)) return playerOnly(sender);
        dialogs.open(player);
        return true;
    }

    private boolean load(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) return playerOnly(sender);
        if (args.length != 2) {
            sender.sendMessage(Component.text("/wp load <player>", NamedTextColor.YELLOW));
            return true;
        }
        if (player.getName().equalsIgnoreCase(args[1])) {
            service.showOwnWaypoints(player);
            sender.sendMessage(Component.text("Showing your own waypoints.", NamedTextColor.GREEN));
            return true;
        }
        if (!service.allowFeature(player, WaypointFeature.LOAD)) return true;

        OfflinePlayer owner = Bukkit.getPlayerExact(args[1]);
        if (owner == null) owner = Bukkit.getOfflinePlayerIfCached(args[1]);
        if (owner == null) {
            sender.sendMessage(Component.text("Player not found: " + args[1], NamedTextColor.RED));
            return true;
        }
        try {
            int count = service.loadWaypoints(player, owner);
            if (count == 0) {
                sender.sendMessage(Component.text(args[1] + " has no personal waypoints.", NamedTextColor.YELLOW));
            } else {
                sender.sendMessage(Component.text("Loaded " + count + " waypoint(s) from "
                        + args[1] + " until logout.", NamedTextColor.GREEN));
            }
        } catch (SecurityException exception) {
            sender.sendMessage(Component.text(exception.getMessage(), NamedTextColor.RED));
        } catch (IOException exception) {
            sender.sendMessage(Component.text("Could not load waypoints for " + args[1] + ".", NamedTextColor.RED));
        }
        return true;
    }

    private boolean create(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) return playerOnly(sender);
        if (args.length != 5 || !args[1].matches("[A-Za-z0-9._-]{1,32}")) return usage(sender);
        try {
            Location target = new Location(player.getWorld(),
                    coordinate(args[2]), coordinate(args[3]), coordinate(args[4]));
            service.create(player, args[1], target);
            sender.sendMessage(Component.text("Created waypoint " + args[1] + " (PROJECTED).",
                    NamedTextColor.GREEN));
        } catch (NumberFormatException exception) {
            sender.sendMessage(Component.text("Coordinates must be numbers.", NamedTextColor.RED));
        } catch (IllegalArgumentException exception) {
            sender.sendMessage(Component.text(exception.getMessage(), NamedTextColor.RED));
        }
        return true;
    }

    private boolean mode(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) return playerOnly(sender);
        if (args.length != 3) return usage(sender);
        if (!service.allowFeature(player, WaypointFeature.EDIT)) return true;
        try {
            WaypointMode mode = WaypointMode.parse(args[2]);
            if (!service.setMode(player, args[1], mode)) {
                sender.sendMessage(Component.text("Waypoint not found: " + args[1], NamedTextColor.RED));
                return true;
            }
            sender.sendMessage(Component.text("Waypoint mode: " + mode, NamedTextColor.GREEN));
        } catch (IllegalArgumentException exception) {
            sender.sendMessage(Component.text("Mode must be world or projected.", NamedTextColor.RED));
        }
        return true;
    }

    private String distanceDescription(CommandSender sender) {
        double configured = service.projectionDistance();
        if (sender instanceof Player player) {
            double effective = service.projectionDistance(player);
            if (effective < configured) {
                return configured + " blocks (your view distance limits projection to " + effective + " blocks).";
            }
        }
        return configured + " blocks.";
    }

    private boolean distance(CommandSender sender, String[] args) {
        if (args.length == 1) {
            sender.sendMessage(Component.text("Projection distance: " + distanceDescription(sender), NamedTextColor.YELLOW));
            return true;
        }
        if (args.length != 2) return usage(sender);
        if (sender instanceof Player player && !service.allowFeature(player, WaypointFeature.SETTINGS)) return true;
        try {
            service.projectionDistance(Double.parseDouble(args[1]));
            sender.sendMessage(Component.text("Projection distance set to " + distanceDescription(sender), NamedTextColor.GREEN));
        } catch (IllegalArgumentException exception) {
            sender.sendMessage(Component.text("Distance must be a number from 1 to 256.", NamedTextColor.RED));
        }
        return true;
    }

    private boolean update(CommandSender sender, String[] args) {
        if (args.length == 1) {
            sender.sendMessage(Component.text("Update interval: every " + service.updateTicks()
                    + " tick(s).", NamedTextColor.YELLOW));
            return true;
        }
        if (args.length != 2) return usage(sender);
        if (sender instanceof Player player && !service.allowFeature(player, WaypointFeature.SETTINGS)) return true;
        try {
            service.updateTicks(Integer.parseInt(args[1]));
            sender.sendMessage(Component.text("Update interval set to every " + service.updateTicks()
                    + " tick(s).", NamedTextColor.GREEN));
        } catch (IllegalArgumentException exception) {
            sender.sendMessage(Component.text("Update interval must be from 1 to 20 ticks.", NamedTextColor.RED));
        }
        return true;
    }

    private boolean teleportDuration(CommandSender sender, String[] args) {
        if (args.length == 1) {
            sender.sendMessage(Component.text("Teleport duration: " + service.teleportDuration()
                    + " tick(s).", NamedTextColor.YELLOW));
            return true;
        }
        if (args.length != 2) return usage(sender);
        if (sender instanceof Player player && !service.allowFeature(player, WaypointFeature.SETTINGS)) return true;
        try {
            service.teleportDuration(Integer.parseInt(args[1]));
            sender.sendMessage(Component.text("Teleport duration set to " + service.teleportDuration()
                    + " tick(s).", NamedTextColor.GREEN));
        } catch (IllegalArgumentException exception) {
            sender.sendMessage(Component.text("Teleport duration must be 0 or 1 tick.", NamedTextColor.RED));
        }
        return true;
    }

    private boolean remove(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) return playerOnly(sender);
        if (args.length != 2) return usage(sender);
        if (!service.allowFeature(player, WaypointFeature.DELETE)) return true;
        boolean removed = service.remove(player, args[1]);
        sender.sendMessage(Component.text(removed ? "Removed waypoint " + args[1] + "."
                : "Waypoint not found: " + args[1], removed ? NamedTextColor.GREEN : NamedTextColor.RED));
        return true;
    }

    private boolean clear(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) return playerOnly(sender);
        if (args.length != 1) return usage(sender);
        if (!service.allowFeature(player, WaypointFeature.DELETE)) return true;
        sender.sendMessage(Component.text("Removed " + service.clear(player) + " waypoint(s).",
                NamedTextColor.GREEN));
        return true;
    }

    private static double coordinate(String input) {
        double value = Double.parseDouble(input);
        if (!Double.isFinite(value) || Math.abs(value) > 30_000_000) {
            throw new IllegalArgumentException("Coordinates must be within world limits.");
        }
        return value;
    }

    private static boolean playerOnly(CommandSender sender) {
        sender.sendMessage(Component.text("Only players can use this subcommand.", NamedTextColor.RED));
        return true;
    }

    private static boolean usage(CommandSender sender) {
        sender.sendMessage(Component.text("/wp load <player>", NamedTextColor.YELLOW));
        sender.sendMessage(Component.text("/waypoint create <id> <x> <y> <z>", NamedTextColor.YELLOW));
        sender.sendMessage(Component.text("/waypoint mode <id> <world|projected>", NamedTextColor.YELLOW));
        sender.sendMessage(Component.text("/waypoint distance [blocks] · /waypoint update [ticks]",
                NamedTextColor.YELLOW));
        sender.sendMessage(Component.text("/waypoint teleportduration [0|1]", NamedTextColor.YELLOW));
        sender.sendMessage(Component.text("/waypoint remove <id> · /waypoint clear", NamedTextColor.YELLOW));
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        return suggest(sender, args);
    }

    private List<String> suggest(CommandSender sender, String[] args) {
        if (args.length == 1) {
            List<String> commands = new ArrayList<>(List.of("gui", "create", "mode", "distance", "update",
                    "teleportduration", "remove", "clear"));
            if (sender instanceof Player player && !service.isFeatureBlocked(player, WaypointFeature.LOAD)) {
                commands.add("load");
            }
            return prefix(commands, args[0]);
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("load") && sender instanceof Player player) {
            if (service.isFeatureBlocked(player, WaypointFeature.LOAD)) return List.of();
            return prefix(Bukkit.getOnlinePlayers().stream().filter(player::canSee)
                    .map(Player::getName).sorted(String.CASE_INSENSITIVE_ORDER).toList(), args[1]);
        }
        if (args.length == 2 && sender instanceof Player player
                && (args[0].equalsIgnoreCase("mode") || args[0].equalsIgnoreCase("remove"))) {
            return prefix(service.ids(player), args[1]);
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("mode")) {
            return prefix(List.of("world", "projected"), args[2]);
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("teleportduration")) {
            return prefix(List.of("0", "1"), args[1]);
        }
        return List.of();
    }

    private static List<String> prefix(List<String> values, String prefix) {
        String normalized = prefix.toLowerCase(Locale.ROOT);
        List<String> matches = new ArrayList<>();
        for (String value : values) {
            if (value.toLowerCase(Locale.ROOT).startsWith(normalized)) matches.add(value);
        }
        return matches;
    }
}
