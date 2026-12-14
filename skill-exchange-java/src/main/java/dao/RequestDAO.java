package dao;

import db.DBConnection;
import model.RequestStatus;
import model.SkillRequest;
import util.TimeUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/** MEMBER B - all SQL for the requests table, including the three TRANSACTIONS. */
public class RequestDAO implements BaseDAO<SkillRequest> {

    // One query that also brings the names (JOIN) so the menu can print them directly.
    private static final String SELECT =
            "SELECT r.request_id, r.sender_id, r.receiver_id, r.wanted_skill_id, r.offered_skill_id, r.message, "
            + "r.status, r.created_at, r.responded_at, r.completed_at, "
            + "su.full_name AS sender_name, ru.full_name AS receiver_name, "
            + "ws.skill_name AS wanted_name, os.skill_name AS offered_name "
            + "FROM requests r "
            + "JOIN users su ON su.user_id = r.sender_id "
            + "JOIN users ru ON ru.user_id = r.receiver_id "
            + "LEFT JOIN skills ws ON ws.skill_id = r.wanted_skill_id "
            + "LEFT JOIN skills os ON os.skill_id = r.offered_skill_id ";

    private static SkillRequest mapRow(ResultSet rs) throws SQLException {
        SkillRequest r = new SkillRequest();
        r.setId(rs.getInt("request_id"));
        r.setSenderId(rs.getInt("sender_id"));
        r.setReceiverId(rs.getInt("receiver_id"));
        r.setWantedSkillId(rs.getInt("wanted_skill_id"));
        r.setOfferedSkillId(rs.getInt("offered_skill_id"));
        r.setMessage(rs.getString("message"));
        r.setStatus(RequestStatus.valueOf(rs.getString("status")));
        r.setCreatedAt(TimeUtil.toLdt(rs.getTimestamp("created_at")));
        r.setRespondedAt(TimeUtil.toLdt(rs.getTimestamp("responded_at")));
        r.setCompletedAt(TimeUtil.toLdt(rs.getTimestamp("completed_at")));
        r.setSenderName(rs.getString("sender_name"));
        r.setReceiverName(rs.getString("receiver_name"));
        r.setWantedSkill(rs.getString("wanted_name"));
        r.setOfferedSkill(rs.getString("offered_name"));
        return r;
    }

