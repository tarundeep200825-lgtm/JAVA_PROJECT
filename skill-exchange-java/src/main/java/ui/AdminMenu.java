package ui;

import dao.SkillDAO;
import dao.UserDAO;
import dao.UserSkillDAO;
import dao.RequestDAO;
import dao.ReviewDAO;
import db.DbInfo;
import model.RequestStatus;
import model.Skill;
import model.SkillRequest;
import model.User;
import service.ActivityLogger;
import service.AnalyticsService;
import service.ReportService;
import service.SkillImportService;
import util.Console;
import util.FileUtil;
import util.TimeUtil;

import java.io.IOException;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.DoubleSummaryStatistics;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** MEMBER C (uses A's skill import) - everything the admin can do. */
public class AdminMenu implements Menu {
    private final UserDAO userDAO = new UserDAO();
    private final SkillDAO skillDAO = new SkillDAO();
    private final UserSkillDAO userSkillDAO = new UserSkillDAO();
    private final RequestDAO requestDAO = new RequestDAO();
    private final ReviewDAO reviewDAO = new ReviewDAO();

    @Override
    public void run(User me) {
        while (true) {
            Console.header("ADMIN PANEL - " + me.getFullName());
            Console.menu("1. All users", "2. Delete a user", "3. Manage skills", "4. Import skills from CSV",
                    "5. Analytics dashboard", "6. Export user report (CSV)", "7. Database info (metadata)",
                    "8. Activity log (last 15 lines)", "9. Logout");
            int choice = Console.askInt("Choose: ", 1, 9);
            try {
                switch (choice) {
                    case 1 -> allUsers();
                    case 2 -> deleteUser(me);
                    case 3 -> manageSkills();
                    case 4 -> importCsv();
                    case 5 -> dashboard();
                    case 6 -> export();
                    case 7 -> databaseInfo();
                    case 8 -> activityLog();
                    default -> { return; }
                }
            } catch (SQLException e) {
                Console.dbError(e);
            } catch (IOException e) {
                Console.error("File problem: " + e.getMessage());
            }
        }
    }

    private void allUsers() throws SQLException {
        List<String[]> rows = new ArrayList<>();
        for (User u : userDAO.findAll()) {
            rows.add(new String[]{String.valueOf(u.getId()), u.getFullName(), u.getUsername(), u.getRoleLabel(),
                    u.getBranch(), u.getYearOfStudy() == 0 ? "-" : String.valueOf(u.getYearOfStudy()),
                    TimeUtil.fmt(u.getCreatedAt())});
        }
        Console.table(new String[]{"ID", "Name", "Username", "Role", "Branch", "Year", "Joined"}, rows);
    }

    private void deleteUser(User me) throws SQLException {
        int id = Console.askInt("User ID to delete (0 = cancel): ", 0, Integer.MAX_VALUE);
        if (id == 0) return;
        User u = userDAO.findById(id);
        if (u == null) {
            Console.error("No such user.");
        } else if (u.isAdmin() || u.getId() == me.getId()) {
            Console.error("Admin accounts cannot be deleted.");
        } else if (Console.askYesNo("Delete " + u.getFullName() + " and all their data?")) {
            userDAO.delete(id);
            ActivityLogger.getInstance().log("ADMIN_DELETE_USER id=" + id);
            Console.success("User deleted (their requests, chats and skills went with them).");
        }
    }

    private void manageSkills() throws SQLException {
        Map<String, List<Skill>> byCategory = AnalyticsService.skillsByCategory(skillDAO.findAll());
        byCategory.forEach((cat, list) -> System.out.println("  " + cat + ": "
                + list.stream().map(s -> s.getId() + "=" + s.getName()).collect(Collectors.joining(", "))));
        int c = Console.askInt("1 = Add skill, 2 = Delete skill, 3 = Back: ", 1, 3);
        if (c == 1) {
            Skill s = new Skill();
            s.setName(Console.askRequired("Skill name: "));
            s.setCategory(Console.askRequired("Category: "));
            try {
                skillDAO.save(s);
                Console.success("Skill added.");
            } catch (SQLException e) {
                if ("23000".equals(e.getSQLState())) Console.error("That skill already exists.");   // duplicate key
                else throw e;
            }
        } else if (c == 2) {
            int id = Console.askInt("Skill ID to delete: ", 1, Integer.MAX_VALUE);
            try {
                if (skillDAO.delete(id)) Console.success("Skill deleted.");
                else Console.error("No such skill.");
            } catch (SQLException e) {
                if ("23000".equals(e.getSQLState())) Console.error("Cannot delete: students or requests still use this skill.");
                else throw e;
            }
        }
    }

    private void importCsv() throws SQLException, IOException {
        String path = Console.ask("CSV file path [data/skills_import_sample.csv]: ");
        if (path.isEmpty()) path = "data/skills_import_sample.csv";
        Console.success("Import finished: " + new SkillImportService().importFile(path));
    }

    /** Everything below is lambdas + streams + Collectors (see AnalyticsService). */
    private void dashboard() throws SQLException {
        List<User> users = userDAO.findAll();
        List<SkillRequest> requests = requestDAO.findAll();
        long students = users.stream().filter(u -> !u.isAdmin()).count();

        Console.header("ANALYTICS DASHBOARD");
        System.out.println("  Students: " + students + "   Skills: " + skillDAO.findAll().size()
                + "   Requests: " + requests.size());

        System.out.println("\nTop 5 skills people teach:");
        List<String[]> top = new ArrayList<>();
        AnalyticsService.topTaughtSkills(userSkillDAO.listAll(), 5)
                .forEach(e -> top.add(new String[]{e.getKey(), String.valueOf(e.getValue())}));
        Console.table(new String[]{"Skill", "Teachers"}, top);

        System.out.println("Students per branch:");
        List<String[]> branches = new ArrayList<>();
        AnalyticsService.usersByBranch(users).forEach((b, n) -> branches.add(new String[]{b, String.valueOf(n)}));
        Console.table(new String[]{"Branch", "Students"}, branches);

        System.out.println("Requests by status:");
        List<String[]> statuses = new ArrayList<>();
        Map<RequestStatus, Long> byStatus = AnalyticsService.requestsByStatus(requests);
        byStatus.forEach((s, n) -> statuses.add(new String[]{s.name(), String.valueOf(n)}));
        Console.table(new String[]{"Status", "Requests"}, statuses);

        DoubleSummaryStatistics st = AnalyticsService.ratingStats(reviewDAO.findAll());
        System.out.printf("Ratings: %d reviews, average %.2f, lowest %.0f, highest %.0f%n", st.getCount(),
                st.getAverage(), st.getMin(), st.getMax());

        Map<Boolean, List<User>> split = AnalyticsService.activeVsIdle(users, requests);
        System.out.println("Active students (sent/received a request): " + split.get(true).size());
        System.out.println("Idle students: " + split.get(false).size() + (split.get(false).isEmpty() ? ""
                : " -> " + split.get(false).stream().map(User::getFullName).limit(5).collect(Collectors.joining(", "))));
    }

    private void export() throws SQLException, IOException {
        int n = new ReportService().exportUserReport(ReportService.REPORT_FILE);
        Console.success(n + " students exported to " + ReportService.REPORT_FILE);
    }

    private void databaseInfo() throws SQLException {
        Console.table(new String[]{"Info", "Value"}, DbInfo.overview());
        List<String[]> rows = new ArrayList<>();
        for (String t : DbInfo.tableNames()) rows.add(new String[]{t, String.valueOf(DbInfo.rowCount(t))});
        Console.table(new String[]{"Table", "Rows"}, rows);

        String table = Console.ask("Table name to see its columns (Enter = skip): ");
        if (!table.isEmpty()) {
            try {
                Console.table(new String[]{"Column", "Type"}, DbInfo.columnsOf(table));
            } catch (SQLException e) {
                Console.error(e.getMessage());
            }
        }
    }

    private void activityLog() throws IOException {
        List<String> lines = FileUtil.tail(ActivityLogger.LOG_FILE, 15);
        if (lines.isEmpty()) Console.info("The log is empty (it fills while the app is used).");
        else lines.forEach(System.out::println);
    }
}
