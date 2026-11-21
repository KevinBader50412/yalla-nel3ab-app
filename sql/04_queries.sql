-- =====================================================================
--  Yalla Nel3ab - 04_queries.sql
--  Expert-user test queries, run directly in the RDBMS (MySQL Workbench
--  or the mysql client). Grouped by the query types of the course.
-- =====================================================================
USE yalla_nel3ab;

-- ---------------------------------------------------------------------
--  A. Selection (WHERE) and projection (chosen columns)
-- ---------------------------------------------------------------------
-- Q1  Name and city of every user living in Beirut
SELECT name, city FROM USER WHERE city = 'Beirut';

-- Q2  Fields that cost less than 40 USD per hour
SELECT name, surface, price_per_hour FROM FIELD WHERE price_per_hour < 40 ORDER BY price_per_hour;

-- Q3  Distinct cities that have a venue (projection with DISTINCT)
SELECT DISTINCT city FROM VENUE ORDER BY city;

-- ---------------------------------------------------------------------
--  B. Conjunctive (AND) and disjunctive (OR) conditions
-- ---------------------------------------------------------------------
-- Q4  Upcoming open games with no minimum level (AND)
SELECT game_id, start_time, status FROM GAME
 WHERE status = 'open' AND level_id IS NULL AND start_time > NOW();

-- Q5  Users from Zahle OR Jbeil
SELECT user_id, name, city FROM USER WHERE city = 'Zahle' OR city = 'Jbeil';

-- Q6  Mixed: games in the next 30 days that are full OR have a referee
SELECT game_id, start_time, status, referee_id FROM GAME
 WHERE start_time BETWEEN NOW() AND NOW() + INTERVAL 30 DAY
   AND (status = 'full' OR referee_id IS NOT NULL);

-- Q7  Pattern matching: venues whose name contains "Court" or "Club"
SELECT name, city FROM VENUE WHERE name LIKE '%Court%' OR name LIKE '%Club%';

-- ---------------------------------------------------------------------
--  C. Joins over several tables
-- ---------------------------------------------------------------------
-- Q8  Every upcoming game with its sport, venue, city and organizer (4-way join)
SELECT g.game_id, s.name AS sport, v.name AS venue, v.city, u.name AS organizer, g.start_time
  FROM GAME g
  JOIN SPORT s ON s.sport_id = g.sport_id
  JOIN FIELD f ON f.field_id = g.field_id
  JOIN VENUE v ON v.venue_id = f.venue_id
  JOIN USER  u ON u.user_id  = g.organizer_id
 WHERE g.start_time > NOW() AND g.status IN ('open','full')
 ORDER BY g.start_time;

-- Q9  Line-up of game 5: each player with his side and the team represented (join through the weak entity)
SELECT p.label AS side, t.name AS team, u.name AS player, p.status
  FROM PLAYS_ON p
  JOIN USER u       ON u.user_id = p.user_id
  JOIN GAME_SIDE gs ON gs.game_id = p.game_id AND gs.label = p.label
  LEFT JOIN TEAM t  ON t.team_id = gs.team_id
 WHERE p.game_id = 5
 ORDER BY p.label, p.status, u.name;

-- Q10 Level of each user in each sport (SPORT_PROFILE joins three tables)
SELECT u.name, s.name AS sport, l.label AS level
  FROM SPORT_PROFILE sp
  JOIN USER u  ON u.user_id = sp.user_id
  JOIN SPORT s ON s.sport_id = sp.sport_id
  JOIN LEVEL l ON l.level_id = sp.level_id
 ORDER BY u.name, s.name;

-- Q11 Referees and the venues they work for, with the sports they can referee
SELECT r.name AS referee, v.name AS venue, GROUP_CONCAT(DISTINCT s.name ORDER BY s.name) AS sports
  FROM REFEREE r
  JOIN WORKS_FOR w     ON w.referee_id = r.referee_id
  JOIN VENUE v         ON v.venue_id = w.venue_id
  JOIN QUALIFIED_FOR q ON q.referee_id = r.referee_id
  JOIN SPORT s         ON s.sport_id = q.sport_id
 GROUP BY r.name, v.name;

-- Q12 Outer join: every field and how many games it hosts (fields with none show 0)
SELECT v.name AS venue, f.name AS field, COUNT(g.game_id) AS games
  FROM FIELD f
  JOIN VENUE v ON v.venue_id = f.venue_id
  LEFT JOIN GAME g ON g.field_id = f.field_id AND g.status <> 'cancelled'
 GROUP BY f.field_id, v.name, f.name
 ORDER BY games DESC, venue;

-- Q13 Self-join: pairs of users from the same city who play the same sport
SELECT a.name AS player1, b.name AS player2, a.city, s.name AS sport
  FROM USER a
  JOIN USER b ON a.city = b.city AND a.user_id < b.user_id
  JOIN SPORT_PROFILE pa ON pa.user_id = a.user_id
  JOIN SPORT_PROFILE pb ON pb.user_id = b.user_id AND pb.sport_id = pa.sport_id
  JOIN SPORT s ON s.sport_id = pa.sport_id
 WHERE a.city = 'Zahle';

-- ---------------------------------------------------------------------
--  D. Aggregation, grouping, nested queries
-- ---------------------------------------------------------------------
-- Q14 Number of games played per sport
SELECT s.name AS sport, COUNT(*) AS games_played
  FROM GAME g JOIN SPORT s ON s.sport_id = g.sport_id
 WHERE g.status = 'played'
 GROUP BY s.name;

