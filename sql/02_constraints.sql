-- =====================================================================
--  Yalla Nel3ab - 02_constraints.sql
--  User-defined (business) constraints that a CHECK or a foreign key
--  cannot express, enforced with stored procedures and triggers.
--  Every violation raises SQLSTATE 45000 with a message starting with
--  the constraint number, so the Java app can show it to the user.
--
--   C1  A game's sport must be supported by its field
--   C2  Two games on the same field cannot overlap in time
--   C3  A referee must be qualified for the game's sport
--   C4  A referee must work for the venue of the game's field
--   C5  A referee cannot officiate two overlapping games
--   C6  A tournament game must be of the tournament's sport, on a field
--       the tournament uses, and within the tournament dates
--   C7  Every game has exactly two sides, A and B (created automatically)
--   C8  A team representing a side must practise the game's sport
--   C9  A side cannot hold more confirmed players than players_per_side
--   C10 A player cannot be on both sides of the same game
--   C11 A player cannot play two overlapping games
--   C12 A player must meet the game's minimum level for that sport
--   C13 Nobody can join a cancelled, merged or already played game
--   C14 A team has at most one captain
--   C15 A team registering in a tournament must practise its sport,
--       compete at one of its target levels, and find a free place
--   C16 A game cannot merge with itself; merged games share a sport
--   C17 A player of a game cannot also be registered as its spectator
--   C18 A private side (team only) accepts only members of that team
--  The game status (open/full) is kept up to date automatically.
-- =====================================================================
USE yalla_nel3ab;

DROP PROCEDURE IF EXISTS check_game;
DROP PROCEDURE IF EXISTS refresh_game_status;
DROP PROCEDURE IF EXISTS check_player;
DROP PROCEDURE IF EXISTS accept_merge;

DELIMITER $$

-- ---------------------------------------------------------------------
--  Checks shared by INSERT and UPDATE on GAME (C1-C6)
-- ---------------------------------------------------------------------
CREATE PROCEDURE check_game(IN p_id INT, IN p_start DATETIME, IN p_end DATETIME,
                            IN p_field INT, IN p_sport INT, IN p_ref INT,
                            IN p_tour INT, IN p_status VARCHAR(20))
BEGIN
  DECLARE v_venue INT;
  SELECT venue_id INTO v_venue FROM FIELD WHERE field_id = p_field;

  -- C1
  IF NOT EXISTS (SELECT 1 FROM SUPPORTS WHERE field_id = p_field AND sport_id = p_sport) THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'C1: this field does not support the chosen sport';
  END IF;

  IF p_status NOT IN ('cancelled','merged') THEN
    -- C2
    IF EXISTS (SELECT 1 FROM GAME g
               WHERE g.field_id = p_field AND g.game_id <> p_id
                 AND g.status NOT IN ('cancelled','merged')
                 AND g.start_time < p_end AND g.end_time > p_start) THEN
      SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'C2: the field is already booked during this time slot';
    END IF;

    IF p_ref IS NOT NULL THEN
      -- C3
      IF NOT EXISTS (SELECT 1 FROM QUALIFIED_FOR WHERE referee_id = p_ref AND sport_id = p_sport) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'C3: the referee is not qualified for this sport';
      END IF;
      -- C4
      IF NOT EXISTS (SELECT 1 FROM WORKS_FOR WHERE referee_id = p_ref AND venue_id = v_venue) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'C4: the referee does not work for this venue';
      END IF;
      -- C5
      IF EXISTS (SELECT 1 FROM GAME g
                 WHERE g.referee_id = p_ref AND g.game_id <> p_id
                   AND g.status NOT IN ('cancelled','merged')
                   AND g.start_time < p_end AND g.end_time > p_start) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'C5: the referee already officiates another game at this time';
      END IF;
    END IF;
  END IF;

  -- C6
  IF p_tour IS NOT NULL THEN
    IF NOT EXISTS (SELECT 1 FROM TOURNAMENT t
                   WHERE t.tournament_id = p_tour AND t.sport_id = p_sport
                     AND DATE(p_start) BETWEEN t.start_date AND t.end_date) THEN
      SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'C6: game sport or date does not match the tournament';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM USES WHERE tournament_id = p_tour AND field_id = p_field) THEN
      SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'C6: the tournament does not use this field';
    END IF;
  END IF;
END$$

