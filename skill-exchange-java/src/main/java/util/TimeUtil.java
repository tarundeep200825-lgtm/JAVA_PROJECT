package util;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/** Small helpers for java.time (LocalDateTime) <-> JDBC Timestamp. */
public class TimeUtil {
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm");

    public static String fmt(LocalDateTime t) { return t == null ? "-" : t.format(FMT); }

    public static LocalDateTime toLdt(Timestamp ts) { return ts == null ? null : ts.toLocalDateTime(); }
}