-- Q15 Open games with the number of free spots (HAVING keeps only those still missing players)
SELECT g.game_id, s.name AS sport, 2 * g.players_per_side - COUNT(p.user_id) AS free_spots
  FROM GAME g
  JOIN SPORT s ON s.sport_id = g.sport_id
  LEFT JOIN PLAYS_ON p ON p.game_id = g.game_id AND p.status = 'confirmed'
 WHERE g.status = 'open'
 GROUP BY g.game_id, s.name, g.players_per_side
HAVING free_spots > 0
 ORDER BY free_spots DESC;

-- Q16 Most active players (number of confirmed games)
SELECT u.name, COUNT(*) AS games
  FROM PLAYS_ON p JOIN USER u ON u.user_id = p.user_id
 WHERE p.status = 'confirmed'
 GROUP BY u.user_id, u.name
 ORDER BY games DESC, u.name
 LIMIT 5;

-- Q17 Revenue booked per venue (field price x game duration), excluding cancelled games
SELECT v.name AS venue,
       ROUND(SUM(f.price_per_hour * TIMESTAMPDIFF(MINUTE, g.start_time, g.end_time) / 60), 2) AS revenue_usd
  FROM GAME g
  JOIN FIELD f ON f.field_id = g.field_id
  JOIN VENUE v ON v.venue_id = f.venue_id
 WHERE g.status NOT IN ('cancelled','merged')
 GROUP BY v.name
 ORDER BY revenue_usd DESC;

-- Q18 Nested query (IN): users who have never organized a game
SELECT name FROM USER
 WHERE user_id NOT IN (SELECT organizer_id FROM GAME)
 ORDER BY name;

-- Q19 Correlated subquery (EXISTS): teams registered in at least one tournament
SELECT t.name FROM TEAM t
 WHERE EXISTS (SELECT 1 FROM REGISTERS_IN r WHERE r.team_id = t.team_id);

-- Q20 Division-style query: users who play every sport offered in Jounieh
SELECT u.name FROM USER u
 WHERE NOT EXISTS (
   SELECT su.sport_id FROM SUPPORTS su
     JOIN FIELD f ON f.field_id = su.field_id
     JOIN VENUE v ON v.venue_id = f.venue_id
    WHERE v.city = 'Jounieh'
      AND su.sport_id NOT IN (SELECT sport_id FROM SPORT_PROFILE WHERE user_id = u.user_id));

-- Q21 Tournament notifications for user 3 (the core "notify by level" feature)
SELECT tournament, sport, level, start_date, entry_fee, teams_registered, max_teams
  FROM v_tournament_alerts WHERE user_id = 3;

-- Q22 Short-staffed games: missing players after the fill deadline would pass, with merge candidates
SELECT a.game_id, b.game_id AS could_merge_with, a.start_time, b.start_time AS other_start,
       (SELECT COUNT(*) FROM PLAYS_ON p WHERE p.game_id = a.game_id AND p.status='confirmed')
     + (SELECT COUNT(*) FROM PLAYS_ON p WHERE p.game_id = b.game_id AND p.status='confirmed') AS players_together
  FROM GAME a
  JOIN GAME b ON b.sport_id = a.sport_id AND b.game_id <> a.game_id
             AND DATE(b.start_time) = DATE(a.start_time)
  JOIN FIELD fa ON fa.field_id = a.field_id
  JOIN FIELD fb ON fb.field_id = b.field_id AND fb.venue_id = fa.venue_id
 WHERE a.status = 'open' AND b.status = 'open';

-- ---------------------------------------------------------------------
--  E. Insertion, update, deletion (run in a transaction, then rolled back
--     so the sample data stays the same for the demo)
-- ---------------------------------------------------------------------
START TRANSACTION;

-- Q23 Insert a new user and give him a football profile
INSERT INTO USER (name, email, phone, birthdate, city)
VALUES ('Peter Haddad','peter.haddad@mail.com','+961 70 999 000','2004-02-14','Beirut');
INSERT INTO SPORT_PROFILE (user_id, sport_id, level_id)
VALUES (LAST_INSERT_ID(), 1, 2);

-- Q24 He joins side B of game 4: the triggers check level, capacity and overlaps
INSERT INTO PLAYS_ON (user_id, game_id, label) SELECT user_id, 4, 'B' FROM USER WHERE email = 'peter.haddad@mail.com';
SELECT game_id, players_a, players_b, status FROM v_game_overview WHERE game_id = 4;

-- Q25 Update: raise the price of every field in Kaslik by 10%
UPDATE FIELD f JOIN VENUE v ON v.venue_id = f.venue_id
   SET f.price_per_hour = f.price_per_hour * 1.10
 WHERE v.city = 'Kaslik';
SELECT f.name, f.price_per_hour FROM FIELD f JOIN VENUE v ON v.venue_id = f.venue_id WHERE v.city = 'Kaslik';

-- Q26 Update: mark Cedars FC's Winter Futsal Cup fee as paid
UPDATE REGISTERS_IN SET payment_status = 'paid' WHERE team_id = 3 AND tournament_id = 1;

-- Q27 Update: cancel game 7 with a reason
UPDATE GAME SET status = 'cancelled', cancel_reason = 'Not enough players' WHERE game_id = 7;

-- Q28 Delete: a player leaves game 4 (the game status is recomputed by trigger)
DELETE FROM PLAYS_ON WHERE game_id = 4 AND user_id = 10;

-- Q29 Delete: remove a spectator who will not come
DELETE FROM WATCHES WHERE user_id = 19 AND game_id = 5;

ROLLBACK;
-- (The merge procedure accept_merge is tested in 05_constraint_tests.sql:
--  it runs its own transaction, which would end this one early.)
