package de.blackmember.whitelistDetecter.utils.database;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class DatabaseManager {

    private final String url, user, password;
    private Connection connection;

    public DatabaseManager(String url, String user, String password) {
        this.url = url;
        this.user = user;
        this.password = password;
    }

    public void connect() throws SQLException {
        if (connection == null || connection.isClosed()) {
            connection = DriverManager.getConnection(
                    "jdbc:mysql://localhost/" + url + "?useSSL=false&serverTimezone=UTC",
                    user, password);
        }
    }

    public void close() throws SQLException {
        if (connection != null && !connection.isClosed()) connection.close();
    }

    public void createTableIfNotExists() throws SQLException {
        String sql = "CREATE TABLE IF NOT EXISTS join_attempts (" +
                "id INT AUTO_INCREMENT PRIMARY KEY," +
                "playername VARCHAR(50)," +
                "ip VARCHAR(45)," +
                "status VARCHAR(50)," +
                "timestamp TIMESTAMP DEFAULT CURRENT_TIMESTAMP" +
                ")";
        try (Statement stmt = connection.createStatement()) {
            stmt.execute(sql);
        }
    }

    public void insertJoinAttempt(String playerName, String ip, String status, String time) throws SQLException {
        String sql = "INSERT INTO join_attempts (playername, ip, status) VALUES (?, ?, ?)";
        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setString(1, playerName);
            stmt.setString(2, ip);
            stmt.setString(3, status);
            stmt.executeUpdate();
        }
    }

    public List<String[]> getRecentJoinAttempts(int limit) throws SQLException {
        String sql = "SELECT playername, ip, status FROM join_attempts ORDER BY timestamp DESC LIMIT ?";
        List<String[]> list = new ArrayList<>();
        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setInt(1, limit);
            ResultSet rs = stmt.executeQuery();
            while (rs.next()) {
                list.add(new String[]{rs.getString("playername"), rs.getString("ip"), rs.getString("status")});
            }
        }
        return list;
    }

    public void deleteOldAttempts() throws SQLException {
        String sql = "DELETE FROM join_attempts WHERE timestamp < NOW() - INTERVAL 1 DAY";
        try (Statement stmt = connection.createStatement()) {
            stmt.executeUpdate(sql);
        }
    }
}
