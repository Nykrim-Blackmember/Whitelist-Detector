package de.blackmember.whitelistDetecter.listeners;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import de.blackmember.whitelistDetecter.WhitelistDetecter;
import de.blackmember.whitelistDetecter.utils.database.DatabaseManager;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.scheduler.BukkitRunnable;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

public class WhitelistWebDashboardListener implements Listener {

    private final WhitelistDetecter plugin;
    private final Set<UUID> enabledPlayers = new HashSet<>();
    private final DatabaseManager db;
    private HttpServer server;

    private final String dashboardUser;
    private final String dashboardPass;

    private final DateTimeFormatter timeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss");

    public WhitelistWebDashboardListener(WhitelistDetecter plugin) {
        this.plugin = plugin;

        if (plugin.getConfig().contains("notifications")) {
            List<String> uuids = plugin.getConfig().getStringList("notifications");
            for (String s : uuids) {
                try {
                    enabledPlayers.add(UUID.fromString(s));
                } catch (Exception ignored) {}
            }
        }

        dashboardUser = plugin.getConfig().getString("dashboard.username", "");
        dashboardPass = plugin.getConfig().getString("dashboard.password", "");

        String url = plugin.getConfig().getString("database.url", "");
        String user = plugin.getConfig().getString("database.user", "");
        String password = plugin.getConfig().getString("database.password", "");

        db = new DatabaseManager(url, user, password);

        try {
            db.connect();
            db.createTableIfNotExists();
        } catch (SQLException e) {
            e.printStackTrace();
            Bukkit.getLogger().warning("[WhitelistDashboard] Konnte DB nicht verbinden!");
        }

        // Task zum täglichen Löschen alter Einträge um Mitternacht
        new BukkitRunnable() {
            @Override
            public void run() {
                Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
                    try {
                        db.deleteOldAttempts();
                        Bukkit.getLogger().info("[WhitelistDashboard] Alle Whitelist-Logindaten wurden gelöscht!");
                    } catch (SQLException e) {
                        e.printStackTrace();
                    }
                });
            }
        }.runTaskTimer(plugin, getTicksUntilMidnight(), 24 * 60 * 60 * 20L);
    }

    private long getTicksUntilMidnight() {
        var now = java.time.LocalTime.now();
        long secondsUntilMidnight = 24 * 3600 - now.toSecondOfDay();
        return secondsUntilMidnight * 20;
    }

    @EventHandler
    public void onAsyncPreLogin(AsyncPlayerPreLoginEvent event) {
        String name = event.getName();
        String ip = event.getAddress().getHostAddress();
        OfflinePlayer op = Bukkit.getOfflinePlayer(name);
        boolean whitelisted = op.isWhitelisted();
        boolean whitelistEnabled = Bukkit.hasWhitelist();

        String status;
        if (!whitelistEnabled) {
            status = "⚪ Whitelist deaktiviert";
        } else if (whitelisted) {
            status = "✅ Whitelisted";
        } else {
            status = "❌ Not Whitelisted";
        }

        String time = LocalDateTime.now().format(timeFormatter);

        // DB-Eintrag asynchron
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            try {
                db.insertJoinAttempt(name, ip, status, time);
            } catch (SQLException e) {
                e.printStackTrace();
            }
        });

        // Nachrichten nur senden, wenn Whitelist aktiv
        if (whitelistEnabled && !whitelisted) {
            Bukkit.getScheduler().runTask(plugin, () -> {
                for (UUID uuid : enabledPlayers) {
                    Player p = Bukkit.getPlayer(uuid);
                    if (p != null && p.hasPermission("Whitelist.getNotWhitelistedPlayers")) {
                        p.sendMessage("§c[WhitelistDetector] " + name + " versucht zu joinen, ist aber nicht auf der Whitelist!");
                    }
                }
            });

            event.disallow(AsyncPlayerPreLoginEvent.Result.KICK_WHITELIST, "§cDu stehst nicht auf der Whitelist!");
        }
    }

    public void setNotification(UUID uuid, boolean enabled) {
        if (enabled) enabledPlayers.add(uuid);
        else enabledPlayers.remove(uuid);

        List<String> list = new ArrayList<>();
        for (UUID u : enabledPlayers) list.add(u.toString());
        plugin.getConfig().set("notifications", list);
        plugin.saveConfig();
    }

    public boolean isEnabled(UUID uuid) {
        return enabledPlayers.contains(uuid);
    }

    public void startWebServer() {
        try {
            server = HttpServer.create(new InetSocketAddress("0.0.0.0", 8081), 0);
            server.createContext("/", new DashboardHandler());
            server.setExecutor(null);
            server.start();
            Bukkit.getLogger().info("[WhitelistDashboard] Web-Dashboard läuft auf http://<Server-IP>:8081");
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public void stopWebServer() {
        if (server != null) server.stop(0);
    }

    private class DashboardHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            String auth = exchange.getRequestHeaders().getFirst("Authorization");
            if (auth == null || !checkAuth(auth)) {
                exchange.getResponseHeaders().set("WWW-Authenticate", "Basic realm=\"WhitelistDashboard\"");
                exchange.sendResponseHeaders(401, -1);
                return;
            }

            StringBuilder html = new StringBuilder();
            html.append("<html><head><meta charset='UTF-8'><title>Whitelist Dashboard</title>");
            html.append("<style>");
            html.append("body{font-family:sans-serif;background:#111;color:#eee;text-align:center;}");
            html.append("table{margin:auto;border-collapse:collapse;width:90%;}");
            html.append("th,td{border:1px solid #444;padding:8px;}");
            html.append("th{background:#222;}");
            html.append("tr:nth-child(even){background:#1a1a1a;}");
            html.append("tr:nth-child(odd){background:#161616;}");
            html.append("</style>");
            html.append("<meta http-equiv='refresh' content='5'>");
            html.append("</head><body>");
            html.append("<h1>Whitelist Join-Versuche</h1>");
            html.append("<table><tr><th>Spielername</th><th>IP-Adresse</th><th>Status</th><th>Zeit</th></tr>");

            try {
                List<String[]> entries = db.getRecentJoinAttempts(100);
                Collections.reverse(entries);
                for (String[] entry : entries) {
                    html.append("<tr>");
                    html.append("<td>").append(entry[0]).append("</td>");
                    html.append("<td>").append(entry[1]).append("</td>");
                    html.append("<td>").append(entry[2]).append("</td>");
                    html.append("<td>").append(entry[3]).append("</td>"); // Uhrzeit
                    html.append("</tr>");
                }
            } catch (SQLException e) {
                html.append("<tr><td colspan='4' style='color:red;'>Fehler beim Laden der Daten: ")
                        .append(e.getMessage())
                        .append("</td></tr>");
                e.printStackTrace();
            }

            html.append("</table>");
            html.append("<p style='margin-top:20px;color:gray;'>Automatisch aktualisiert alle 5 Sekunden</p>");
            html.append("</body></html>");

            byte[] response = html.toString().getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "text/html; charset=UTF-8");
            exchange.sendResponseHeaders(200, response.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(response);
            }
        }

        private boolean checkAuth(String authHeader) {
            if (!authHeader.startsWith("Basic ")) return false;
            String base64 = authHeader.substring(6);
            String decoded = new String(Base64.getDecoder().decode(base64), StandardCharsets.UTF_8);
            String[] parts = decoded.split(":", 2);
            return parts.length == 2 && parts[0].equals(dashboardUser) && parts[1].equals(dashboardPass);
        }
    }
}
