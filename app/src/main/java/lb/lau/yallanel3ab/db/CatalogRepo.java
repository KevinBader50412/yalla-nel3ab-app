package lb.lau.yallanel3ab.db;

import lb.lau.yallanel3ab.db.Database.Row;
import lb.lau.yallanel3ab.model.Option;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/** Reference data: sports, levels, venues, fields, referees. */
public final class CatalogRepo {
    private CatalogRepo() {}

    private static List<Option> options(String sql, Object... params) throws SQLException {
        List<Option> list = new ArrayList<>();
        for (Row r : Database.query(sql, params)) list.add(new Option(r.getInt("id"), r.getString("label")));
        return list;
    }

    // ---- drop-down lists -------------------------------------------------
    public static List<Option> sports() throws SQLException {
        return options("SELECT sport_id AS id, name AS label FROM SPORT ORDER BY name");
    }

    public static List<Option> levels() throws SQLException {
        return options("SELECT level_id AS id, label FROM LEVEL ORDER BY rank_value");
    }

    public static List<String> cities() throws SQLException {
        List<String> list = new ArrayList<>();
        for (Row r : Database.query("SELECT DISTINCT city FROM VENUE ORDER BY city")) list.add(r.getString("city"));
        return list;
    }

    public static List<Option> venues() throws SQLException {
        return options("SELECT venue_id AS id, CONCAT(name, ' (', city, ')') AS label FROM VENUE ORDER BY city, name");
    }

    /** Fields that support a sport, with venue, city and price in the label. */
    public static List<Option> fieldsFor(int sportId) throws SQLException {
        return options("""
            SELECT f.field_id AS id,
                   CONCAT(v.city, ', ', v.name, ', ', f.name, ' (', f.surface, '), $', FORMAT(f.price_per_hour, 0), '/h') AS label
              FROM FIELD f JOIN VENUE v ON v.venue_id = f.venue_id
              JOIN SUPPORTS s ON s.field_id = f.field_id
             WHERE s.sport_id = ?
             ORDER BY v.city, v.name, f.name""", sportId);
    }

    /** Referees qualified for the sport and working at the venue of the field. */
    public static List<Option> refereesFor(int sportId, int fieldId) throws SQLException {
        return options("""
            SELECT r.referee_id AS id, CONCAT(r.name, ' ($', FORMAT(r.fee_per_game, 0), ')') AS label
              FROM REFEREE r
              JOIN QUALIFIED_FOR q ON q.referee_id = r.referee_id AND q.sport_id = ?
              JOIN WORKS_FOR w     ON w.referee_id = r.referee_id
              JOIN FIELD f         ON f.venue_id = w.venue_id AND f.field_id = ?
             ORDER BY r.name""", sportId, fieldId);
    }

    // ---- admin: venues and fields -----------------------------------------
    public static List<Row> venueTable() throws SQLException {
        return Database.query("""
            SELECT v.venue_id AS _id, v.name AS Venue, v.address AS Address, v.city AS City,
                   COUNT(f.field_id) AS Fields
              FROM VENUE v LEFT JOIN FIELD f ON f.venue_id = v.venue_id
             GROUP BY v.venue_id, v.name, v.address, v.city
             ORDER BY v.city, v.name""");
    }

    public static int addVenue(String name, String address, String city) throws SQLException {
        return Database.insert("INSERT INTO VENUE (name, address, city) VALUES (?,?,?)", name, address, city);
    }

    public static void updateVenue(int id, String name, String address, String city) throws SQLException {
        Database.update("UPDATE VENUE SET name = ?, address = ?, city = ? WHERE venue_id = ?", name, address, city, id);
    }

    public static void deleteVenue(int id) throws SQLException {
        Database.update("DELETE FROM VENUE WHERE venue_id = ?", id);
    }

    public static List<Row> fieldTable(int venueId) throws SQLException {
        return Database.query("""
            SELECT f.field_id AS _id, f.name AS Field, f.surface AS Surface, f.price_per_hour AS `Price / hour`,
                   GROUP_CONCAT(s.name ORDER BY s.name SEPARATOR ', ') AS Sports
              FROM FIELD f
              LEFT JOIN SUPPORTS su ON su.field_id = f.field_id
              LEFT JOIN SPORT s     ON s.sport_id = su.sport_id
             WHERE f.venue_id = ?
             GROUP BY f.field_id, f.name, f.surface, f.price_per_hour
             ORDER BY f.name""", venueId);
    }

