-- =====================================================================
--  Yalla Nel3ab - 05_constraint_tests.sql
--  Every statement in parts A-C SHOULD FAIL: each one breaks a
--  structural, integrity or user-defined constraint, and the error
--  message shows which one. Run with:   mysql --force < 05_constraint_tests.sql
--  (in MySQL Workbench, turn off "Stop script execution on errors").
--  Part D runs the merge procedure and changes the data:
--  run 03_data.sql again afterwards to reset.
-- =====================================================================
USE yalla_nel3ab;

-- ---------------------------------------------------------------------
--  A. Structural constraints: primary keys, foreign keys, CHECK
-- ---------------------------------------------------------------------
-- A1 Primary key: Ziad is already a member of Kaslik Lions
INSERT INTO MEMBER_OF (user_id, team_id) VALUES (1, 1);
-- A2 Unique: this e-mail already exists
INSERT INTO USER (name, email, phone, birthdate, city) VALUES ('Copy','ziad.fakhoury@mail.com','+961 1','2000-01-01','Beirut');
-- A3 Foreign key: game 999 does not exist
INSERT INTO PLAYS_ON (user_id, game_id, label) VALUES (1, 999, 'A');
-- A4 Foreign key (restrict): a sport used by games cannot be deleted
DELETE FROM SPORT WHERE sport_id = 1;
-- A5 CHECK: a game must end after it starts
INSERT INTO GAME (start_time, end_time, players_per_side, fill_deadline, field_id, sport_id, organizer_id)
VALUES (TIMESTAMP(CURDATE() + INTERVAL 12 DAY, '20:00'),TIMESTAMP(CURDATE() + INTERVAL 12 DAY, '19:00'),5,TIMESTAMP(CURDATE() + INTERVAL 12 DAY, '12:00'),9,1,1);
-- A6 CHECK: prices cannot be negative
UPDATE FIELD SET price_per_hour = -5 WHERE field_id = 1;
-- A7 CHECK: a game side is A or B only
INSERT INTO GAME_SIDE (game_id, label) VALUES (4, 'C');
-- A8 CHECK: a cancelled game needs a reason
UPDATE GAME SET status = 'cancelled' WHERE game_id = 6;
-- A9 CHECK: invalid e-mail format
INSERT INTO USER (name, email, phone, birthdate, city) VALUES ('Bad Mail','not-an-email','+961 2','2000-01-01','Beirut');

