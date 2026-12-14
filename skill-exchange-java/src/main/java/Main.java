import db.DBConnection;
import model.User;
import service.ActivityLogger;
import service.AuthService;
import service.ExpiryScheduler;
import service.LiveAlertWatcher;
import ui.AdminMenu;
import ui.StudentMenu;
import util.Console;

import java.sql.Connection;
import java.sql.SQLException;

/** Entry point: welcome screen (Login / Register / Exit). */
public class Main {

    public static void main(String[] args) {
        banner();
        if (!databaseReachable()) return;

        ActivityLogger.getInstance().start();          // background consumer thread (writes logs/activity.log)
        ExpiryScheduler scheduler = new ExpiryScheduler();
        scheduler.start();                             // background scheduler (expires old requests)
        AuthService auth = new AuthService();

        while (true) {
            Console.header("WELCOME");
            Console.menu("1. Login", "2. Register", "3. Exit");
            int choice = Console.askInt("Choose: ", 1, 3);
            try {
                if (choice == 3) break;
                if (choice == 2) register(auth);
                else login(auth);
            } catch (SQLException e) {
                Console.dbError(e);
            }
        }

        scheduler.stop();
        ActivityLogger.getInstance().stop();           // flushes the remaining log lines
        System.out.println("Goodbye! Keep learning, keep sharing.");
    }

    private static void login(AuthService auth) throws SQLException {
        String username = Console.askRequired("Username: ");
        String password = Console.askPassword("Password: ");
        User user = auth.login(username, password);
        if (user == null) {
            Console.error("Wrong username or password.");
            return;
        }
        Console.success("Welcome, " + user.getFullName() + "!");
        if (user.isAdmin()) {
            new AdminMenu().run(user);
        } else {
            LiveAlertWatcher watcher = new LiveAlertWatcher(user.getId());
            watcher.start();                           // live alerts while logged in
            try {
                new StudentMenu().run(user);
            } finally {
                watcher.stop();                        // always stop it, even after an error
            }
        }
    }

    private static void register(AuthService auth) throws SQLException {
        Console.header("REGISTER");
        String name = Console.askRequired("Full name: ");
        String username = Console.askRequired("Username (lowercase, 3-20): ");
        String email = Console.askRequired("Email: ");
        String password = Console.askPassword("Password (min 6 chars): ");
        String branch = Console.ask("Branch (e.g. CSE, optional): ").toUpperCase();
        int year = Console.askInt("Year of study (1-4): ", 1, 4);
        String error = auth.register(name, username, email, password, branch.isEmpty() ? null : branch, year);
        if (error == null) Console.success("Account created! You can log in now.");
        else Console.error(error);
    }

    /** Friendly message instead of a stack trace when MySQL is off or the password is wrong. */
    private static boolean databaseReachable() {
        try (Connection con = DBConnection.getConnection()) {
            return true;
        } catch (SQLException e) {
            Console.error("Cannot connect to MySQL: " + e.getMessage());
            Console.info("Check: 1) MySQL is running  2) sql/schema.sql was imported  "
                    + "3) the password in db/DBConnection.java is correct  4) mysql-connector-j is in the classpath.");
            return false;
        }
    }

    private static void banner() {
        System.out.println();
        System.out.println("  ============================================================");
        System.out.println("     STUDENT SKILL EXCHANGE PORTAL  -  teach one, learn one");
        System.out.println("  ============================================================");
        System.out.println("  Demo logins:  admin / admin123    aman / pass123    riya / pass123");
    }
}
