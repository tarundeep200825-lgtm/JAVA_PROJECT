package service;

import dao.MessageDAO;
import dao.NotificationDAO;
import model.Message;
import model.Notification;
import util.Console;

import java.sql.SQLException;

/**
 * MEMBER C - a DAEMON thread that wakes up every 3 seconds while a student is logged in and pops an alert
 * when a new notification or chat message arrived in the database.
 */
public class LiveAlertWatcher implements Runnable {
    private final int userId;
    private final NotificationDAO notificationDAO = new NotificationDAO();
    private final MessageDAO messageDAO = new MessageDAO();
    private volatile boolean running = true;         // volatile: the menu thread flips it, this thread reads it
    private Thread thread;
    private int lastNotificationId;
    private int lastMessageId;
    private boolean errorShown = false;

    public LiveAlertWatcher(int userId) { this.userId = userId; }

    public void start() {
        try {
            lastNotificationId = notificationDAO.maxId(userId);     // only NEW items trigger alerts
            lastMessageId = messageDAO.maxIdFor(userId);
        } catch (SQLException e) {
            Console.dbError(e);
        }
        thread = new Thread(this, "live-alerts");
        thread.setDaemon(true);                                      // daemon: never blocks program exit
        thread.start();
    }

    @Override
    public void run() {
        while (running) {
            try {
                Thread.sleep(3000);
                for (Notification n : notificationDAO.newerThan(userId, lastNotificationId)) {
                    Console.alert("Notification: " + n.getMessage());
                    lastNotificationId = n.getId();
                }
                for (Message m : messageDAO.newerThan(userId, lastMessageId)) {
                    Console.alert("New message from " + m.getSenderName() + ": " + m.getText());
                    lastMessageId = m.getId();
                }
            } catch (InterruptedException e) {
                return;                                              // stop() interrupts the sleep
            } catch (SQLException e) {
                if (!errorShown) {                                   // do not spam the screen
                    Console.dbError(e);
                    errorShown = true;
                }
            }
        }
    }

    public void stop() {
        running = false;
        if (thread != null) thread.interrupt();
    }
}
