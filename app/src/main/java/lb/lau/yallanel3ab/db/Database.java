package lb.lau.yallanel3ab.db;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.*;
import java.util.*;

/**
 * Single JDBC connection to the yalla_nel3ab database, plus small helpers
 * so the repositories only contain SQL. Every statement is a
 * PreparedStatement, so user input is never concatenated into SQL.
 */
public final class Database {

    /** One row of a result: column label -> value, in column order. */
    public static final class Row extends LinkedHashMap<String, Object> {
        public int getInt(String col) {
            Object v = get(col);
            return v == null ? 0 : ((Number) v).intValue();
        }
        public Integer getIntOrNull(String col) {
            Object v = get(col);
            return v == null ? null : ((Number) v).intValue();
        }
        public String getString(String col) {
            Object v = get(col);
            return v == null ? null : v.toString();
        }
    }

    @FunctionalInterface
    public interface Work<T> { T run(Connection c) throws SQLException; }

    private static Connection connection;

    private Database() {}

    /** Reads db.properties (next to the app first, then from the jar) and connects. */
    public static synchronized Connection get() throws SQLException {
        if (connection == null || !connection.isValid(2)) {
            Properties p = loadProperties();
            connection = DriverManager.getConnection(
                    p.getProperty("db.url"), p.getProperty("db.user"), p.getProperty("db.password", ""));
        }
        return connection;
    }

    public static synchronized void close() {
        try { if (connection != null) connection.close(); } catch (SQLException ignored) { }
        connection = null;
    }

    private static Properties loadProperties() {
        Properties p = new Properties();
        try {
            Path local = Path.of("db.properties");
            if (Files.exists(local)) {
                try (InputStream in = Files.newInputStream(local)) { p.load(in); }
            } else {
                try (InputStream in = Database.class.getResourceAsStream("/db.properties")) {
                    if (in != null) p.load(in);
                }
            }
        } catch (Exception e) {
            throw new IllegalStateException("Cannot read db.properties", e);
        }
        return p;
    }

    private static void bind(PreparedStatement ps, Object... params) throws SQLException {
        for (int i = 0; i < params.length; i++) ps.setObject(i + 1, params[i]);
    }

    private static List<Row> read(ResultSet rs) throws SQLException {
        ResultSetMetaData md = rs.getMetaData();
        List<Row> rows = new ArrayList<>();
        while (rs.next()) {
            Row r = new Row();
            for (int i = 1; i <= md.getColumnCount(); i++) r.put(md.getColumnLabel(i), rs.getObject(i));
            rows.add(r);
        }
        return rows;
    }

    /** SELECT returning every row. */
    public static List<Row> query(String sql, Object... params) throws SQLException {
        try (PreparedStatement ps = get().prepareStatement(sql)) {
            bind(ps, params);
            try (ResultSet rs = ps.executeQuery()) { return read(rs); }
        }
    }

    /** SELECT returning the first row, or null. */
    public static Row one(String sql, Object... params) throws SQLException {
        List<Row> rows = query(sql, params);
        return rows.isEmpty() ? null : rows.get(0);
    }

    /** INSERT / UPDATE / DELETE, returns the number of rows changed. */
    public static int update(String sql, Object... params) throws SQLException {
        try (PreparedStatement ps = get().prepareStatement(sql)) {
            bind(ps, params);
            return ps.executeUpdate();
        }
    }

    /** INSERT that returns the generated AUTO_INCREMENT key. */
    public static int insert(String sql, Object... params) throws SQLException {
        try (PreparedStatement ps = get().prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            bind(ps, params);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                return keys.next() ? keys.getInt(1) : -1;
            }
        }
    }

    /** CALL of a stored procedure. */
    public static void call(String procedure, Object... params) throws SQLException {
        String marks = String.join(",", Collections.nCopies(params.length, "?"));
        try (CallableStatement cs = get().prepareCall("{CALL " + procedure + "(" + marks + ")}")) {
            bind(cs, params);
            cs.execute();
        }
    }

    /** Runs several statements as one transaction: all succeed or none. */
    public static <T> T transaction(Work<T> work) throws SQLException {
        Connection c = get();
        c.setAutoCommit(false);
        try {
            T result = work.run(c);
            c.commit();
            return result;
        } catch (SQLException | RuntimeException e) {
            c.rollback();
            throw e;
        } finally {
            c.setAutoCommit(true);
        }
    }

    /**
     * Free SQL for the expert console. Returns the rows of a SELECT, or a
     * one-row result giving the number of rows changed.
     */
    public static List<Row> execute(String sql) throws SQLException {
        try (Statement st = get().createStatement()) {
            if (st.execute(sql)) {
                try (ResultSet rs = st.getResultSet()) { return read(rs); }
            }
            Row r = new Row();
            r.put("Rows affected", st.getUpdateCount());
            return List.of(r);
        }
    }

    /** Turns a SQL error into a sentence for the user. */
    public static String friendly(SQLException e) {
        String msg = e.getMessage() == null ? "" : e.getMessage().replaceFirst("^\\(conn=\\d+\\)\\s*", "");
        if ("45000".equals(e.getSQLState())) {
            // Business rule raised by a trigger: "C9: this side is already full"
            int colon = msg.indexOf(':');
            String code = colon > 0 && colon < 5 ? msg.substring(0, colon) : "";
            String text = colon > 0 && colon < 5 ? msg.substring(colon + 1).trim() : msg;
            text = Character.toUpperCase(text.charAt(0)) + text.substring(1) + ".";
            return code.isEmpty() ? text : text + "  (rule " + code + ")";
        }
        if (e.getErrorCode() == 1406) return "One of the texts is too long. Please shorten it.";
        if (e.getErrorCode() == 1062) return "This already exists (duplicate value).";
        if (e.getErrorCode() == 1451) return "This item is still used elsewhere, so it cannot be deleted.";
        if (e.getErrorCode() == 1452) return "This refers to something that does not exist.";
        if (e.getErrorCode() == 3819 || e.getErrorCode() == 4025) return "A value is not allowed here: " + msg;
        if (e instanceof SQLNonTransientConnectionException || "08S01".equals(e.getSQLState()))
            return "Cannot reach the database. Is MySQL running, and is db.properties correct?";
        return msg;
    }
}
