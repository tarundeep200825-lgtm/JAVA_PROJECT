package dao;

import db.DBConnection;
import model.Role;
import model.User;
import util.PasswordUtil;
import util.TimeUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

/** MEMBER A - all SQL for the users table. */
public class UserDAO implements BaseDAO<User> {

    public static final String COLS = "u.user_id, u.full_name, u.username, u.email, u.password, u.role, "
            + "u.branch, u.year_of_study, u.bio, u.tagline, u.availability, u.created_at";

    /** Turns the current ResultSet row into a User object (row -> object mapping). */
    public static User mapRow(ResultSet rs) throws SQLException {
        User u = new User();
        u.setId(rs.getInt("user_id"));
        u.setFullName(rs.getString("full_name"));
        u.setUsername(rs.getString("username"));
        u.setEmail(rs.getString("email"));
        u.setPassword(rs.getString("password"));
        u.setRole(Role.valueOf(rs.getString("role")));
        u.setBranch(rs.getString("branch"));
        u.setYearOfStudy(rs.getInt("year_of_study"));      // NULL becomes 0
        u.setBio(rs.getString("bio"));
        u.setTagline(rs.getString("tagline"));
        u.setAvailability(rs.getString("availability"));
        u.setCreatedAt(TimeUtil.toLdt(rs.getTimestamp("created_at")));
        return u;
    }

    @Override
    public int save(User u) throws SQLException {
        String sql = "INSERT INTO users (full_name, username, email, password, role, branch, year_of_study, "
                + "bio, tagline, availability) VALUES (?,?,?,?,?,?,?,?,?,?)";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, u.getFullName());
            ps.setString(2, u.getUsername());
            ps.setString(3, u.getEmail());
            ps.setString(4, u.getPassword());
            ps.setString(5, u.getRole().name());
            ps.setString(6, u.getBranch());
            if (u.getYearOfStudy() == 0) ps.setNull(7, Types.INTEGER);
            else ps.setInt(7, u.getYearOfStudy());
            ps.setString(8, u.getBio());
            ps.setString(9, u.getTagline());
            ps.setString(10, u.getAvailability());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                return keys.next() ? keys.getInt(1) : -1;
            }
        }
    }

    @Override
    public User findById(int id) throws SQLException {
        String sql = "SELECT " + COLS + " FROM users u WHERE u.user_id = ?";
        try (Connection con = DBConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRow(rs) : null;
            }
        }
    }

    @Override
    public List<User> findAll() throws SQLException {
        return query("SELECT " + COLS + " FROM users u ORDER BY u.user_id");
    }

    @Override
    public boolean delete(int id) throws SQLException {
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement("DELETE FROM users WHERE user_id = ?")) {
            ps.setInt(1, id);
            return ps.executeUpdate() > 0;      // child rows go too (ON DELETE CASCADE)
        }
    }

    public User findByUsername(String username) throws SQLException {
        String sql = "SELECT " + COLS + " FROM users u WHERE u.username = ?";
        try (Connection con = DBConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRow(rs) : null;
            }
        }
    }

    public boolean usernameOrEmailExists(String username, String email) throws SQLException {
        String sql = "SELECT COUNT(*) FROM users WHERE username = ? OR email = ?";
        try (Connection con = DBConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, username);
            ps.setString(2, email);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1) > 0;
            }
        }
    }

    /** Returns the User if username + password are right, otherwise null. */
    public User login(String username, String password) throws SQLException {
        User u = findByUsername(username);
        if (u != null && PasswordUtil.verify(password, u.getPassword())) return u;
        return null;
    }

    public boolean updateProfile(User u) throws SQLException {
        String sql = "UPDATE users SET full_name=?, branch=?, year_of_study=?, bio=?, tagline=?, availability=? "
                + "WHERE user_id=?";
        try (Connection con = DBConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, u.getFullName());
            ps.setString(2, u.getBranch());
            if (u.getYearOfStudy() == 0) ps.setNull(3, Types.INTEGER);
            else ps.setInt(3, u.getYearOfStudy());
            ps.setString(4, u.getBio());
            ps.setString(5, u.getTagline());
            ps.setString(6, u.getAvailability());
            ps.setInt(7, u.getId());
            return ps.executeUpdate() > 0;
        }
    }

    public boolean changePassword(int userId, String newHash) throws SQLException {
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement("UPDATE users SET password = ? WHERE user_id = ?")) {
            ps.setString(1, newHash);
            ps.setInt(2, userId);
            return ps.executeUpdate() > 0;
        }
    }

    /** Students who TEACH a skill whose name contains the keyword. */
    public List<User> searchTeachers(String keyword, int excludeUserId) throws SQLException {
        String sql = "SELECT DISTINCT " + COLS + " FROM users u "
                + "JOIN user_skills us ON us.user_id = u.user_id "
                + "JOIN skills s ON s.skill_id = us.skill_id "
                + "WHERE us.skill_type = 'TEACH' AND s.skill_name LIKE ? AND u.user_id <> ? AND u.role = 'STUDENT' "
                + "ORDER BY u.full_name";
        List<User> list = new ArrayList<>();
        try (Connection con = DBConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, "%" + keyword + "%");
            ps.setInt(2, excludeUserId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(mapRow(rs));
            }
        }
        return list;
    }

    private List<User> query(String sql) throws SQLException {
        List<User> list = new ArrayList<>();
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) list.add(mapRow(rs));
        }
        return list;
    }
}
