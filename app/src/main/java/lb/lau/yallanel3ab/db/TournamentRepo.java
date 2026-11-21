package lb.lau.yallanel3ab.db;

import lb.lau.yallanel3ab.db.Database.Row;
import lb.lau.yallanel3ab.model.Option;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Tournaments, their target levels, fields and registrations. */
public final class TournamentRepo {
    private TournamentRepo() {}

    /** "Notifications": open tournaments of the user's sports that target his level. */
    public static List<Row> alerts(int userId) throws SQLException {
        return Database.query("""
            SELECT a.tournament_id AS _id, a.tournament AS Tournament, a.sport AS Sport,
                   a.level AS `Your level`, a.start_date AS Starts, a.end_date AS Ends,
                   a.entry_fee AS `Entry fee`,
                   CONCAT(a.teams_registered, ' / ', a.max_teams) AS Teams
              FROM v_tournament_alerts a
             WHERE a.user_id = ?
             ORDER BY a.start_date""", userId);
    }

    private static final String COLUMNS = """
            t.tournament_id AS _id, t.sport_id AS _sport, t.name AS Tournament, s.name AS Sport,
            (SELECT GROUP_CONCAT(l.label ORDER BY l.rank_value SEPARATOR ', ')
               FROM TARGETS tg JOIN LEVEL l ON l.level_id = tg.level_id
              WHERE tg.tournament_id = t.tournament_id) AS Levels,
            t.start_date AS Starts, t.end_date AS Ends, t.entry_fee AS `Entry fee`,
            CONCAT((SELECT COUNT(*) FROM REGISTERS_IN r WHERE r.tournament_id = t.tournament_id), ' / ', t.max_teams) AS Teams,
            t.status AS Status""";

    public static List<Row> all() throws SQLException {
        return Database.query("SELECT " + COLUMNS + " FROM TOURNAMENT t JOIN SPORT s ON s.sport_id = t.sport_id ORDER BY t.start_date DESC");
    }

    public static List<Row> registrations(int tournamentId) throws SQLException {
        return Database.query("""
            SELECT r.team_id AS _id, tm.name AS Team, l.label AS Level,
                   DATE(r.registered_at) AS Registered, r.payment_status AS Payment
              FROM REGISTERS_IN r
              JOIN TEAM tm ON tm.team_id = r.team_id
              JOIN LEVEL l ON l.level_id = tm.level_id
             WHERE r.tournament_id = ?
             ORDER BY r.registered_at""", tournamentId);
    }

    public static List<Row> games(int tournamentId) throws SQLException {
        return Database.query("""
            SELECT g.game_id AS _id, g.start_time AS `When`, o.venue AS Venue, o.field AS Field,
                   COALESCE(ta.name, 'Open side') AS `Side A`, COALESCE(tb.name, 'Open side') AS `Side B`,
                   COALESCE(o.referee, '-') AS Referee, g.status AS Status
              FROM GAME g
              JOIN v_game_overview o ON o.game_id = g.game_id
              JOIN GAME_SIDE a ON a.game_id = g.game_id AND a.label = 'A'
              JOIN GAME_SIDE b ON b.game_id = g.game_id AND b.label = 'B'
              LEFT JOIN TEAM ta ON ta.team_id = a.team_id
              LEFT JOIN TEAM tb ON tb.team_id = b.team_id
             WHERE g.tournament_id = ?
             ORDER BY g.start_time""", tournamentId);
    }

    public static void register(int teamId, int tournamentId) throws SQLException {
        Database.update("INSERT INTO REGISTERS_IN (team_id, tournament_id) VALUES (?,?)", teamId, tournamentId);
    }

    public static void withdraw(int teamId, int tournamentId) throws SQLException {
        Database.update("DELETE FROM REGISTERS_IN WHERE team_id = ? AND tournament_id = ?", teamId, tournamentId);
    }

    public static void setPayment(int teamId, int tournamentId, String status) throws SQLException {
        Database.update("UPDATE REGISTERS_IN SET payment_status = ? WHERE team_id = ? AND tournament_id = ?",
                status, teamId, tournamentId);
    }

    /** Tournaments of a sport that use a field, for booking a tournament game. */
    public static List<Option> usingField(int sportId, int fieldId) throws SQLException {
        List<Option> list = new ArrayList<>();
        for (Row r : Database.query("""
                SELECT t.tournament_id, t.name FROM TOURNAMENT t
                  JOIN USES u ON u.tournament_id = t.tournament_id AND u.field_id = ?
                 WHERE t.sport_id = ? AND t.status IN ('open','full','ongoing') ORDER BY t.start_date""", fieldId, sportId))
            list.add(new Option(r.getInt("tournament_id"), r.getString("name")));
        return list;
    }

    /** Teams registered in a tournament (both sides of a tournament game come from here). */
    public static List<Option> registeredTeams(int tournamentId) throws SQLException {
        List<Option> list = new ArrayList<>();
        for (Row r : Database.query("""
                SELECT t.team_id, t.name FROM TEAM t JOIN REGISTERS_IN r ON r.team_id = t.team_id
                 WHERE r.tournament_id = ? ORDER BY t.name""", tournamentId))
            list.add(new Option(r.getInt("team_id"), r.getString("name")));
        return list;
    }

    // ---- admin ---------------------------------------------------------------
    public static Row get(int id) throws SQLException {
        return Database.one("SELECT * FROM TOURNAMENT WHERE tournament_id = ?", id);
    }

    public static List<Integer> levelIds(int id) throws SQLException {
        List<Integer> ids = new ArrayList<>();
        for (Row r : Database.query("SELECT level_id FROM TARGETS WHERE tournament_id = ?", id)) ids.add(r.getInt("level_id"));
        return ids;
    }

    public static List<Integer> fieldIds(int id) throws SQLException {
        List<Integer> ids = new ArrayList<>();
        for (Row r : Database.query("SELECT field_id FROM USES WHERE tournament_id = ?", id)) ids.add(r.getInt("field_id"));
        return ids;
    }

    /** Creates or updates a tournament with its target levels and fields, in one transaction. */
    public static void save(Integer id, String name, int sportId, LocalDate start, LocalDate end, int maxTeams,
                            BigDecimal fee, String status, List<Integer> levels, List<Integer> fields) throws SQLException {
        Database.transaction(c -> {
            int tid;
            if (id == null) {
                tid = Database.insert("""
                    INSERT INTO TOURNAMENT (name, sport_id, start_date, end_date, max_teams, entry_fee, status)
                    VALUES (?,?,?,?,?,?,?)""", name, sportId, start, end, maxTeams, fee, status);
            } else {
                tid = id;
                Database.update("""
                    UPDATE TOURNAMENT SET name = ?, sport_id = ?, start_date = ?, end_date = ?, max_teams = ?,
                           entry_fee = ?, status = ? WHERE tournament_id = ?""",
                        name, sportId, start, end, maxTeams, fee, status, tid);
                Database.update("DELETE FROM TARGETS WHERE tournament_id = ?", tid);
                Database.update("DELETE FROM USES WHERE tournament_id = ?", tid);
            }
            for (int l : levels) Database.update("INSERT INTO TARGETS (tournament_id, level_id) VALUES (?,?)", tid, l);
            for (int f : fields) Database.update("INSERT INTO USES (tournament_id, field_id) VALUES (?,?)", tid, f);
            return null;
        });
    }

    public static void delete(int id) throws SQLException {
        Database.update("DELETE FROM TOURNAMENT WHERE tournament_id = ?", id);
    }
}
