package service;

import util.FileUtil;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedList;

/**
 * MEMBER C - classic PRODUCER-CONSUMER with wait() / notifyAll().
 *  - Producers: any menu action calls log("...") and puts a line in a small buffer (max 10 lines).
 *    If the buffer is full the producer WAITS.
 *  - Consumer: one background thread takes lines out and appends them to logs/activity.log.
 *    If the buffer is empty the consumer WAITS.
 */
public class ActivityLogger {
    public static final String LOG_FILE = "logs/activity.log";
    private static final int CAPACITY = 10;
    private static final ActivityLogger INSTANCE = new ActivityLogger();
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final LinkedList<String> buffer = new LinkedList<>();
    private Thread consumer;
    private boolean running = false;

    public static ActivityLogger getInstance() { return INSTANCE; }

    /** Starts the consumer thread (daemon = it never blocks program exit). */
    public synchronized void start() {
        if (running) return;
        running = true;
        consumer = new Thread(this::consumeLoop, "log-consumer");
        consumer.setDaemon(true);
        consumer.start();
    }

    /** PRODUCER side. */
    public synchronized void log(String message) {
        try {
            while (buffer.size() == CAPACITY && running) {
                wait();                                   // buffer full: wait for the consumer
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return;
        }
        buffer.addLast(LocalDateTime.now().format(TIME) + "  " + message);
        notifyAll();                                      // wake the consumer
    }

    /** CONSUMER side: takes one line, or returns null when we are stopping and nothing is left. */
    private synchronized String take() throws InterruptedException {
        while (buffer.isEmpty() && running) {
            wait();                                       // buffer empty: wait for a producer
        }
        if (buffer.isEmpty()) return null;
        String line = buffer.removeFirst();
        notifyAll();                                      // wake producers waiting for space
        return line;
    }

    private void consumeLoop() {
        try {
            String line;
            while ((line = take()) != null) {
                try {
                    FileUtil.appendLine(LOG_FILE, line);
                } catch (IOException e) {
                    System.err.println("Could not write log: " + e.getMessage());
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** Flushes what is left and stops the consumer (called when the program exits). */
    public void stop() {
        synchronized (this) {
            running = false;
            notifyAll();
        }
        try {
            if (consumer != null) consumer.join(2000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
