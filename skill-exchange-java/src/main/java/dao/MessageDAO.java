package dao;

import db.DBConnection;
import exception.ChatLockedException;
import model.Message;
import util.TimeUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/** MEMBER C - messages table. Chat only works between friends (= after a request was accepted). */
public class MessageDAO {
    private final FriendDAO friendDAO = new FriendDAO();

    private static Message mapRow(ResultSet rs) throws SQLException {
        Message m = new Message();
        m.setId(rs.getInt("message_id"));
        m.setSenderId(rs.getInt("sender_id"));
        m.setReceiverId(rs.getInt("receiver_id"));
        m.setSenderName(rs.getString("full_name"));
        m.setText(rs.getString("message_text"));
        m.setSentAt(TimeUtil.toLdt(rs.getTimestamp("sent_at")));
        m.setRead(rs.getBoolean("is_read"));
        return m;
    }

    /** The chat rule lives here: no friendship, no message. */
    public void send(int from, int to, String text) throws SQLException, ChatLockedException {
        if (!friendDAO.areFriends(from, to)) {
            throw new ChatLockedException("Chat is locked. It opens only after your request is accepted.");
        }
        String sql = "INSERT INTO messages (sender_id, receiver_id, message_text) VALUES (?,?,?)";
        try (Connection con = DBConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, from);
            ps.setInt(2, to);
            ps.setString(3, text);
            ps.executeUpdate();
        }
    }

    /** Last `limit` messages between two students, oldest first. */
    public List<Message> conversation(int a, int b, int limit) throws SQLException {
        String sql = "SELECT * FROM (SELECT m.message_id, m.sender_id, m.receiver_id, u.full_name, m.message_text, "
                + "m.sent_at, m.is_read FROM messages m JOIN users u ON u.user_id = m.sender_id "
                + "WHERE (m.sender_id = ? AND m.receiver_id = ?) OR (m.sender_id = ? AND m.receiver_id = ?) "
                + "ORDER BY m.sent_at DESC, m.message_id DESC LIMIT ?) t ORDER BY t.sent_at, t.message_id";
        List<Message> list = new ArrayList<>();
        try (Connection con = DBConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, a);
            ps.setInt(2, b);
            ps.setInt(3, b);
            ps.setInt(4, a);
            ps.setInt(5, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(mapRow(rs));
            }
        }
        return list;
    }

    /** Marks everything `from` sent to `me` as read. */
    public int markRead(int me, int from) throws SQLException {
        String sql = "UPDATE messages SET is_read = 1 WHERE receiver_id = ? AND sender_id = ? AND is_read = 0";
        try (Connection con = DBConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, me);
            ps.setInt(2, from);
            return ps.executeUpdate();
        }
    }

    public int unreadCount(int userId) throws SQLException {
        return count("SELECT COUNT(*) FROM messages WHERE receiver_id = ? AND is_read = 0", userId);
    }

    public int countSentBy(int userId) throws SQLException {
        return count("SELECT COUNT(*) FROM messages WHERE sender_id = ?", userId);
    }

    /** Highest message id addressed to this user (0 if none). The live-alert thread starts from here. */
    public int maxIdFor(int userId) throws SQLException {
        return count("SELECT COALESCE(MAX(message_id), 0) FROM messages WHERE receiver_id = ?", userId);
    }

    /** Messages that arrived after `lastId` (polled by the live-alert thread). */
    public List<Message> newerThan(int userId, int lastId) throws SQLException {
        String sql = "SELECT m.message_id, m.sender_id, m.receiver_id, u.full_name, m.message_text, m.sent_at, m.is_read "
                + "FROM messages m JOIN users u ON u.user_id = m.sender_id "
                + "WHERE m.receiver_id = ? AND m.message_id > ? ORDER BY m.message_id";
        List<Message> list = new ArrayList<>();
        try (Connection con = DBConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, userId);
            ps.setInt(2, lastId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(mapRow(rs));
            }
        }
        return list;
    }

    private int count(String sql, int userId) throws SQLException {
        try (Connection con = DBConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }
}
