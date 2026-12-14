package dao;

import db.DBConnection;
import model.Review;
import util.TimeUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** MEMBER B - reviews table (rating 1-5 after a completed exchange). */
public class ReviewDAO {

    private static Review mapRow(ResultSet rs) throws SQLException {
        Review r = new Review();
        r.setId(rs.getInt("review_id"));
        r.setRequestId(rs.getInt("request_id"));
        r.setReviewerId(rs.getInt("reviewer_id"));
        r.setRevieweeId(rs.getInt("reviewee_id"));
        r.setRating(rs.getInt("rating"));
        r.setComment(rs.getString("comment"));
        r.setCreatedAt(TimeUtil.toLdt(rs.getTimestamp("created_at")));
        return r;
    }

    /** INSERT IGNORE: the UNIQUE(request_id, reviewer_id) key stops a second review of the same exchange. */
    public boolean save(Review r) throws SQLException {
        String sql = "INSERT IGNORE INTO reviews (request_id, reviewer_id, reviewee_id, rating, comment) VALUES (?,?,?,?,?)";
        try (Connection con = DBConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, r.getRequestId());
            ps.setInt(2, r.getReviewerId());
            ps.setInt(3, r.getRevieweeId());
            ps.setInt(4, r.getRating());
            ps.setString(5, r.getComment());
            return ps.executeUpdate() > 0;
        }
    }

    /** Average rating received by a student (0.0 if nobody reviewed them yet). */
    public double avgRating(int userId) throws SQLException {
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement("SELECT AVG(rating) FROM reviews WHERE reviewee_id = ?")) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getDouble(1);        // SQL NULL becomes 0.0
            }
        }
    }

    /** userId -> average rating, for everybody in one query. */
    public Map<Integer, Double> avgRatings() throws SQLException {
        Map<Integer, Double> map = new HashMap<>();
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement("SELECT reviewee_id, AVG(rating) FROM reviews GROUP BY reviewee_id");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) map.put(rs.getInt(1), rs.getDouble(2));
        }
        return map;
    }

    public List<Review> findAll() throws SQLException {
        List<Review> list = new ArrayList<>();
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement("SELECT * FROM reviews ORDER BY review_id");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) list.add(mapRow(rs));
        }
        return list;
    }

    public List<Review> latestFor(int userId, int limit) throws SQLException {
        List<Review> list = new ArrayList<>();
        String sql = "SELECT * FROM reviews WHERE reviewee_id = ? ORDER BY created_at DESC LIMIT ?";
        try (Connection con = DBConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, userId);
            ps.setInt(2, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(mapRow(rs));
            }
        }
        return list;
    }
}