-- ---------------------------------------------------------------------
--  Keeps GAME.status between 'open' and 'full' (only for active games)
-- ---------------------------------------------------------------------
CREATE PROCEDURE refresh_game_status(IN p_game INT)
BEGIN
  DECLARE v_needed INT;
  DECLARE v_have INT;
  SELECT 2 * players_per_side INTO v_needed FROM GAME WHERE game_id = p_game;
  SELECT COUNT(*) INTO v_have FROM PLAYS_ON WHERE game_id = p_game AND status = 'confirmed';
  UPDATE GAME
     SET status = IF(v_have >= v_needed, 'full', 'open')
   WHERE game_id = p_game AND status IN ('open','full');
END$$

-- ---------------------------------------------------------------------
--  Checks for a player taking a confirmed place on a side (C9-C13, C18)
-- ---------------------------------------------------------------------
CREATE PROCEDURE check_player(IN p_user INT, IN p_game INT, IN p_label CHAR(1))
BEGIN
  DECLARE v_status VARCHAR(20);
  DECLARE v_pps INT;
  DECLARE v_level INT;
  DECLARE v_sport INT;
  DECLARE v_start DATETIME;
  DECLARE v_end DATETIME;

  SELECT status, players_per_side, level_id, sport_id, start_time, end_time
    INTO v_status, v_pps, v_level, v_sport, v_start, v_end
    FROM GAME WHERE game_id = p_game;

  -- C13
  IF v_status IN ('cancelled','merged','played') THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'C13: this game is no longer open to players';
  END IF;
  -- C10
  IF EXISTS (SELECT 1 FROM PLAYS_ON WHERE user_id = p_user AND game_id = p_game
               AND label <> p_label AND status <> 'left') THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'C10: you are already on the other side of this game';
  END IF;
  -- C18
  IF EXISTS (SELECT 1 FROM GAME_SIDE gs
              WHERE gs.game_id = p_game AND gs.label = p_label
                AND gs.team_id IS NOT NULL AND gs.open_to_public = FALSE
                AND NOT EXISTS (SELECT 1 FROM MEMBER_OF m WHERE m.team_id = gs.team_id AND m.user_id = p_user)) THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'C18: this side is reserved for the members of its team';
  END IF;
  -- C9
  IF (SELECT COUNT(*) FROM PLAYS_ON WHERE game_id = p_game AND label = p_label
        AND status = 'confirmed' AND user_id <> p_user) >= v_pps THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'C9: this side is already full';
  END IF;
  -- C12
  IF v_level IS NOT NULL AND NOT EXISTS (
       SELECT 1 FROM SPORT_PROFILE sp
         JOIN LEVEL have ON have.level_id = sp.level_id
         JOIN LEVEL need ON need.level_id = v_level
        WHERE sp.user_id = p_user AND sp.sport_id = v_sport
          AND have.rank_value >= need.rank_value) THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'C12: your level in this sport is below the level the game requires';
  END IF;
  -- C11
  IF EXISTS (SELECT 1 FROM PLAYS_ON p JOIN GAME g ON g.game_id = p.game_id
              WHERE p.user_id = p_user AND p.status = 'confirmed' AND g.game_id <> p_game
                AND g.status NOT IN ('cancelled','merged')
                AND g.start_time < v_end AND g.end_time > v_start) THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'C11: you already play another game at this time';
  END IF;
END$$

-- ---------------------------------------------------------------------
--  GAME triggers
-- ---------------------------------------------------------------------
CREATE TRIGGER trg_game_bi BEFORE INSERT ON GAME FOR EACH ROW
BEGIN
  CALL check_game(0, NEW.start_time, NEW.end_time, NEW.field_id, NEW.sport_id,
                  NEW.referee_id, NEW.tournament_id, NEW.status);
END$$

CREATE TRIGGER trg_game_bu BEFORE UPDATE ON GAME FOR EACH ROW
BEGIN
  IF NOT (NEW.start_time <=> OLD.start_time AND NEW.end_time <=> OLD.end_time
          AND NEW.field_id <=> OLD.field_id AND NEW.sport_id <=> OLD.sport_id
          AND NEW.referee_id <=> OLD.referee_id AND NEW.tournament_id <=> OLD.tournament_id)
     OR (OLD.status IN ('cancelled','merged') AND NEW.status NOT IN ('cancelled','merged')) THEN
    CALL check_game(NEW.game_id, NEW.start_time, NEW.end_time, NEW.field_id, NEW.sport_id,
                    NEW.referee_id, NEW.tournament_id, NEW.status);
  END IF;
END$$

