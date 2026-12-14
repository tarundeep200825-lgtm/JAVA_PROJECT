package db;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/**
 * The ONLY place that knows the database address and password.
 * Every DAO calls getConnection() and closes the connection with try-with-resources.
 */
public class DBConnection {
    private static final String URL =
            "jdbc:mysql://localhost:3306/skill_exchange_db?useSSL=false&allowPublicKeyRetrieval=true";
    private static final String USER = "root";
    private static final String PASSWORD = "Root";      // <-- put YOUR MySQL password here

    public static Connection getConnection() throws SQLException {
        // The MySQL driver jar registers itself, so no Class.forName() is needed (JDBC 4+).
        return DriverManager.getConnection(URL, USER, PASSWORD);
    }
}
