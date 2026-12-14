package dao;

import db.DBConnection;
import model.Notification;
import util.TimeUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/** MEMBER C - notifications table. */
public class NotificationDAO {

    private static Notification mapRow(ResultSet rs) throws SQLException {
        Notification n = new Notification();
        n.setId(rs.getInt("notification_id"));
        n.setUserId(rs.getInt("user_id"));
        n.setType(rs.getString("type"));
        n.setMessage(rs.getString("message"));
        n.setRead(rs.getBoolean("is_read"));
        n.setCreatedAt(TimeUtil.toLdt(rs.getTimestamp("created_at")));
        return n;
    }

    public void add(int userId, String type, String message) throws SQLException {
        String sql = "INSERT INTO notifications (user_id, type, message) VALUES (?,?,?)";
        try (Connection con = DBConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, userId);
            ps.setString(2, type);
            ps.setString(3, message);
            ps.executeUpdate();
        }
    }

    public List<Notification> latest(int userId, int limit) throws SQLException {
        return list("SELECT * FROM notifications WHERE user_id = ? ORDER BY notification_id DESC LIMIT ?", userId, limit);
    }

    /** Notifications created after `lastId` (polled by the live-alert thread). */
    public List<Notification> newerThan(int userId, int lastId) throws SQLException {
        return list("SELECT * FROM notifications WHERE user_id = ? AND notification_id > ? ORDER BY notification_id",
                userId, lastId);
    }

    public int countUnread(int userId) throws SQLException {
        return single("SELECT COUNT(*) FROM notifications WHERE user_id = ? AND is_read = 0", userId);
    }

    public int maxId(int userId) throws SQLException {
        return single("SELECT COALESCE(MAX(notification_id), 0) FROM notifications WHERE user_id = ?", userId);
    }

    public int markAllRead(int userId) throws SQLException {
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement("UPDATE notifications SET is_read = 1 WHERE user_id = ? AND is_read = 0")) {
            ps.setInt(1, userId);
            return ps.executeUpdate();
        }
    }

    private List<Notification> list(String sql, int a, int b) throws SQLException {
        List<Notification> list = new ArrayList<>();
        try (Connection con = DBConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, a);
            ps.setInt(2, b);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(mapRow(rs));
            }
        }
        return list;
    }

    private int single(String sql, int userId) throws SQLException {
        try (Connection con = DBConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }
}
