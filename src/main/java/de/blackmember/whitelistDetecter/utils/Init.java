package de.blackmember.whitelistDetecter.utils;

import de.blackmember.whitelistDetecter.WhitelistDetecter;
import de.blackmember.whitelistDetecter.commands.WhitelistDetectorCommand;
import de.blackmember.whitelistDetecter.commands.WhitelistDetectorTabCompleter;
import de.blackmember.whitelistDetecter.listeners.WhitelistWebDashboardListener;
import org.bukkit.Bukkit;

public class Init {

    private final WhitelistDetecter plugin;
    private WhitelistWebDashboardListener dashboardListener;

    public Init(WhitelistDetecter plugin) {
        this.plugin = plugin;
    }

    public void initialize() {
        plugin.saveDefaultConfig();

        dashboardListener = new WhitelistWebDashboardListener(plugin);
        Bukkit.getPluginManager().registerEvents(dashboardListener, plugin);

        plugin.getCommand("whitelistdetector").setExecutor(new WhitelistDetectorCommand(plugin, dashboardListener));
        plugin.getCommand("whitelistdetector").setTabCompleter(new WhitelistDetectorTabCompleter());

        dashboardListener.startWebServer();
    }

    public void shutdown() {
        if (dashboardListener != null) {
            dashboardListener.stopWebServer();
        }
    }
}
