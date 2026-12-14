package dao;

import db.DBConnection;
import model.SkillType;
import model.UserSkill;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/** MEMBER A - which student TEACHes / wants to LEARN which skill (user_skills table). */
public class UserSkillDAO {

    private static final String SELECT = "SELECT us.user_skill_id, us.user_id, us.skill_id, s.skill_name, "
            + "us.skill_type, us.level, us.description FROM user_skills us JOIN skills s ON s.skill_id = us.skill_id ";

    private static UserSkill mapRow(ResultSet rs) throws SQLException {
        UserSkill u = new UserSkill();
        u.setId(rs.getInt("user_skill_id"));
        u.setUserId(rs.getInt("user_id"));
        u.setSkillId(rs.getInt("skill_id"));
        u.setSkillName(rs.getString("skill_name"));
        u.setType(SkillType.valueOf(rs.getString("skill_type")));
        u.setLevel(rs.getString("level"));
        u.setDescription(rs.getString("description"));
        return u;
    }

    /** INSERT IGNORE skips silently if the same (user, skill, type) already exists. */
    public boolean add(int userId, int skillId, SkillType type, String level, String description) throws SQLException {
        String sql = "INSERT IGNORE INTO user_skills (user_id, skill_id, skill_type, level, description) VALUES (?,?,?,?,?)";
        try (Connection con = DBConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, userId);
            ps.setInt(2, skillId);
            ps.setString(3, type.name());
            ps.setString(4, level);
            ps.setString(5, description);
            return ps.executeUpdate() > 0;
        }
    }

    public boolean remove(int userId, int skillId, SkillType type) throws SQLException {
        String sql = "DELETE FROM user_skills WHERE user_id = ? AND skill_id = ? AND skill_type = ?";
        try (Connection con = DBConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, userId);
            ps.setInt(2, skillId);
            ps.setString(3, type.name());
            return ps.executeUpdate() > 0;
        }
    }

    public List<UserSkill> listByUser(int userId) throws SQLException {
        List<UserSkill> list = new ArrayList<>();
        String sql = SELECT + "WHERE us.user_id = ? ORDER BY us.skill_type, s.skill_name";
        try (Connection con = DBConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(mapRow(rs));
            }
        }
        return list;
    }

    /** Every row of the table (used for smart matching and analytics). */
    public List<UserSkill> listAll() throws SQLException {
        List<UserSkill> list = new ArrayList<>();
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(SELECT + "ORDER BY us.user_id");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) list.add(mapRow(rs));
        }
        return list;
    }
}