    public static List<Integer> fieldSports(int fieldId) throws SQLException {
        List<Integer> ids = new ArrayList<>();
        for (Row r : Database.query("SELECT sport_id FROM SUPPORTS WHERE field_id = ?", fieldId)) ids.add(r.getInt("sport_id"));
        return ids;
    }

    /** Creates or updates a field together with the sports it supports, in one transaction. */
    public static void saveField(Integer fieldId, int venueId, String name, String surface,
                                 BigDecimal price, List<Integer> sportIds) throws SQLException {
        Database.transaction(c -> {
            int id;
            if (fieldId == null) {
                id = Database.insert("INSERT INTO FIELD (name, surface, price_per_hour, venue_id) VALUES (?,?,?,?)",
                        name, surface, price, venueId);
            } else {
                id = fieldId;
                Database.update("UPDATE FIELD SET name = ?, surface = ?, price_per_hour = ? WHERE field_id = ?",
                        name, surface, price, id);
                Database.update("DELETE FROM SUPPORTS WHERE field_id = ?", id);
            }
            for (int s : sportIds) Database.update("INSERT INTO SUPPORTS (field_id, sport_id) VALUES (?,?)", id, s);
            return null;
        });
    }

    public static void deleteField(int id) throws SQLException {
        Database.update("DELETE FROM FIELD WHERE field_id = ?", id);
    }

    // ---- admin: referees ---------------------------------------------------
    public static List<Row> refereeTable() throws SQLException {
        return Database.query("""
            SELECT r.referee_id AS _id, r.name AS Referee, r.phone AS Phone, r.certification AS Certification,
                   r.fee_per_game AS `Fee / game`,
                   (SELECT GROUP_CONCAT(s.name ORDER BY s.name SEPARATOR ', ')
                      FROM QUALIFIED_FOR q JOIN SPORT s ON s.sport_id = q.sport_id
                     WHERE q.referee_id = r.referee_id) AS `Qualified for`,
                   (SELECT GROUP_CONCAT(v.name ORDER BY v.name SEPARATOR ', ')
                      FROM WORKS_FOR w JOIN VENUE v ON v.venue_id = w.venue_id
                     WHERE w.referee_id = r.referee_id) AS `Works for`
              FROM REFEREE r ORDER BY r.name""");
    }

    public static List<Integer> refereeSports(int id) throws SQLException {
        List<Integer> ids = new ArrayList<>();
        for (Row r : Database.query("SELECT sport_id FROM QUALIFIED_FOR WHERE referee_id = ?", id)) ids.add(r.getInt("sport_id"));
        return ids;
    }

    public static List<Integer> refereeVenues(int id) throws SQLException {
        List<Integer> ids = new ArrayList<>();
        for (Row r : Database.query("SELECT venue_id FROM WORKS_FOR WHERE referee_id = ?", id)) ids.add(r.getInt("venue_id"));
        return ids;
    }

    public static Row referee(int id) throws SQLException {
        return Database.one("SELECT * FROM REFEREE WHERE referee_id = ?", id);
    }

    public static void saveReferee(Integer refId, String name, String phone, String cert, BigDecimal fee,
                                   List<Integer> sportIds, List<Integer> venueIds) throws SQLException {
        Database.transaction(c -> {
            int id;
            if (refId == null) {
                id = Database.insert("INSERT INTO REFEREE (name, phone, certification, fee_per_game) VALUES (?,?,?,?)",
                        name, phone, cert, fee);
            } else {
                id = refId;
                Database.update("UPDATE REFEREE SET name = ?, phone = ?, certification = ?, fee_per_game = ? WHERE referee_id = ?",
                        name, phone, cert, fee, id);
                Database.update("DELETE FROM QUALIFIED_FOR WHERE referee_id = ?", id);
                Database.update("DELETE FROM WORKS_FOR WHERE referee_id = ?", id);
            }
            for (int s : sportIds) Database.update("INSERT INTO QUALIFIED_FOR (referee_id, sport_id) VALUES (?,?)", id, s);
            for (int v : venueIds) Database.update("INSERT INTO WORKS_FOR (referee_id, venue_id) VALUES (?,?)", id, v);
            return null;
        });
    }

    public static void deleteReferee(int id) throws SQLException {
        Database.update("DELETE FROM REFEREE WHERE referee_id = ?", id);
    }
}
