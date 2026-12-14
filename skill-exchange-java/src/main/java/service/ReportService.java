package service;

import dao.BadgeDAO;
import dao.LearnedDAO;
import dao.ReviewDAO;
import dao.UserDAO;
import model.User;
import util.FileUtil;

import java.io.IOException;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** MEMBER C - exports a CSV report of all students (file handling). */
public class ReportService {
    public static final String REPORT_FILE = "reports/user_report.csv";

    /** Returns the number of students written. */
    public int exportUserReport(String path) throws SQLException, IOException {
        List<User> students = new UserDAO().findAll().stream().filter(u -> !u.isAdmin()).toList();
        Map<Integer, Integer> exchanges = new LearnedDAO().exchangesPerUser();
        Map<Integer, Integer> badges = new BadgeDAO().badgeCounts();
        Map<Integer, Double> ratings = new ReviewDAO().avgRatings();

        List<String> lines = new ArrayList<>();
        lines.add("user_id,name,branch,exchanges,badges,avg_rating");
        for (User u : students) {
            lines.add(u.getId() + "," + FileUtil.cell(u.getFullName()) + "," + FileUtil.cell(u.getBranch()) + ","
                    + exchanges.getOrDefault(u.getId(), 0) + "," + badges.getOrDefault(u.getId(), 0) + ","
                    + String.format("%.2f", ratings.getOrDefault(u.getId(), 0.0)));
        }
        FileUtil.writeLines(path, lines);
        ActivityLogger.getInstance().log("CSV_EXPORT file=" + path + " rows=" + students.size());
        return students.size();
    }
}