    // ---------------- BaseDAO ----------------
    @Override
    public int save(SkillRequest r) throws SQLException {
        String sql = "INSERT INTO requests (sender_id, receiver_id, wanted_skill_id, offered_skill_id, message) "
                + "VALUES (?,?,?,?,?)";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, r.getSenderId());
            ps.setInt(2, r.getReceiverId());
            ps.setInt(3, r.getWantedSkillId());
            ps.setInt(4, r.getOfferedSkillId());
            ps.setString(5, r.getMessage());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                return keys.next() ? keys.getInt(1) : -1;
            }
        }
    }

    @Override
    public SkillRequest findById(int id) throws SQLException {
        List<SkillRequest> list = run(SELECT + "WHERE r.request_id = ?", id);
        return list.isEmpty() ? null : list.get(0);
    }

    @Override
    public List<SkillRequest> findAll() throws SQLException {
        return run(SELECT + "ORDER BY r.created_at DESC");
    }

    @Override
    public boolean delete(int id) throws SQLException {
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement("DELETE FROM requests WHERE request_id = ?")) {
            ps.setInt(1, id);
            return ps.executeUpdate() > 0;
        }
    }

    // ---------------- lists for the menus ----------------
    public List<SkillRequest> findReceived(int userId, RequestStatus status) throws SQLException {
        return run(SELECT + "WHERE r.receiver_id = ? AND r.status = ? ORDER BY r.created_at DESC", userId, status.name());
    }

    public List<SkillRequest> findSent(int userId) throws SQLException {
        return run(SELECT + "WHERE r.sender_id = ? ORDER BY r.created_at DESC", userId);
    }

    /** ACCEPTED requests where the user is either side. */
    public List<SkillRequest> findActive(int userId) throws SQLException {
        return run(SELECT + "WHERE r.status = 'ACCEPTED' AND (r.sender_id = ? OR r.receiver_id = ?) "
                + "ORDER BY r.responded_at DESC", userId, userId);
    }

    /** COMPLETED exchanges the user has not reviewed yet. */
    public List<SkillRequest> findToReview(int userId) throws SQLException {
        return run(SELECT + "WHERE r.status = 'COMPLETED' AND (r.sender_id = ? OR r.receiver_id = ?) "
                + "AND NOT EXISTS (SELECT 1 FROM reviews rv WHERE rv.request_id = r.request_id AND rv.reviewer_id = ?) "
                + "ORDER BY r.completed_at DESC", userId, userId, userId);
    }

    public boolean existsOpen(int senderId, int receiverId, int wantedSkillId) throws SQLException {
        String sql = "SELECT COUNT(*) FROM requests WHERE sender_id = ? AND receiver_id = ? AND wanted_skill_id = ? "
                + "AND status IN ('PENDING','ACCEPTED')";
        try (Connection con = DBConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, senderId);
            ps.setInt(2, receiverId);
            ps.setInt(3, wantedSkillId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1) > 0;
            }
        }
    }

    // ---------------- simple status changes ----------------
    public boolean decline(int requestId, int receiverId) throws SQLException {
        return changeStatus("UPDATE requests SET status='DECLINED', responded_at=NOW() "
                + "WHERE request_id=? AND receiver_id=? AND status='PENDING'", requestId, receiverId);
    }

    public boolean cancel(int requestId, int senderId) throws SQLException {
        return changeStatus("UPDATE requests SET status='CANCELLED', responded_at=NOW() "
                + "WHERE request_id=? AND sender_id=? AND status='PENDING'", requestId, senderId);
    }

    private boolean changeStatus(String sql, int requestId, int userId) throws SQLException {
        try (Connection con = DBConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, requestId);
            ps.setInt(2, userId);
            return ps.executeUpdate() > 0;
        }
    }

    // ================= TRANSACTION 1: ACCEPT =================
    /**
     * Accept = 3 steps that must happen together:
     *   1) request becomes ACCEPTED   2) two rows in friends   3) notification for the sender.
     * If anything fails we rollback, so nothing is half-done.
     */
    public boolean accept(int requestId, int receiverId) throws SQLException {
        try (Connection con = DBConnection.getConnection()) {
            con.setAutoCommit(false);                       // start transaction
            try {
                int senderId = lockPendingSender(con, requestId, receiverId);
                if (senderId == -1) {                       // not found / not yours / already answered
                    con.rollback();
                    return false;
                }
                try (PreparedStatement ps = con.prepareStatement(
                        "UPDATE requests SET status='ACCEPTED', responded_at=NOW() WHERE request_id=?")) {
                    ps.setInt(1, requestId);
                    ps.executeUpdate();
                }
                try (PreparedStatement ps = con.prepareStatement(
                        "INSERT IGNORE INTO friends (user_id, friend_user_id, since) VALUES (?,?,CURDATE()), (?,?,CURDATE())")) {
                    ps.setInt(1, senderId);
                    ps.setInt(2, receiverId);
                    ps.setInt(3, receiverId);
                    ps.setInt(4, senderId);
                    ps.executeUpdate();
                }
                try (PreparedStatement ps = con.prepareStatement(
                        "INSERT INTO notifications (user_id, type, message) "
                        + "SELECT ?, 'ACCEPTED', CONCAT(full_name, ' accepted your request. Chat is now unlocked!') "
                        + "FROM users WHERE user_id = ?")) {
                    ps.setInt(1, senderId);
                    ps.setInt(2, receiverId);
                    ps.executeUpdate();
                }
                con.commit();                               // everything worked
                return true;
            } catch (SQLException e) {
                con.rollback();                             // something failed: undo all steps
                throw e;
            }
        }
    }

    private int lockPendingSender(Connection con, int requestId, int receiverId) throws SQLException {
        String sql = "SELECT sender_id FROM requests WHERE request_id=? AND receiver_id=? AND status='PENDING' FOR UPDATE";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, requestId);
            ps.setInt(2, receiverId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : -1;
            }
        }
    }

    // ================= TRANSACTION 2: COMPLETE =================
    /**
     * Complete = request becomes COMPLETED + 2 rows in skills_learned (both students learned something)
     * + a notification for both. All or nothing.
     */
    public boolean complete(int requestId, int userId) throws SQLException {
        try (Connection con = DBConnection.getConnection()) {
            con.setAutoCommit(false);
            try {
                int sender, receiver, wanted, offered;
                String sql = "SELECT sender_id, receiver_id, wanted_skill_id, offered_skill_id FROM requests "
                        + "WHERE request_id=? AND status='ACCEPTED' AND (sender_id=? OR receiver_id=?) FOR UPDATE";
                try (PreparedStatement ps = con.prepareStatement(sql)) {
                    ps.setInt(1, requestId);
                    ps.setInt(2, userId);
                    ps.setInt(3, userId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            con.rollback();
                            return false;
                        }
                        sender = rs.getInt(1);
                        receiver = rs.getInt(2);
                        wanted = rs.getInt(3);
                        offered = rs.getInt(4);
                    }
                }
                try (PreparedStatement ps = con.prepareStatement(
                        "UPDATE requests SET status='COMPLETED', completed_at=NOW() WHERE request_id=?")) {
                    ps.setInt(1, requestId);
                    ps.executeUpdate();
                }
                // sender learned the wanted skill from receiver; receiver learned the offered skill from sender
                String ins = "INSERT INTO skills_learned (request_id, learner_id, skill_id, taught_by, learned_on) "
                        + "VALUES (?,?,?,?,CURDATE()), (?,?,?,?,CURDATE())";
                try (PreparedStatement ps = con.prepareStatement(ins)) {
                    ps.setInt(1, requestId);
                    ps.setInt(2, sender);
                    ps.setInt(3, wanted);
                    ps.setInt(4, receiver);
                    ps.setInt(5, requestId);
                    ps.setInt(6, receiver);
                    ps.setInt(7, offered);
                    ps.setInt(8, sender);
                    ps.executeUpdate();
                }
                String note = "INSERT INTO notifications (user_id, type, message) VALUES (?, 'COMPLETED', ?), (?, 'COMPLETED', ?)";
                try (PreparedStatement ps = con.prepareStatement(note)) {
                    String text = "Exchange #" + requestId + " is complete. Please leave a review!";
                    ps.setInt(1, sender);
                    ps.setString(2, text);
                    ps.setInt(3, receiver);
                    ps.setString(4, text);
                    ps.executeUpdate();
                }
                con.commit();
                return true;
            } catch (SQLException e) {
                con.rollback();
                throw e;
            }
        }
    }

    // ================= TRANSACTION 3: EXPIRE (called by the scheduler thread) =================
    /** Pending requests older than `days` become EXPIRED and their senders are notified. Returns how many. */
    public int expireOld(int days) throws SQLException {
        try (Connection con = DBConnection.getConnection()) {
            con.setAutoCommit(false);
            try {
                String notify = "INSERT INTO notifications (user_id, type, message) "
                        + "SELECT sender_id, 'EXPIRED', CONCAT('Your request #', request_id, ' expired - no reply in ', ?, ' days') "
                        + "FROM requests WHERE status='PENDING' AND created_at < NOW() - INTERVAL ? DAY";
                try (PreparedStatement ps = con.prepareStatement(notify)) {
                    ps.setInt(1, days);
                    ps.setInt(2, days);
                    ps.executeUpdate();
                }
                int count;
                try (PreparedStatement ps = con.prepareStatement(
                        "UPDATE requests SET status='EXPIRED', responded_at=NOW() "
                        + "WHERE status='PENDING' AND created_at < NOW() - INTERVAL ? DAY")) {
                    ps.setInt(1, days);
                    count = ps.executeUpdate();
                }
                con.commit();
                return count;
            } catch (SQLException e) {
                con.rollback();
                throw e;
            }
        }
    }

    // ---------------- shared helper ----------------
    /** Runs a SELECT whose ? parameters are ints (the status string case is handled below). */
    private List<SkillRequest> run(String sql, Object... params) throws SQLException {
        List<SkillRequest> list = new ArrayList<>();
        try (Connection con = DBConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) {
                if (params[i] instanceof Integer) ps.setInt(i + 1, (Integer) params[i]);
                else ps.setString(i + 1, String.valueOf(params[i]));
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(mapRow(rs));
            }
        }
        return list;
    }
}