-- C7: the two sides are created with the game
CREATE TRIGGER trg_game_ai AFTER INSERT ON GAME FOR EACH ROW
BEGIN
  INSERT INTO GAME_SIDE (game_id, label, open_to_public) VALUES (NEW.game_id, 'A', TRUE), (NEW.game_id, 'B', TRUE);
END$$

-- ---------------------------------------------------------------------
--  GAME_SIDE triggers (C8)
-- ---------------------------------------------------------------------
CREATE TRIGGER trg_side_bi BEFORE INSERT ON GAME_SIDE FOR EACH ROW
BEGIN
  IF NEW.team_id IS NOT NULL AND NOT EXISTS (
       SELECT 1 FROM TEAM t JOIN GAME g ON g.sport_id = t.sport_id
        WHERE t.team_id = NEW.team_id AND g.game_id = NEW.game_id) THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'C8: this team does not practise the sport of the game';
  END IF;
END$$

CREATE TRIGGER trg_side_bu BEFORE UPDATE ON GAME_SIDE FOR EACH ROW
BEGIN
  IF NEW.team_id IS NOT NULL AND NOT (NEW.team_id <=> OLD.team_id) THEN
    IF NOT EXISTS (SELECT 1 FROM TEAM t JOIN GAME g ON g.sport_id = t.sport_id
                    WHERE t.team_id = NEW.team_id AND g.game_id = NEW.game_id) THEN
      SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'C8: this team does not practise the sport of the game';
    END IF;
    IF EXISTS (SELECT 1 FROM GAME_SIDE WHERE game_id = NEW.game_id AND label <> NEW.label
                 AND team_id = NEW.team_id) THEN
      SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'C8: a team cannot play against itself';
    END IF;
  END IF;
END$$

-- ---------------------------------------------------------------------
--  PLAYS_ON triggers (C9-C13 + automatic status)
-- ---------------------------------------------------------------------
CREATE TRIGGER trg_plays_bi BEFORE INSERT ON PLAYS_ON FOR EACH ROW
BEGIN
  IF NEW.status = 'confirmed' THEN
    CALL check_player(NEW.user_id, NEW.game_id, NEW.label);
  END IF;
END$$

CREATE TRIGGER trg_plays_bu BEFORE UPDATE ON PLAYS_ON FOR EACH ROW
BEGIN
  IF NEW.status = 'confirmed' AND OLD.status <> 'confirmed' THEN
    CALL check_player(NEW.user_id, NEW.game_id, NEW.label);
  END IF;
END$$

CREATE TRIGGER trg_plays_ai AFTER INSERT ON PLAYS_ON FOR EACH ROW
BEGIN
  CALL refresh_game_status(NEW.game_id);
END$$

CREATE TRIGGER trg_plays_au AFTER UPDATE ON PLAYS_ON FOR EACH ROW
BEGIN
  CALL refresh_game_status(NEW.game_id);
END$$

CREATE TRIGGER trg_plays_ad AFTER DELETE ON PLAYS_ON FOR EACH ROW
BEGIN
  CALL refresh_game_status(OLD.game_id);
END$$

-- ---------------------------------------------------------------------
--  MEMBER_OF triggers (C14)
-- ---------------------------------------------------------------------
CREATE TRIGGER trg_member_bi BEFORE INSERT ON MEMBER_OF FOR EACH ROW
BEGIN
  IF NEW.role = 'captain' AND EXISTS (SELECT 1 FROM MEMBER_OF
       WHERE team_id = NEW.team_id AND role = 'captain') THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'C14: this team already has a captain';
  END IF;
END$$

CREATE TRIGGER trg_member_bu BEFORE UPDATE ON MEMBER_OF FOR EACH ROW
BEGIN
  IF NEW.role = 'captain' AND OLD.role <> 'captain' AND EXISTS (SELECT 1 FROM MEMBER_OF
       WHERE team_id = NEW.team_id AND role = 'captain' AND user_id <> NEW.user_id) THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'C14: this team already has a captain';
  END IF;
END$$

