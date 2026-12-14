package service;

import dao.RequestDAO;
import util.Console;

import java.sql.SQLException;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/** MEMBER B - ScheduledExecutorService: every 60 seconds old PENDING requests are marked EXPIRED. */
public class ExpiryScheduler {
    public static final int EXPIRE_AFTER_DAYS = 14;
    private final RequestDAO requestDAO = new RequestDAO();
    private ScheduledExecutorService scheduler;

    public void start() {
        scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "request-expiry");
            t.setDaemon(true);
            return t;
        });
        // first run after 5 seconds, then every 60 seconds
        scheduler.scheduleAtFixedRate(this::expireNow, 5, 60, TimeUnit.SECONDS);
    }

    private void expireNow() {
        try {
            int n = requestDAO.expireOld(EXPIRE_AFTER_DAYS);
            if (n > 0) {
                Console.alert("Scheduler: " + n + " pending request(s) older than " + EXPIRE_AFTER_DAYS + " days expired.");
                ActivityLogger.getInstance().log("EXPIRED requests=" + n);
            }
        } catch (SQLException e) {
            Console.dbError(e);
        }
        // exceptions must not escape: an escaped exception would cancel all future runs
    }

    /** Lab 8 style shutdown: stop accepting work, then wait a little. */
    public void stop() {
        if (scheduler == null) return;
        scheduler.shutdown();
        try {
            scheduler.awaitTermination(2, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
