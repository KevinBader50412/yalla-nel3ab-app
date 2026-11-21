package lb.lau.yallanel3ab.db;

import lb.lau.yallanel3ab.db.Database.Row;

import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Games, sides, players, spectators and merge proposals. */
public final class GameRepo {
    private GameRepo() {}

    /** Columns shown in every game list (the view v_game_overview joins 7 tables). */
    private static final String GAME_COLUMNS = """
            o.game_id AS _id, o.organizer_id AS _organizer, o.sport_id AS _sport,
            o.start_time AS `When`, o.sport AS Sport, o.venue AS Venue, o.city AS City, o.field AS Field,
            COALESCE(o.min_level, 'Any') AS `Min level`,
            CONCAT(CAST(o.players_a AS CHAR), '/', CAST(o.players_per_side AS CHAR), '  vs  ', CAST(o.players_b AS CHAR), '/', CAST(o.players_per_side AS CHAR)) AS Players,
            2 * o.players_per_side - o.players_a - o.players_b AS `Free spots`,
            o.status AS Status""";

    /**
     * Upcoming games with optional filters. A null filter is ignored.
     * matchMyLevel keeps only games whose minimum level the user meets.
     */
    public static List<Row> search(Integer sportId, String city, LocalDate from, boolean onlyFree,
                                   boolean matchMyLevel, int userId) throws SQLException {
        StringBuilder sql = new StringBuilder("SELECT " + GAME_COLUMNS + """
              FROM v_game_overview o
             WHERE o.status IN ('open','full') AND o.start_time >= ?""");
        List<Object> params = new ArrayList<>();
        params.add(from == null ? LocalDateTime.now() : from.atStartOfDay());
        if (sportId != null) { sql.append(" AND o.sport_id = ?"); params.add(sportId); }
        if (city != null)    { sql.append(" AND o.city = ?");     params.add(city); }
        if (onlyFree)        { sql.append(" AND o.status = 'open'"); }
        if (matchMyLevel) {
            sql.append("""
                 AND (o.min_rank IS NULL OR EXISTS (
                      SELECT 1 FROM SPORT_PROFILE sp JOIN LEVEL l ON l.level_id = sp.level_id
                       WHERE sp.user_id = ? AND sp.sport_id = o.sport_id AND l.rank_value >= o.min_rank))""");
            params.add(userId);
        }
        sql.append(" ORDER BY o.start_time");
        return Database.query(sql.toString(), params.toArray());
    }

    /** Games the user plays in, organizes or watches, with his role. */
    public static List<Row> myGames(int userId, boolean past) throws SQLException {
        String when = past ? "o.start_time < NOW() OR o.status IN ('played','cancelled','merged')"
                           : "o.start_time >= NOW() AND o.status IN ('open','full','confirmed')";
        return Database.query("SELECT " + GAME_COLUMNS + """
                 , CONCAT_WS(', ',
                     IF(o.organizer_id = ?, 'Organizer', NULL),
                     (SELECT CONCAT('Player side ', p.label, IF(p.status = 'waiting', ' (waiting list)', ''))
                        FROM PLAYS_ON p WHERE p.game_id = o.game_id AND p.user_id = ? AND p.status <> 'left' LIMIT 1),
                     (SELECT 'Spectator' FROM WATCHES w WHERE w.game_id = o.game_id AND w.user_id = ?)) AS `My role`
              FROM v_game_overview o
             WHERE (o.organizer_id = ?
                    OR EXISTS (SELECT 1 FROM PLAYS_ON p WHERE p.game_id = o.game_id AND p.user_id = ? AND p.status <> 'left')
                    OR EXISTS (SELECT 1 FROM WATCHES w WHERE w.game_id = o.game_id AND w.user_id = ?))
               AND (""" + when + ")" + (past ? " ORDER BY o.start_time DESC" : " ORDER BY o.start_time"),
                userId, userId, userId, userId, userId, userId);
    }

    public static Row details(int gameId) throws SQLException {
        return Database.one("SELECT * FROM v_game_overview WHERE game_id = ?", gameId);
    }