-- ---------------------------------------------------------------------
--  REGISTERS_IN triggers (C15)
-- ---------------------------------------------------------------------
CREATE TRIGGER trg_reg_bi BEFORE INSERT ON REGISTERS_IN FOR EACH ROW
BEGIN
  DECLARE v_tsport INT;
  DECLARE v_max INT;
  DECLARE v_status VARCHAR(20);
  SELECT sport_id, max_teams, status INTO v_tsport, v_max, v_status
    FROM TOURNAMENT WHERE tournament_id = NEW.tournament_id;

  IF v_status <> 'open' THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'C15: registrations for this tournament are closed';
  END IF;
  IF NOT EXISTS (SELECT 1 FROM TEAM WHERE team_id = NEW.team_id AND sport_id = v_tsport) THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'C15: the team does not practise the tournament sport';
  END IF;
  IF NOT EXISTS (SELECT 1 FROM TEAM t JOIN TARGETS tg ON tg.level_id = t.level_id
                  WHERE t.team_id = NEW.team_id AND tg.tournament_id = NEW.tournament_id) THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'C15: the team level is not one of the tournament target levels';
  END IF;
  IF (SELECT COUNT(*) FROM REGISTERS_IN WHERE tournament_id = NEW.tournament_id) >= v_max THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'C15: the tournament is full';
  END IF;
END$$

CREATE TRIGGER trg_reg_ai AFTER INSERT ON REGISTERS_IN FOR EACH ROW
BEGIN
  UPDATE TOURNAMENT t
     SET t.status = 'full'
   WHERE t.tournament_id = NEW.tournament_id AND t.status = 'open'
     AND (SELECT COUNT(*) FROM REGISTERS_IN r WHERE r.tournament_id = NEW.tournament_id) >= t.max_teams;
END$$

CREATE TRIGGER trg_reg_ad AFTER DELETE ON REGISTERS_IN FOR EACH ROW
BEGIN
  UPDATE TOURNAMENT SET status = 'open'
   WHERE tournament_id = OLD.tournament_id AND status = 'full';
END$$

-- ---------------------------------------------------------------------
--  MERGES_WITH trigger (C16)
-- ---------------------------------------------------------------------
CREATE TRIGGER trg_merge_bi BEFORE INSERT ON MERGES_WITH FOR EACH ROW
BEGIN
  IF NEW.proposer_game_id = NEW.receiver_game_id THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'C16: a game cannot merge with itself';
  END IF;
  IF (SELECT sport_id FROM GAME WHERE game_id = NEW.proposer_game_id)
     <> (SELECT sport_id FROM GAME WHERE game_id = NEW.receiver_game_id) THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'C16: only games of the same sport can merge';
  END IF;
  IF EXISTS (SELECT 1 FROM GAME WHERE game_id IN (NEW.proposer_game_id, NEW.receiver_game_id)
               AND status <> 'open') THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'C16: both games must still be open to merge';
  END IF;
END$$

-- ---------------------------------------------------------------------
--  WATCHES trigger (C17)
-- ---------------------------------------------------------------------
CREATE TRIGGER trg_watch_bi BEFORE INSERT ON WATCHES FOR EACH ROW
BEGIN
  IF EXISTS (SELECT 1 FROM PLAYS_ON WHERE user_id = NEW.user_id AND game_id = NEW.game_id
               AND status <> 'left') THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'C17: you are playing in this game, not watching it';
  END IF;
END$$

