package ui;

import dao.FriendDAO;
import dao.MessageDAO;
import dao.UserDAO;
import exception.ChatLockedException;
import model.Message;
import model.User;
import service.ActivityLogger;
import service.BadgeService;
import util.Console;
import util.TimeUtil;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/** MEMBER C - friends list and chat. Chat opens only between friends (a friend = an accepted request). */
public class ChatMenu implements Menu {
    private final UserDAO userDAO = new UserDAO();
    private final FriendDAO friendDAO = new FriendDAO();
    private final MessageDAO messageDAO = new MessageDAO();
    private final BadgeService badgeService = new BadgeService();

    @Override
    public void run(User me) {
        while (true) {
            Console.header("FRIENDS AND CHAT");
            Console.menu("1. My friends (pick one to chat)", "2. Open chat by student ID", "3. Back");
            int choice = Console.askInt("Choose: ", 1, 3);
            try {
                switch (choice) {
                    case 1 -> friends(me);
                    case 2 -> {
                        int id = Console.askInt("Student ID: ", 1, Integer.MAX_VALUE);
                        chatWith(me, id);
                    }
                    default -> { return; }
                }
            } catch (SQLException e) {
                Console.dbError(e);
            } catch (ChatLockedException e) {
                Console.error(e.getMessage());
                Console.info("Send a request first (Exchange requests > Send a request). You get one intro message there.");
            }
        }
    }

    private void friends(User me) throws SQLException, ChatLockedException {
        List<User> list = friendDAO.friendsOf(me.getId());
        if (list.isEmpty()) {
            Console.info("No friends yet. Friends appear when a request is accepted.");
            return;
        }
        List<String[]> rows = new ArrayList<>();
        for (User f : list) {
            rows.add(new String[]{String.valueOf(f.getId()), f.getFullName(), f.getBranch(), f.getTagline()});
        }
        Console.table(new String[]{"ID", "Name", "Branch", "Tagline"}, rows);
        int id = Console.askInt("Chat with (ID, 0 = back): ", 0, Integer.MAX_VALUE);
        if (id > 0) chatWith(me, id);
    }

    private void chatWith(User me, int otherId) throws SQLException, ChatLockedException {
        User other = userDAO.findById(otherId);
        if (other == null || other.isAdmin() || other.getId() == me.getId()) {
            Console.error("Please choose another student.");
            return;
        }
        if (!friendDAO.areFriends(me.getId(), otherId)) {
            throw new ChatLockedException("Chat with " + other.getFullName() + " is locked.");
        }

        while (true) {
            messageDAO.markRead(me.getId(), otherId);
            Console.header("CHAT WITH " + other.getFullName().toUpperCase());
            List<Message> msgs = messageDAO.conversation(me.getId(), otherId, 15);
            if (msgs.isEmpty()) System.out.println("  (no messages yet, say hello!)");
            for (Message m : msgs) {
                String who = m.getSenderId() == me.getId() ? "You" : m.getSenderName();
                System.out.println("  [" + TimeUtil.fmt(m.getSentAt()) + "] " + who + ": " + m.getText());
            }
            String text = Console.ask("Message (Enter = refresh, 0 = back): ");
            if (text.equals("0")) return;
            if (text.isEmpty()) continue;
            if (text.length() > 300) {
                Console.error("Message too long (max 300 characters).");
                continue;
            }
            messageDAO.send(me.getId(), otherId, text);
            ActivityLogger.getInstance().log("MESSAGE from=" + me.getId() + " to=" + otherId);
            for (String b : badgeService.checkAndAward(me.getId())) Console.success("New badge unlocked: " + b + "!");
        }
    }
}
