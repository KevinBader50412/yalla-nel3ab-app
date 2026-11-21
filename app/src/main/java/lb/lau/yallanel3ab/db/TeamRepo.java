package lb.lau.yallanel3ab.db;

import lb.lau.yallanel3ab.db.Database.Row;
import lb.lau.yallanel3ab.model.Option;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/** Teams and their members. */
public final class TeamRepo {
    private TeamRepo() {}

    private static final String TEAM_COLUMNS = """
            t.team_id AS _id, t.name AS Team, s.name AS Sport, l.label AS Level,
            (SELECT u.name FROM MEMBER_OF m JOIN USER u ON u.user_id = m.user_id
              WHERE m.team_id = t.team_id AND m.role = 'captain') AS Captain,
            (SELECT COUNT(*) FROM MEMBER_OF m WHERE m.team_id = t.team_id) AS Members""";

    public static List<Row> myTeams(int userId) throws SQLException {
        return Database.query("SELECT " + TEAM_COLUMNS + ", mo.role AS `My role`" + """
              FROM TEAM t
              JOIN SPORT s ON s.sport_id = t.sport_id
              JOIN LEVEL l ON l.level_id = t.level_id
              JOIN MEMBER_OF mo ON mo.team_id = t.team_id AND mo.user_id = ?
             ORDER BY t.name""", userId);
    }

    /** Teams the user could join: not a member yet, optionally one sport. */
    public static List<Row> otherTeams(int userId, Integer sportId) throws SQLException {
        return Database.query("SELECT " + TEAM_COLUMNS + """
              FROM TEAM t
              JOIN SPORT s ON s.sport_id = t.sport_id
              JOIN LEVEL l ON l.level_id = t.level_id
             WHERE NOT EXISTS (SELECT 1 FROM MEMBER_OF m WHERE m.team_id = t.team_id AND m.user_id = ?)
               AND (? IS NULL OR t.sport_id = ?)
             ORDER BY s.name, t.name""", userId, sportId, sportId);
    }

    public static List<Row> members(int teamId) throws SQLException {
        return Database.query("""
            SELECT u.user_id AS _id, u.name AS Member, m.role AS Role, DATE(m.joined_at) AS `Joined`,
                   COALESCE(l.label, '-') AS `Level in this sport`, u.city AS City
              FROM MEMBER_OF m
              JOIN USER u ON u.user_id = m.user_id
              JOIN TEAM t ON t.team_id = m.team_id
              LEFT JOIN SPORT_PROFILE sp ON sp.user_id = u.user_id AND sp.sport_id = t.sport_id
              LEFT JOIN LEVEL l ON l.level_id = sp.level_id
             WHERE m.team_id = ?
             ORDER BY m.role = 'captain' DESC, u.name""", teamId);
    }

    /** Creates a team; its creator becomes captain. One transaction. */
    public static int create(String name, int sportId, int levelId, int captainId) throws SQLException {
        return Database.transaction(c -> {
            int id = Database.insert("INSERT INTO TEAM (name, sport_id, level_id) VALUES (?,?,?)", name, sportId, levelId);
            Database.update("INSERT INTO MEMBER_OF (user_id, team_id, role) VALUES (?,?,'captain')", captainId, id);
            return id;
        });
    }

    public static void join(int userId, int teamId) throws SQLException {
        Database.update("INSERT INTO MEMBER_OF (user_id, team_id, role) VALUES (?,?,'member')", userId, teamId);
    }

    public static void leave(int userId, int teamId) throws SQLException {
        Database.update("DELETE FROM MEMBER_OF WHERE user_id = ? AND team_id = ?", userId, teamId);
    }

    /** The captain hands the role to another member (two updates, one transaction). */
    public static void makeCaptain(int teamId, int newCaptainId) throws SQLException {
        Database.transaction(c -> {
            Database.update("UPDATE MEMBER_OF SET role = 'member' WHERE team_id = ? AND role = 'captain'", teamId);
            Database.update("UPDATE MEMBER_OF SET role = 'captain' WHERE team_id = ? AND user_id = ?", teamId, newCaptainId);
            return null;
        });
    }

    public static boolean isCaptain(int userId, int teamId) throws SQLException {
        return Database.one("SELECT 1 FROM MEMBER_OF WHERE user_id = ? AND team_id = ? AND role = 'captain'",
                userId, teamId) != null;
    }

    /** Teams of a sport the user belongs to (to represent a side of a game). */
    public static List<Option> myTeamsFor(int userId, int sportId) throws SQLException {
        List<Option> list = new ArrayList<>();
        for (Row r : Database.query("""
                SELECT t.team_id, t.name FROM TEAM t JOIN MEMBER_OF m ON m.team_id = t.team_id
                 WHERE m.user_id = ? AND t.sport_id = ? ORDER BY t.name""", userId, sportId))
            list.add(new Option(r.getInt("team_id"), r.getString("name")));
        return list;
    }

    /** All teams of a sport except the given one (opponent for side B). */
    public static List<Option> teamsFor(int sportId) throws SQLException {
        List<Option> list = new ArrayList<>();
        for (Row r : Database.query("SELECT team_id, name FROM TEAM WHERE sport_id = ? ORDER BY name", sportId))
            list.add(new Option(r.getInt("team_id"), r.getString("name")));
        return list;
    }

    /** Teams the user captains (only captains register teams in tournaments). */
    public static List<Option> captainOf(int userId, int sportId) throws SQLException {
        List<Option> list = new ArrayList<>();
        for (Row r : Database.query("""
                SELECT t.team_id, t.name FROM TEAM t JOIN MEMBER_OF m ON m.team_id = t.team_id
                 WHERE m.user_id = ? AND m.role = 'captain' AND t.sport_id = ? ORDER BY t.name""", userId, sportId))
            list.add(new Option(r.getInt("team_id"), r.getString("name")));
        return list;
    }
}
