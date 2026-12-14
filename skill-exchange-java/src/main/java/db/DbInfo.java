package db;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/** MEMBER C - shows what JDBC can tell us about the database (DatabaseMetaData, ResultSetMetaData). */
public class DbInfo {

    /** Product, version and driver details as {label, value} rows. */
    public static List<String[]> overview() throws SQLException {
        List<String[]> rows = new ArrayList<>();
        try (Connection con = DBConnection.getConnection()) {
            DatabaseMetaData md = con.getMetaData();
            rows.add(new String[]{"Database product", md.getDatabaseProductName() + " " + md.getDatabaseProductVersion()});
            rows.add(new String[]{"JDBC driver", md.getDriverName() + " " + md.getDriverVersion()});
            rows.add(new String[]{"Connection URL", md.getURL()});
            rows.add(new String[]{"Logged in as", md.getUserName()});
            rows.add(new String[]{"Current database", con.getCatalog()});
        }
        return rows;
    }

    public static List<String> tableNames() throws SQLException {
        List<String> names = new ArrayList<>();
        try (Connection con = DBConnection.getConnection();
             ResultSet rs = con.getMetaData().getTables(con.getCatalog(), null, "%", new String[]{"TABLE"})) {
            while (rs.next()) names.add(rs.getString("TABLE_NAME"));
        }
        return names;
    }

    /** Columns of one table as {name, type} rows. The table name must be one of tableNames() (no SQL injection). */
    public static List<String[]> columnsOf(String table) throws SQLException {
        if (!tableNames().contains(table)) throw new SQLException("Unknown table: " + table);
        List<String[]> rows = new ArrayList<>();
        try (Connection con = DBConnection.getConnection();
             Statement st = con.createStatement();
             ResultSet rs = st.executeQuery("SELECT * FROM " + table + " LIMIT 1")) {
            ResultSetMetaData md = rs.getMetaData();
            for (int i = 1; i <= md.getColumnCount(); i++) {
                rows.add(new String[]{md.getColumnName(i), md.getColumnTypeName(i)});
            }
        }
        return rows;
    }

    public static int rowCount(String table) throws SQLException {
        if (!tableNames().contains(table)) throw new SQLException("Unknown table: " + table);
        try (Connection con = DBConnection.getConnection();
             Statement st = con.createStatement();
             ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM " + table)) {
            rs.next();
            return rs.getInt(1);
        }
    }
}
