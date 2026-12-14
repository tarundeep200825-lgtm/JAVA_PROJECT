package dao;

import db.DBConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** MEMBER B - skills_learned table (history of completed exchanges). */
public class LearnedDAO {

    /** Rows of {skill, taught by, date} for everything this student learned. */
    public List<String[]> learnedBy(int userId) throws SQLException {
        String sql = "SELECT s.skill_name, t.full_name, sl.learned_on FROM skills_learned sl "
                + "JOIN skills s ON s.skill_id = sl.skill_id JOIN users t ON t.user_id = sl.taught_by "
                + "WHERE sl.learner_id = ? ORDER BY sl.learned_on DESC";
        return rows(sql, userId);
    }

    /** Rows of {skill, taught to, date} for everything this student taught. */
    public List<String[]> taughtBy(int userId) throws SQLException {
        String sql = "SELECT s.skill_name, l.full_name, sl.learned_on FROM skills_learned sl "
                + "JOIN skills s ON s.skill_id = sl.skill_id JOIN users l ON l.user_id = sl.learner_id "
                + "WHERE sl.taught_by = ? ORDER BY sl.learned_on DESC";
        return rows(sql, userId);
    }

    public int countLearned(int userId) throws SQLException {
        return count("SELECT COUNT(*) FROM skills_learned WHERE learner_id = ?", userId);
    }

    public int countTaught(int userId) throws SQLException {
        return count("SELECT COUNT(*) FROM skills_learned WHERE taught_by = ?", userId);
    }

    /** userId -> number of skills learned + taught (one query for everybody, used by the leaderboard). */
    public Map<Integer, Integer> exchangesPerUser() throws SQLException {
        String sql = "SELECT uid, COUNT(*) FROM (SELECT learner_id AS uid FROM skills_learned "
                + "UNION ALL SELECT taught_by FROM skills_learned) t GROUP BY uid";
        Map<Integer, Integer> map = new HashMap<>();
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) map.put(rs.getInt(1), rs.getInt(2));
        }
        return map;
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

    private List<String[]> rows(String sql, int userId) throws SQLException {
        List<String[]> list = new ArrayList<>();
        try (Connection con = DBConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(new String[]{rs.getString(1), rs.getString(2), String.valueOf(rs.getDate(3))});
            }
        }
        return list;
    }
}
