package ui;

import dao.MessageDAO;
import dao.NotificationDAO;
import model.User;
import util.Console;

import java.sql.SQLException;

/** Home screen of a student. It only shows the options and hands over to the right sub-menu. */
public class StudentMenu implements Menu {
    private final NotificationDAO notificationDAO = new NotificationDAO();
    private final MessageDAO messageDAO = new MessageDAO();

    @Override
    public void run(User me) {
        // One array of Menu objects: pages[choice - 1].run(me) calls the correct screen (polymorphism)
        Menu[] pages = {new ProfileMenu(), new SearchMenu(), new ExchangeMenu(), new ChatMenu(), new ActivityMenu()};

        while (true) {
            Console.header("HOME - " + me.getFullName());
            try {
                System.out.println("  Unread notifications: " + notificationDAO.countUnread(me.getId())
                        + "   |   Unread messages: " + messageDAO.unreadCount(me.getId()));
            } catch (SQLException e) {
                Console.dbError(e);
            }
            Console.menu("1. My profile and skills",
                    "2. Search students and smart matches",
                    "3. Exchange requests",
                    "4. Friends and chat",
                    "5. Notifications, badges and leaderboard",
                    "6. Logout");
            int choice = Console.askInt("Choose: ", 1, 6);
            if (choice == 6) return;
            pages[choice - 1].run(me);
        }
    }
}