-- ---------------------------------------------------------------------
--  B. User-defined constraints on games and players (triggers)
-- ---------------------------------------------------------------------
-- B1 (C1) Football on a padel court
INSERT INTO GAME (start_time, end_time, players_per_side, fill_deadline, field_id, sport_id, organizer_id)
VALUES (TIMESTAMP(CURDATE() + INTERVAL 12 DAY, '18:00'),TIMESTAMP(CURDATE() + INTERVAL 12 DAY, '19:00'),5,TIMESTAMP(CURDATE() + INTERVAL 12 DAY, '12:00'),6,1,1);
-- B2 (C2) Pitch 1 is already booked 19:00-20:00 in 3 days (game 4)
INSERT INTO GAME (start_time, end_time, players_per_side, fill_deadline, field_id, sport_id, organizer_id)
VALUES (TIMESTAMP(CURDATE() + INTERVAL 3 DAY, '19:30'),TIMESTAMP(CURDATE() + INTERVAL 3 DAY, '20:30'),5,TIMESTAMP(CURDATE() + INTERVAL 3 DAY, '12:00'),1,1,3);
-- B3 (C3) A tennis umpire cannot referee football
UPDATE GAME SET referee_id = 4 WHERE game_id = 4;
-- B4 (C4) Rami Nassar does not work at Hamra Rooftop Arena
UPDATE GAME SET referee_id = 2 WHERE game_id = 14;
-- B5 (C5) Karim Haddad already officiates game 13 at that time
INSERT INTO GAME (start_time, end_time, players_per_side, fill_deadline, field_id, sport_id, organizer_id, referee_id)
VALUES (TIMESTAMP(CURDATE() + INTERVAL 23 DAY, '18:30'),TIMESTAMP(CURDATE() + INTERVAL 23 DAY, '19:30'),5,TIMESTAMP(CURDATE() + INTERVAL 23 DAY, '12:00'),2,1,4,1);
-- B6 (C6) The Winter Futsal Cup does not use the Zahle pitch
INSERT INTO GAME (start_time, end_time, players_per_side, fill_deadline, field_id, sport_id, organizer_id, tournament_id)
VALUES (TIMESTAMP(CURDATE() + INTERVAL 25 DAY, '18:00'),TIMESTAMP(CURDATE() + INTERVAL 25 DAY, '19:00'),5,TIMESTAMP(CURDATE() + INTERVAL 25 DAY, '12:00'),9,1,1,1);
-- B7 (C8) A basketball team cannot represent a side in a football game
UPDATE GAME_SIDE SET team_id = 5 WHERE game_id = 4 AND label = 'A';
-- B8 (C9) Side A of the tennis game 12 is full
INSERT INTO PLAYS_ON (user_id, game_id, label) VALUES (2, 12, 'A');
-- B9 (C10) Joe is on side A of game 4, he cannot also join side B
INSERT INTO PLAYS_ON (user_id, game_id, label) VALUES (2, 4, 'B');
-- B10 (C12) Anthony is a beginner, game 4 requires Intermediate
INSERT INTO PLAYS_ON (user_id, game_id, label) VALUES (5, 4, 'B');
-- B11 (C13) Game 11 is cancelled
INSERT INTO PLAYS_ON (user_id, game_id, label) VALUES (1, 11, 'A');
-- B12 (C11) Hadi plays game 5 (in 4 days, 20:00-21:00) and cannot join an overlapping game
START TRANSACTION;
INSERT INTO GAME (game_id, start_time, end_time, players_per_side, fill_deadline, field_id, sport_id, organizer_id)
VALUES (500,TIMESTAMP(CURDATE() + INTERVAL 4 DAY, '20:30'),TIMESTAMP(CURDATE() + INTERVAL 4 DAY, '21:30'),5,TIMESTAMP(CURDATE() + INTERVAL 4 DAY, '12:00'),9,1,14);
INSERT INTO PLAYS_ON (user_id, game_id, label) VALUES (6, 500, 'A');
ROLLBACK;
-- B13 (C18) Side B of game 5 is reserved for Cedars FC; Ziad is not a member
INSERT INTO PLAYS_ON (user_id, game_id, label) VALUES (1, 5, 'B');
-- B14 (C17) Hadi plays in game 5, he cannot register as its spectator
INSERT INTO WATCHES (user_id, game_id) VALUES (6, 5);

-- ---------------------------------------------------------------------
--  C. User-defined constraints on teams, tournaments and merges
-- ---------------------------------------------------------------------
-- C1 (C14) Kaslik Lions already has a captain
UPDATE MEMBER_OF SET role = 'captain' WHERE user_id = 2 AND team_id = 1;
-- C2 (C15) Zahle Eagles are beginners, the Winter Futsal Cup targets Intermediate and Advanced
INSERT INTO REGISTERS_IN (team_id, tournament_id) VALUES (4, 1);
-- C3 (C15) A basketball team cannot enter a futsal tournament
INSERT INTO REGISTERS_IN (team_id, tournament_id) VALUES (5, 1);
-- C4 (C15) The Autumn Padel Open is finished
INSERT INTO REGISTERS_IN (team_id, tournament_id) VALUES (6, 3);
-- C5 (C16) A game cannot merge with itself
INSERT INTO MERGES_WITH (proposer_game_id, receiver_game_id, proposed_start, proposed_end) VALUES (4, 4, TIMESTAMP(CURDATE() + INTERVAL 3 DAY, '19:00'),TIMESTAMP(CURDATE() + INTERVAL 3 DAY, '20:00'));
-- C6 (C16) A padel game cannot merge with a basketball game
INSERT INTO MERGES_WITH (proposer_game_id, receiver_game_id, proposed_start, proposed_end) VALUES (7, 6, TIMESTAMP(CURDATE() + INTERVAL 6 DAY, '17:00'),TIMESTAMP(CURDATE() + INTERVAL 6 DAY, '18:30'));

-- ---------------------------------------------------------------------
--  D. Stored procedure (this one succeeds and changes the data)
-- ---------------------------------------------------------------------
-- Before: game 9 has 3+1 players, game 10 has 2+0, and game 10 proposed to merge into game 9
SELECT game_id, start_time, status, players_a, players_b FROM v_game_overview WHERE game_id IN (9,10);
CALL accept_merge(10, 9);
-- After: game 10 is 'merged' and its players are spread over game 9's sides
SELECT game_id, start_time, status, players_a, players_b FROM v_game_overview WHERE game_id IN (9,10);
SELECT * FROM MERGES_WITH;