    /** Players of one game, side by side. */
    public static List<Row> lineup(int gameId) throws SQLException {
        return Database.query("""
            SELECT p.label AS Side, COALESCE(t.name, IF(gs.open_to_public, 'Open to everyone', 'Private')) AS Team,
                   u.name AS Player, COALESCE(l.label, '-') AS Level, p.status AS Status
              FROM PLAYS_ON p
              JOIN USER u       ON u.user_id = p.user_id
              JOIN GAME g       ON g.game_id = p.game_id
              JOIN GAME_SIDE gs ON gs.game_id = p.game_id AND gs.label = p.label
              LEFT JOIN TEAM t  ON t.team_id = gs.team_id
              LEFT JOIN SPORT_PROFILE sp ON sp.user_id = u.user_id AND sp.sport_id = g.sport_id
              LEFT JOIN LEVEL l ON l.level_id = sp.level_id
             WHERE p.game_id = ? AND p.status <> 'left'
             ORDER BY p.label, FIELD(p.status, 'confirmed', 'waiting'), u.name""", gameId);
    }

    public static Row side(int gameId, String label) throws SQLException {
        return Database.one("""
            SELECT gs.open_to_public, gs.team_id, t.name AS team
              FROM GAME_SIDE gs LEFT JOIN TEAM t ON t.team_id = gs.team_id
             WHERE gs.game_id = ? AND gs.label = ?""", gameId, label);
    }

    /** Join a side (confirmed) or its waiting list. The triggers check every rule. */
    public static void join(int userId, int gameId, String label, boolean waitingList) throws SQLException {
        String status = waitingList ? "waiting" : "confirmed";
        int changed = Database.update(
                "UPDATE PLAYS_ON SET status = ?, joined_at = NOW() WHERE user_id = ? AND game_id = ? AND label = ? AND status = 'left'",
                status, userId, gameId, label);
        if (changed == 0)
            Database.update("INSERT INTO PLAYS_ON (user_id, game_id, label, status) VALUES (?,?,?,?)",
                    userId, gameId, label, status);
    }

    /**
     * Leave a game. The first person on the waiting list of that side
     * takes the free place, in the same transaction.
     */
    public static String leave(int userId, int gameId) throws SQLException {
        return Database.transaction(c -> {
            Row me = Database.one("SELECT label, status FROM PLAYS_ON WHERE user_id = ? AND game_id = ? AND status <> 'left'",
                    userId, gameId);
            if (me == null) return null;
            Database.update("DELETE FROM PLAYS_ON WHERE user_id = ? AND game_id = ?", userId, gameId);
            if (!"confirmed".equals(me.getString("status"))) return null;
            Row next = Database.one("""
                SELECT p.user_id, u.name FROM PLAYS_ON p JOIN USER u ON u.user_id = p.user_id
                 WHERE p.game_id = ? AND p.label = ? AND p.status = 'waiting'
                 ORDER BY p.joined_at LIMIT 1""", gameId, me.getString("label"));
            if (next == null) return null;
            Database.update("UPDATE PLAYS_ON SET status = 'confirmed' WHERE user_id = ? AND game_id = ?",
                    next.getInt("user_id"), gameId);
            return next.getString("name");
        });
    }

    public static void watch(int userId, int gameId) throws SQLException {
        Database.update("INSERT INTO WATCHES (user_id, game_id) VALUES (?,?)", userId, gameId);
    }

    public static void stopWatching(int userId, int gameId) throws SQLException {
        Database.update("DELETE FROM WATCHES WHERE user_id = ? AND game_id = ?", userId, gameId);
    }

    /** Everything needed to book a game. */
    public record NewGame(LocalDateTime start, LocalDateTime end, int playersPerSide, LocalDateTime fillDeadline,
                          int fieldId, int sportId, Integer levelId, int organizerId, Integer refereeId,
                          Integer tournamentId, Integer teamA, boolean teamAOpen, Integer teamB,
                          boolean organizerPlays) {}

    /**
     * Books a game: the GAME row (the trigger creates both sides), the teams
     * representing the sides, and the organizer as first player. One transaction.
     */
    public static int create(NewGame g) throws SQLException {
        return Database.transaction(c -> {
            int id = Database.insert("""
                INSERT INTO GAME (start_time, end_time, players_per_side, fill_deadline, field_id, sport_id,
                                  level_id, organizer_id, referee_id, tournament_id)
                VALUES (?,?,?,?,?,?,?,?,?,?)""",
                    g.start(), g.end(), g.playersPerSide(), g.fillDeadline(), g.fieldId(), g.sportId(),
                    g.levelId(), g.organizerId(), g.refereeId(), g.tournamentId());
            if (g.teamA() != null)
                Database.update("UPDATE GAME_SIDE SET team_id = ?, open_to_public = ? WHERE game_id = ? AND label = 'A'",
                        g.teamA(), g.teamAOpen(), id);
            if (g.teamB() != null)
                Database.update("UPDATE GAME_SIDE SET team_id = ?, open_to_public = FALSE WHERE game_id = ? AND label = 'B'",
                        g.teamB(), id);
            if (g.organizerPlays())
                Database.update("INSERT INTO PLAYS_ON (user_id, game_id, label) VALUES (?,?,'A')", g.organizerId(), id);
            return id;
        });
    }

