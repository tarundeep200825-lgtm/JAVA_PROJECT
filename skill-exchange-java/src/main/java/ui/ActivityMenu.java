package ui;

import dao.BadgeDAO;
import dao.LearnedDAO;
import dao.NotificationDAO;
import dao.UserDAO;
import model.Badge;
import model.Notification;
import model.User;
import service.AnalyticsService;
import util.Console;
import util.TimeUtil;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/** MEMBER C - notifications, badges and the leaderboard. */
public class ActivityMenu implements Menu {
    private final NotificationDAO notificationDAO = new NotificationDAO();
    private final BadgeDAO badgeDAO = new BadgeDAO();
    private final UserDAO userDAO = new UserDAO();
    private final LearnedDAO learnedDAO = new LearnedDAO();

    @Override
    public void run(User me) {
        while (true) {
            Console.header("NOTIFICATIONS AND BADGES");
            Console.menu("1. My notifications", "2. My badges", "3. Leaderboard (top 10)", "4. Back");
            int choice = Console.askInt("Choose: ", 1, 4);
            try {
                switch (choice) {
                    case 1 -> notifications(me);
                    case 2 -> badges(me);
                    case 3 -> leaderboard();
                    default -> { return; }
                }
            } catch (SQLException e) {
                Console.dbError(e);
            }
        }
    }

    private void notifications(User me) throws SQLException {
        List<Notification> list = notificationDAO.latest(me.getId(), 15);
        if (list.isEmpty()) {
            Console.info("No notifications yet.");
            return;
        }
        List<String[]> rows = new ArrayList<>();
        for (Notification n : list) {
            rows.add(new String[]{n.isRead() ? "" : "NEW", n.getType(), n.getMessage(), TimeUtil.fmt(n.getCreatedAt())});
        }
        Console.table(new String[]{"", "Type", "Message", "When"}, rows);
        notificationDAO.markAllRead(me.getId());
    }

    private void badges(User me) throws SQLException {
        Set<Integer> earned = badgeDAO.badgesOf(me.getId()).stream().map(Badge::getId).collect(Collectors.toSet());
        List<String[]> rows = new ArrayList<>();
        for (Badge b : badgeDAO.findAll()) {
            rows.add(new String[]{b.getName(), b.getDescription(), b.getRule(), earned.contains(b.getId()) ? "EARNED" : "locked"});
        }
        Console.table(new String[]{"Badge", "About", "How to earn", "Status"}, rows);
    }

    private void leaderboard() throws SQLException {
        List<String[]> rows = AnalyticsService.leaderboard(userDAO.findAll(), learnedDAO.exchangesPerUser(),
                badgeDAO.badgeCounts(), 10);
        Console.info("Points = 10 per skill exchanged + 5 per badge");
        Console.table(new String[]{"#", "Name", "Exchanges", "Badges", "Points"}, rows);
    }
}
