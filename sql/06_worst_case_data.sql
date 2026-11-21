-- =====================================================================
--  Yalla Nel3ab - 06_worst_case_data.sql   (DEV ONLY, never for the demo)
--  Realistic worst-case rows added on top of 03_data.sql, to check that
--  every screen survives real-world data: very long names, non-Latin
--  text, an email with a long domain, counts of exactly 1, a game with
--  no players at all and a game one player short after its deadline.
--  Reset afterwards by running 01, 02 and 03 again.
-- =====================================================================
USE yalla_nel3ab;

INSERT INTO USER (user_id, name, email, phone, birthdate, city) VALUES
 (90, 'Aleksandra Wiśniewska-Kowalczyk', 'bartholomew.fitzgerald@northwind-industries-holdings.example.com', '+961 70 900 090', '2001-02-03', 'Deir el Qamar'),
 (91, 'جاد كرم', 'jad.karam.ar@mail.com', '+961 70 900 091', '2003-03-04', 'Tripoli'),
 (92, 'Jo', 'jo@mail.com', '+961 70 900 092', '2005-05-05', 'Batroun');

INSERT INTO SPORT_PROFILE (user_id, sport_id, level_id) VALUES (90, 1, 3), (91, 1, 2), (92, 1, 1);

INSERT INTO VENUE (venue_id, name, address, city) VALUES
 (90, 'Hamra Rooftop Arena – Bliss Street Branch (covered)', 'Bliss Street, Building 14, 7th floor, next to the old bookshop', 'Deir el Qamar');
INSERT INTO FIELD (field_id, name, surface, price_per_hour, venue_id) VALUES
 (90, 'Rooftop Pitch 2 (under the north lights)', 'Artificial turf, 3rd generation', 1250.50, 90);
INSERT INTO SUPPORTS (field_id, sport_id) VALUES (90, 1);

INSERT INTO TEAM (team_id, name, sport_id, level_id) VALUES
 (90, 'Les Lions de Deir el Qamar Football Club Amateur', 1, 3);
INSERT INTO MEMBER_OF (user_id, team_id, role) VALUES (90, 90, 'captain'), (91, 90, 'member');

-- organized by the long-name user: one game with nobody yet, one game a single player short after its deadline
INSERT INTO GAME (game_id, start_time, end_time, players_per_side, fill_deadline, field_id, sport_id, level_id, organizer_id) VALUES
 (90, TIMESTAMP(CURDATE() + INTERVAL 2 DAY, '21:30'), TIMESTAMP(CURDATE() + INTERVAL 2 DAY, '23:00'), 11, TIMESTAMP(CURDATE() + INTERVAL 2 DAY, '12:00'), 90, 1, NULL, 90),
 (91, TIMESTAMP(CURDATE() + INTERVAL 1 DAY, '22:00'), TIMESTAMP(CURDATE() + INTERVAL 1 DAY, '23:00'), 1, NOW() - INTERVAL 1 HOUR, 90, 1, NULL, 90);
UPDATE GAME_SIDE SET team_id = 90 WHERE game_id = 90 AND label = 'A';
INSERT INTO PLAYS_ON (user_id, game_id, label) VALUES (90, 91, 'A');
INSERT INTO WATCHES (user_id, game_id) VALUES (92, 90);
