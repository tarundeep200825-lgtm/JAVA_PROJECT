package util;

import java.sql.SQLException;
import java.util.List;
import java.util.Scanner;

/** All keyboard input and pretty console output lives here (shared by every menu). */
public class Console {
    private static final Scanner SC = new Scanner(System.in);
    private static final boolean COLOR = System.getenv("NO_COLOR") == null;   // set NO_COLOR=1 to switch colours off
    private static final String RESET = "\u001B[0m";

    private static String paint(String code, String text) {
        return COLOR ? code + text + RESET : text;
    }

    // ---------- output ----------
    public static void header(String title) {
        System.out.println();
        System.out.println(paint("\u001B[1;36m", "=== " + title + " ==="));
    }

    public static void info(String msg) { System.out.println(paint("\u001B[36m", msg)); }

    public static void success(String msg) { System.out.println(paint("\u001B[32m", "[OK] " + msg)); }

    public static void error(String msg) { System.out.println(paint("\u001B[31m", "[X] " + msg)); }

    /** Used by background threads to pop a message in the middle of the screen. */
    public static void alert(String msg) { System.out.println(paint("\u001B[1;33m", "\n[!] " + msg)); }

    /** Lab 16 style: show message, SQLState and vendor error code. */
    public static void dbError(SQLException e) {
        error("Database problem: " + e.getMessage() + "  (SQLState " + e.getSQLState() + ", code " + e.getErrorCode() + ")");
    }

    public static void menu(String... options) {
        for (String o : options) System.out.println("  " + o);
    }

    /** Draws a simple ASCII table. */
    public static void table(String[] headers, List<String[]> rows) {
        int[] w = new int[headers.length];
        for (int i = 0; i < headers.length; i++) w[i] = headers[i].length();
        for (String[] r : rows)
            for (int i = 0; i < headers.length; i++) w[i] = Math.max(w[i], text(r[i]).length());

        StringBuilder sep = new StringBuilder("+");
        for (int width : w) sep.append("-".repeat(width + 2)).append("+");

        System.out.println(sep);
        System.out.println(paint("\u001B[1m", line(headers, w)));
        System.out.println(sep);
        for (String[] r : rows) System.out.println(line(r, w));
        System.out.println(sep);
    }

    private static String line(String[] cells, int[] w) {
        StringBuilder sb = new StringBuilder("|");
        for (int i = 0; i < w.length; i++) {
            String t = text(cells[i]);
            sb.append(' ').append(t).append(" ".repeat(w[i] - t.length())).append(" |");
        }
        return sb.toString();
    }

    private static String text(String s) { return s == null ? "-" : s; }

    // ---------- input ----------
    public static String ask(String prompt) {
        System.out.print(prompt);
        if (!SC.hasNextLine()) {          // input stream closed (Ctrl+D / piped input ended)
            System.out.println();
            System.exit(0);
        }
        return SC.nextLine().trim();
    }

    public static String askRequired(String prompt) {
        String s = ask(prompt);
        while (s.isEmpty()) {
            error("This cannot be empty.");
            s = ask(prompt);
        }
        return s;
    }

    public static int askInt(String prompt, int min, int max) {
        while (true) {
            String s = ask(prompt);
            try {
                int n = Integer.parseInt(s);
                if (n >= min && n <= max) return n;
                error("Enter a number between " + min + " and " + max + ".");
            } catch (NumberFormatException e) {
                error("Please type a number.");
            }
        }
    }

    public static boolean askYesNo(String prompt) {
        String s = ask(prompt + " (y/n): ").toLowerCase();
        return s.equals("y") || s.equals("yes");
    }

    public static String askPassword(String prompt) {
        java.io.Console c = System.console();       // hides typing when run in a real terminal
        if (c != null) {
            char[] pw = c.readPassword(prompt);
            return pw == null ? "" : new String(pw);
        }
        return ask(prompt);                          // IDE consoles have no hidden input
    }
}
