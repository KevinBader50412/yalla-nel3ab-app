package lb.lau.yallanel3ab.db;

import lb.lau.yallanel3ab.db.Database.Row;

import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Ready-made statistics for the admin "Reports" screen. */
public final class ReportRepo {
    private ReportRepo() {}

    /** Report title -> SQL. Each one is a grouping / join / nested query. */
    public static final Map<String, String> REPORTS = new LinkedHashMap<>();
    static {
        REPORTS.put("Bookings and revenue per venue", """
            SELECT v.name AS Venue, v.city AS City, COUNT(g.game_id) AS Games,
                   COALESCE(ROUND(SUM(f.price_per_hour * TIMESTAMPDIFF(MINUTE, g.start_time, g.end_time) / 60), 2), 0) AS `Revenue (USD)`
              FROM VENUE v
              JOIN FIELD f ON f.venue_id = v.venue_id
              LEFT JOIN GAME g ON g.field_id = f.field_id AND g.status NOT IN ('cancelled','merged')
             GROUP BY v.venue_id, v.name, v.city
             ORDER BY `Revenue (USD)` DESC""");
        REPORTS.put("Games per sport and status", """
            SELECT s.name AS Sport,
                   SUM(g.status = 'played') AS Played, SUM(g.status IN ('open','full','confirmed')) AS Upcoming,
                   SUM(g.status = 'cancelled') AS Cancelled, SUM(g.status = 'merged') AS Merged
              FROM SPORT s LEFT JOIN GAME g ON g.sport_id = s.sport_id
             GROUP BY s.sport_id, s.name ORDER BY s.name""");
        REPORTS.put("Most active players", """
            SELECT u.name AS Player, u.city AS City, COUNT(*) AS `Games (confirmed)`,
                   COUNT(DISTINCT g.sport_id) AS Sports
              FROM PLAYS_ON p JOIN USER u ON u.user_id = p.user_id JOIN GAME g ON g.game_id = p.game_id
             WHERE p.status = 'confirmed' AND g.status NOT IN ('cancelled','merged')
             GROUP BY u.user_id, u.name, u.city
             ORDER BY `Games (confirmed)` DESC, u.name LIMIT 10""");
        REPORTS.put("Players per level and sport", """
            SELECT s.name AS Sport, l.label AS Level, COUNT(*) AS Players
              FROM SPORT_PROFILE sp JOIN SPORT s ON s.sport_id = sp.sport_id JOIN LEVEL l ON l.level_id = sp.level_id
             GROUP BY s.name, l.label, l.rank_value ORDER BY s.name, l.rank_value""");
        REPORTS.put("Open games still missing players", """
            SELECT game_id AS Game, sport AS Sport, venue AS Venue, start_time AS `When`,
                   2 * players_per_side - players_a - players_b AS `Missing players`, fill_deadline AS Deadline
              FROM v_game_overview WHERE status = 'open' AND start_time > NOW()
             ORDER BY `Missing players` DESC""");
        REPORTS.put("Referee workload and earnings", """
            SELECT r.name AS Referee, COUNT(g.game_id) AS Games, r.fee_per_game * COUNT(g.game_id) AS `Earned (USD)`
              FROM REFEREE r LEFT JOIN GAME g ON g.referee_id = r.referee_id AND g.status NOT IN ('cancelled','merged')
             GROUP BY r.referee_id, r.name, r.fee_per_game ORDER BY Games DESC""");
        REPORTS.put("Tournament registrations and fees collected", """
            SELECT t.name AS Tournament, t.status AS Status, COUNT(r.team_id) AS Teams, t.max_teams AS `Max teams`,
                   COALESCE(SUM(r.payment_status = 'paid'), 0) AS Paid, COALESCE(t.entry_fee * SUM(r.payment_status = 'paid'), 0) AS `Collected (USD)`
              FROM TOURNAMENT t LEFT JOIN REGISTERS_IN r ON r.tournament_id = t.tournament_id
             GROUP BY t.tournament_id, t.name, t.status, t.max_teams, t.entry_fee ORDER BY t.start_date""");
        REPORTS.put("Users who never joined a game", """
            SELECT u.name AS User, u.city AS City, u.email AS Email
              FROM USER u WHERE NOT EXISTS (SELECT 1 FROM PLAYS_ON p WHERE p.user_id = u.user_id)
             ORDER BY u.name""");
    }

    public static List<Row> run(String title) throws SQLException {
        return Database.query(REPORTS.get(title));
    }
}
