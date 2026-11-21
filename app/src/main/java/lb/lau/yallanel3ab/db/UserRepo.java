package lb.lau.yallanel3ab.db;

import lb.lau.yallanel3ab.db.Database.Row;
import lb.lau.yallanel3ab.model.Option;

import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Users and their sport profiles (level per sport). */
public final class UserRepo {
    private UserRepo() {}

    public static List<Option> allUsers() throws SQLException {
        List<Option> list = new ArrayList<>();
        for (Row r : Database.query("SELECT user_id, name, city FROM USER ORDER BY name"))
            list.add(new Option(r.getInt("user_id"), r.getString("name") + "  -  " + r.getString("city")));
        return list;
    }

    public static Row get(int userId) throws SQLException {
        return Database.one("SELECT * FROM USER WHERE user_id = ?", userId);
    }

    public static int create(String name, String email, String phone, LocalDate birthdate, String city) throws SQLException {
        return Database.insert("INSERT INTO USER (name, email, phone, birthdate, city) VALUES (?,?,?,?,?)",
                name, email, phone, birthdate, city);
    }

    public static void update(int userId, String name, String email, String phone, LocalDate birthdate, String city) throws SQLException {
        Database.update("UPDATE USER SET name = ?, email = ?, phone = ?, birthdate = ?, city = ? WHERE user_id = ?",
                name, email, phone, birthdate, city, userId);
    }

    public static List<Row> profiles(int userId) throws SQLException {
        return Database.query("""
            SELECT sp.profile_id AS _id, sp.sport_id AS _sport, s.name AS Sport, l.label AS Level,
                   DATE(sp.created_at) AS Since
              FROM SPORT_PROFILE sp
              JOIN SPORT s ON s.sport_id = sp.sport_id
              JOIN LEVEL l ON l.level_id = sp.level_id
             WHERE sp.user_id = ?
             ORDER BY s.name""", userId);
    }

    /** Adds the sport, or changes the level if the user already has a profile for it. */
    public static void saveProfile(int userId, int sportId, int levelId) throws SQLException {
        int changed = Database.update("UPDATE SPORT_PROFILE SET level_id = ? WHERE user_id = ? AND sport_id = ?",
                levelId, userId, sportId);
        if (changed == 0)
            Database.update("INSERT INTO SPORT_PROFILE (user_id, sport_id, level_id) VALUES (?,?,?)", userId, sportId, levelId);
    }

    public static void deleteProfile(int profileId) throws SQLException {
        Database.update("DELETE FROM SPORT_PROFILE WHERE profile_id = ?", profileId);
    }

    /** Small numbers for the header of the home screen. */
    public static Row stats(int userId) throws SQLException {
        return Database.one("""
            SELECT
              (SELECT COUNT(*) FROM PLAYS_ON p JOIN GAME g ON g.game_id = p.game_id
                WHERE p.user_id = ? AND p.status = 'confirmed' AND g.status = 'played') AS played,
              (SELECT COUNT(*) FROM PLAYS_ON p JOIN GAME g ON g.game_id = p.game_id
                WHERE p.user_id = ? AND p.status IN ('confirmed','waiting') AND g.status IN ('open','full','confirmed')) AS upcoming,
              (SELECT COUNT(*) FROM MEMBER_OF WHERE user_id = ?) AS teams,
              (SELECT COUNT(*) FROM v_tournament_alerts WHERE user_id = ?) AS alerts""",
                userId, userId, userId, userId);
    }
}
