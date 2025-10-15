package de.blackmember.whitelistDetecter.commands;

import de.blackmember.whitelistDetecter.WhitelistDetecter;
import de.blackmember.whitelistDetecter.listeners.WhitelistWebDashboardListener;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class WhitelistDetectorCommand implements CommandExecutor {

    private final WhitelistDetecter plugin;
    private final WhitelistWebDashboardListener listener;

    public WhitelistDetectorCommand(WhitelistDetecter plugin, WhitelistWebDashboardListener listener) {
        this.plugin = plugin;
        this.listener = listener;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage("§cNur Spieler können diesen Command nutzen.");
            return true;
        }

        Player player = (Player) sender;

        if (!player.hasPermission("Whitelist.getNotWhitelistedPlayers")) {
            player.sendMessage("§cDu hast keine Berechtigung dafür.");
            return true;
        }

        if (args.length != 1 || (!args[0].equalsIgnoreCase("enable") && !args[0].equalsIgnoreCase("disable"))) {
            player.sendMessage("§eBenutzung: /whitelistdetector <enable|disable>");
            return true;
        }

        boolean enable = args[0].equalsIgnoreCase("enable");
        listener.setNotification(player.getUniqueId(), enable);

        player.sendMessage("§aWhitelist-Notifikationen sind jetzt " + (enable ? "aktiviert" : "deaktiviert") + ".");
        return true;
    }
}
