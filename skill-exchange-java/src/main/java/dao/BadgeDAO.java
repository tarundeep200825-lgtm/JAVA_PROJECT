package dao;

import db.DBConnection;
import model.Badge;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** MEMBER C - badges and user_badges tables. */
public class BadgeDAO implements BaseDAO<Badge> {

    private static Badge mapRow(ResultSet rs) throws SQLException {
        Badge b = new Badge();
        b.setId(rs.getInt("badge_id"));
        b.setName(rs.getString("badge_name"));
        b.setDescription(rs.getString("description"));
        b.setRule(rs.getString("rule_text"));
        return b;
    }

    @Override
    public int save(Badge b) throws SQLException {
        String sql = "INSERT INTO badges (badge_name, description, rule_text) VALUES (?,?,?)";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, b.getName());
            ps.setString(2, b.getDescription());
            ps.setString(3, b.getRule());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                return keys.next() ? keys.getInt(1) : -1;
            }
        }
    }

    @Override
    public Badge findById(int id) throws SQLException {
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement("SELECT * FROM badges WHERE badge_id = ?")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRow(rs) : null;
            }
        }
    }

    @Override
    public List<Badge> findAll() throws SQLException {
        List<Badge> list = new ArrayList<>();
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement("SELECT * FROM badges ORDER BY badge_id");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) list.add(mapRow(rs));
        }
        return list;
    }

    @Override
    public boolean delete(int id) throws SQLException {
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement("DELETE FROM badges WHERE badge_id = ?")) {
            ps.setInt(1, id);
            return ps.executeUpdate() > 0;
        }
    }

    /** INSERT IGNORE + UNIQUE(user_id, badge_id): returns true only when the badge is NEW for this student. */
    public boolean award(int userId, int badgeId) throws SQLException {
        String sql = "INSERT IGNORE INTO user_badges (user_id, badge_id, earned_on) VALUES (?, ?, CURDATE())";
        try (Connection con = DBConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, userId);
            ps.setInt(2, badgeId);
            return ps.executeUpdate() > 0;
        }
    }

    public List<Badge> badgesOf(int userId) throws SQLException {
        String sql = "SELECT b.* FROM badges b JOIN user_badges ub ON ub.badge_id = b.badge_id "
                + "WHERE ub.user_id = ? ORDER BY ub.earned_on, b.badge_id";
        List<Badge> list = new ArrayList<>();
        try (Connection con = DBConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(mapRow(rs));
            }
        }
        return list;
    }

    /** userId -> number of badges (for the leaderboard). */
    public Map<Integer, Integer> badgeCounts() throws SQLException {
        Map<Integer, Integer> map = new HashMap<>();
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement("SELECT user_id, COUNT(*) FROM user_badges GROUP BY user_id");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) map.put(rs.getInt(1), rs.getInt(2));
        }
        return map;
    }
}