-- ---------------------------------------------------------------------
--  accept_merge: the receiver game takes the proposed slot and all
--  confirmed players of the proposer game, who are spread over the
--  receiver's sides (each goes to the side with fewer players).
--  The proposer game becomes 'merged'. Runs as one transaction.
-- ---------------------------------------------------------------------
CREATE PROCEDURE accept_merge(IN p_proposer INT, IN p_receiver INT)
BEGIN
  DECLARE v_done INT DEFAULT 0;
  DECLARE v_user INT;
  DECLARE v_start DATETIME;
  DECLARE v_end DATETIME;
  DECLARE v_total INT;
  DECLARE v_cap INT;
  DECLARE v_a INT;
  DECLARE v_b INT;
  DECLARE cur CURSOR FOR SELECT user_id FROM tmp_moving;
  DECLARE CONTINUE HANDLER FOR NOT FOUND SET v_done = 1;
  DECLARE EXIT HANDLER FOR SQLEXCEPTION BEGIN ROLLBACK; RESIGNAL; END;

  START TRANSACTION;

  SELECT proposed_start, proposed_end INTO v_start, v_end
    FROM MERGES_WITH
   WHERE proposer_game_id = p_proposer AND receiver_game_id = p_receiver AND status = 'pending'
   FOR UPDATE;
  IF v_start IS NULL THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'No pending merge proposal between these games';
  END IF;

  SELECT COUNT(*) INTO v_total FROM PLAYS_ON
   WHERE game_id IN (p_proposer, p_receiver) AND status = 'confirmed';
  SELECT 2 * players_per_side INTO v_cap FROM GAME WHERE game_id = p_receiver;
  IF v_total > v_cap THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'C16: together the two games have too many players';
  END IF;

  DROP TEMPORARY TABLE IF EXISTS tmp_moving;
  CREATE TEMPORARY TABLE tmp_moving AS
    SELECT DISTINCT user_id FROM PLAYS_ON WHERE game_id = p_proposer AND status = 'confirmed';

  DELETE FROM PLAYS_ON WHERE game_id = p_proposer;
  UPDATE GAME SET status = 'merged' WHERE game_id = p_proposer;
  UPDATE GAME SET start_time = v_start, end_time = v_end,
                  fill_deadline = LEAST(fill_deadline, v_start)
   WHERE game_id = p_receiver;

  OPEN cur;
  move_loop: LOOP
    FETCH cur INTO v_user;
    IF v_done = 1 THEN LEAVE move_loop; END IF;
    IF NOT EXISTS (SELECT 1 FROM PLAYS_ON WHERE user_id = v_user AND game_id = p_receiver) THEN
      SELECT COUNT(*) INTO v_a FROM PLAYS_ON WHERE game_id = p_receiver AND label = 'A' AND status = 'confirmed';
      SELECT COUNT(*) INTO v_b FROM PLAYS_ON WHERE game_id = p_receiver AND label = 'B' AND status = 'confirmed';
      INSERT INTO PLAYS_ON (user_id, game_id, label, status)
      VALUES (v_user, p_receiver, IF(v_a <= v_b, 'A', 'B'), 'confirmed');
    END IF;
  END LOOP;
  CLOSE cur;

  UPDATE MERGES_WITH SET status = 'accepted'
   WHERE proposer_game_id = p_proposer AND receiver_game_id = p_receiver;
  UPDATE MERGES_WITH SET status = 'declined'
   WHERE status = 'pending' AND (proposer_game_id IN (p_proposer, p_receiver)
                                 OR receiver_game_id IN (p_proposer, p_receiver));
  DROP TEMPORARY TABLE IF EXISTS tmp_moving;
  COMMIT;
END$$

DELIMITER ;

-- =====================================================================
--  Views used by the application
-- =====================================================================
CREATE OR REPLACE VIEW v_game_overview AS
SELECT g.game_id, g.start_time, g.end_time, g.status, g.players_per_side, g.fill_deadline,
       s.sport_id, s.name AS sport, v.venue_id, v.name AS venue, v.city, f.field_id, f.name AS field,
       f.price_per_hour, l.label AS min_level, l.rank_value AS min_rank,
       u.user_id AS organizer_id, u.name AS organizer, r.name AS referee, t.name AS tournament,
       (SELECT COUNT(*) FROM PLAYS_ON p WHERE p.game_id = g.game_id AND p.label = 'A' AND p.status = 'confirmed') AS players_a,
       (SELECT COUNT(*) FROM PLAYS_ON p WHERE p.game_id = g.game_id AND p.label = 'B' AND p.status = 'confirmed') AS players_b
  FROM GAME g
  JOIN SPORT s  ON s.sport_id = g.sport_id
  JOIN FIELD f  ON f.field_id = g.field_id
  JOIN VENUE v  ON v.venue_id = f.venue_id
  JOIN USER u   ON u.user_id = g.organizer_id
  LEFT JOIN LEVEL l      ON l.level_id = g.level_id
  LEFT JOIN REFEREE r    ON r.referee_id = g.referee_id
  LEFT JOIN TOURNAMENT t ON t.tournament_id = g.tournament_id;

-- Tournament notifications: open tournaments in a sport the user plays,
-- targeting the level the user has in that sport.
CREATE OR REPLACE VIEW v_tournament_alerts AS
SELECT sp.user_id, t.tournament_id, t.name AS tournament, s.name AS sport, l.label AS level,
       t.start_date, t.end_date, t.entry_fee, t.max_teams,
       (SELECT COUNT(*) FROM REGISTERS_IN r WHERE r.tournament_id = t.tournament_id) AS teams_registered
  FROM SPORT_PROFILE sp
  JOIN TOURNAMENT t ON t.sport_id = sp.sport_id AND t.status = 'open'
  JOIN TARGETS tg   ON tg.tournament_id = t.tournament_id AND tg.level_id = sp.level_id
  JOIN SPORT s      ON s.sport_id = t.sport_id
  JOIN LEVEL l      ON l.level_id = sp.level_id;