    public static void cancel(int gameId, String reason) throws SQLException {
        Database.update("UPDATE GAME SET status = 'cancelled', cancel_reason = ? WHERE game_id = ?", reason, gameId);
    }

    /** Organizer decides to play even though the game is not full. */
    public static void confirmAnyway(int gameId) throws SQLException {
        Database.update("UPDATE GAME SET status = 'confirmed' WHERE game_id = ? AND status IN ('open','full')", gameId);
    }

    // ---- merging short games --------------------------------------------------
    /** Other open games of the same sport that day, with how many players both have together. */
    public static List<Row> mergeCandidates(int gameId) throws SQLException {
        return Database.query("""
            SELECT b.game_id AS _id, b.start_time AS `When`, b.venue AS Venue, b.field AS Field,
                   b.organizer AS Organizer,
                   b.players_a + b.players_b AS Players,
                   a.players_a + a.players_b + b.players_a + b.players_b AS `Together`,
                   2 * b.players_per_side AS `Needed`
              FROM v_game_overview a
              JOIN v_game_overview b ON b.sport_id = a.sport_id AND b.game_id <> a.game_id
                                    AND DATE(b.start_time) = DATE(a.start_time) AND b.status = 'open'
             WHERE a.game_id = ?
             ORDER BY ABS(TIMESTAMPDIFF(MINUTE, a.start_time, b.start_time))""", gameId);
    }

    public static void proposeMerge(int myGame, int otherGame, LocalDateTime start, LocalDateTime end) throws SQLException {
        Database.update("""
            INSERT INTO MERGES_WITH (proposer_game_id, receiver_game_id, proposed_start, proposed_end)
            VALUES (?,?,?,?)""", myGame, otherGame, start, end);
    }

    /** Merge proposals sent to or by games the user organizes. */
    public static List<Row> mergeRequests(int userId) throws SQLException {
        return Database.query("""
            SELECT m.proposer_game_id AS _proposer, m.receiver_game_id AS _receiver,
                   IF(r.organizer_id = ?, 'Received', 'Sent') AS Direction,
                   CONCAT('#', m.proposer_game_id, ' ', p.sport, ' at ', p.venue) AS `From game`,
                   CONCAT('#', m.receiver_game_id, ' at ', r.venue) AS `Into game`,
                   m.proposed_start AS `New time`,
                   p.players_a + p.players_b + r.players_a + r.players_b AS `Players together`,
                   m.status AS Status
              FROM MERGES_WITH m
              JOIN v_game_overview p ON p.game_id = m.proposer_game_id
              JOIN v_game_overview r ON r.game_id = m.receiver_game_id
             WHERE p.organizer_id = ? OR r.organizer_id = ?
             ORDER BY m.status = 'pending' DESC, m.created_at DESC""", userId, userId, userId);
    }

    /** Runs the stored procedure accept_merge (one transaction inside MySQL). */
    public static void acceptMerge(int proposer, int receiver) throws SQLException {
        Database.call("accept_merge", proposer, receiver);
    }

    public static void declineMerge(int proposer, int receiver) throws SQLException {
        Database.update("UPDATE MERGES_WITH SET status = 'declined' WHERE proposer_game_id = ? AND receiver_game_id = ?",
                proposer, receiver);
    }

    /** Open games past their fill deadline that are still missing players. */
    public static List<Row> shortGames(int organizerId) throws SQLException {
        return Database.query("""
            SELECT game_id, sport, start_time, 2 * players_per_side - players_a - players_b AS missing
              FROM v_game_overview
             WHERE organizer_id = ? AND status = 'open' AND fill_deadline <= NOW() AND start_time > NOW()""",
                organizerId);
    }
}
