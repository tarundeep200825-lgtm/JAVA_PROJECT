package dao;

import db.DBConnection;
import model.User;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/** MEMBER B - friends table. One friendship = two rows (A->B and B->A), so "my friends" is a simple WHERE. */
public class FriendDAO {

    public boolean areFriends(int a, int b) throws SQLException {
        String sql = "SELECT COUNT(*) FROM friends WHERE user_id = ? AND friend_user_id = ?";
        try (Connection con = DBConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, a);
            ps.setInt(2, b);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1) > 0;
            }
        }
    }

    public List<User> friendsOf(int userId) throws SQLException {
        String sql = "SELECT " + UserDAO.COLS + " FROM friends f JOIN users u ON u.user_id = f.friend_user_id "
                + "WHERE f.user_id = ? ORDER BY u.full_name";
        List<User> list = new ArrayList<>();
        try (Connection con = DBConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(UserDAO.mapRow(rs));
            }
        }
        return list;
    }

    public int countFriends(int userId) throws SQLException {
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement("SELECT COUNT(*) FROM friends WHERE user_id = ?")) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }
}
