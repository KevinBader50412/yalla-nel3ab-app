-- =====================================================================
--  Yalla Nel3ab - 03_data.sql : sample data
--  All names, phones and e-mails are fictional. Dates are relative to the
--  day the script runs (CURDATE()), so the demo always has upcoming games.
--  Day 0 = today, e.g. games on days +2..+5, the futsal cup on days +23..+31.
-- Rows are inserted in an
--  order that respects every constraint, so the triggers in
--  02_constraints.sql accept them (that is itself a test).
-- =====================================================================
USE yalla_nel3ab;

INSERT INTO SPORT (sport_id, name) VALUES
 (1,'Football 5-a-side'), (2,'Basketball'), (3,'Padel'), (4,'Tennis'), (5,'Volleyball');

INSERT INTO LEVEL (level_id, label, rank_value) VALUES
 (1,'Beginner',1), (2,'Intermediate',2), (3,'Advanced',3), (4,'Pro',4);

INSERT INTO USER (user_id, name, email, phone, birthdate, city) VALUES
 (1,'Ziad Fakhoury','ziad.fakhoury@mail.com','+961 70 111 201','2004-03-12','Kaslik'),
 (2,'Joe Rizk','joe.rizk@mail.com','+961 70 111 202','2003-07-25','Jounieh'),
 (3,'Charbel Daher','charbel.daher@mail.com','+961 71 111 203','2002-11-02','Jounieh'),
 (4,'Ralph Saade','ralph.saade@mail.com','+961 76 111 204','2004-01-19','Kaslik'),
 (5,'Anthony Matar','anthony.matar@mail.com','+961 70 111 205','2005-05-30','Zahle'),
 (6,'Hadi Mansour','hadi.mansour@mail.com','+961 71 111 206','2001-09-14','Beirut'),
 (7,'Omar Itani','omar.itani@mail.com','+961 76 111 207','2002-02-08','Beirut'),
 (8,'Fadi Sleiman','fadi.sleiman@mail.com','+961 70 111 208','2000-12-21','Beirut'),
 (9,'Tarek Hajj','tarek.hajj@mail.com','+961 71 111 209','2003-04-17','Jbeil'),
 (10,'Marc Abi Nader','marc.abinader@mail.com','+961 76 111 210','2004-08-03','Beirut'),
 (11,'Jad Karam','jad.karam@mail.com','+961 70 111 211','2003-10-11','Beirut'),
 (12,'Elias Bou Saab','elias.bousaab@mail.com','+961 71 111 212','2002-06-27','Kaslik'),
 (13,'Hussein Zein','hussein.zein@mail.com','+961 76 111 213','2001-03-05','Beirut'),
 (14,'Samer Kanaan','samer.kanaan@mail.com','+961 70 111 214','2005-01-22','Zahle'),
 (15,'Rayan Hammoud','rayan.hammoud@mail.com','+961 71 111 215','2003-12-09','Beirut'),
 (16,'Nour Sfeir','nour.sfeir@mail.com','+961 76 111 216','2004-07-15','Zahle'),
 (17,'Lea Abboud','lea.abboud@mail.com','+961 70 111 217','2003-09-28','Zahle'),
 (18,'Christelle Aoun','christelle.aoun@mail.com','+961 71 111 218','2002-05-06','Jounieh'),
 (19,'Yara Najjar','yara.najjar@mail.com','+961 76 111 219','2004-11-30','Jbeil'),
 (20,'Karl Tannous','karl.tannous@mail.com','+961 70 111 220','2001-04-01','Jounieh');

INSERT INTO VENUE (venue_id, name, address, city) VALUES
 (1,'Kaslik Sports Club','Main Road, near the highway exit','Kaslik'),
 (2,'Hamra Rooftop Arena','Bliss Street, Building 14','Beirut'),
 (3,'Jounieh Racket Center','Old Souk Road','Jounieh'),
 (4,'Zahle Sports Hub','Boulevard, next to the municipal stadium','Zahle'),
 (5,'Byblos Courts','Seaside Road, south of the port','Jbeil');

INSERT INTO FIELD (field_id, name, surface, price_per_hour, venue_id) VALUES
 (1,'Pitch 1','Artificial turf',60,1), (2,'Pitch 2','Artificial turf',60,1),
 (3,'Indoor Court','Parquet',50,1),     (4,'Rooftop Pitch','Artificial turf',70,2),
 (5,'Court A','Hard court',40,2),       (6,'Padel 1','Synthetic grass',35,3),
 (7,'Padel 2','Synthetic grass',35,3),  (8,'Clay Court','Clay',30,3),
 (9,'Main Pitch','Natural grass',55,4), (10,'Beach Court','Sand',25,5),
 (11,'Hard Court','Hard court',30,5);

INSERT INTO SUPPORTS (field_id, sport_id) VALUES
 (1,1),(2,1),(3,2),(3,5),(4,1),(5,2),(6,3),(7,3),(8,4),(9,1),(10,5),(11,4),(11,2);

INSERT INTO REFEREE (referee_id, name, phone, certification, fee_per_game) VALUES
 (1,'Karim Haddad','+961 03 222 301','Futsal referee, level 2',25),
 (2,'Rami Nassar','+961 03 222 302','Football referee, grade 1',30),
 (3,'Nadine Khoury','+961 03 222 303','Basketball referee, basic',20),
 (4,'Georges Saliba','+961 03 222 304','Tennis umpire, level 1',20),
 (5,'Maya Azar','+961 03 222 305','Volleyball referee, level 1',20);

INSERT INTO QUALIFIED_FOR (referee_id, sport_id) VALUES
 (1,1),(2,1),(3,2),(3,5),(4,4),(4,3),(5,5),(5,2);

INSERT INTO WORKS_FOR (referee_id, venue_id) VALUES
 (1,1),(1,2),(2,1),(2,4),(3,1),(3,2),(3,5),(4,3),(4,5),(5,5);

INSERT INTO SPORT_PROFILE (user_id, sport_id, level_id, created_at) VALUES
 (1,1,2,(CURDATE() + INTERVAL -79 DAY)),(1,3,1,(CURDATE() + INTERVAL -65 DAY)),(2,1,2,(CURDATE() + INTERVAL -79 DAY)),(3,1,3,(CURDATE() + INTERVAL -78 DAY)),(3,2,2,(CURDATE() + INTERVAL -78 DAY)),
 (4,1,2,(CURDATE() + INTERVAL -77 DAY)),(5,1,1,(CURDATE() + INTERVAL -77 DAY)),(6,1,3,(CURDATE() + INTERVAL -76 DAY)),(7,1,3,(CURDATE() + INTERVAL -76 DAY)),(8,1,4,(CURDATE() + INTERVAL -75 DAY)),
 (9,1,3,(CURDATE() + INTERVAL -75 DAY)),(9,3,3,(CURDATE() + INTERVAL -75 DAY)),(10,1,2,(CURDATE() + INTERVAL -74 DAY)),(11,1,2,(CURDATE() + INTERVAL -74 DAY)),(12,1,2,(CURDATE() + INTERVAL -73 DAY)),
 (13,1,3,(CURDATE() + INTERVAL -73 DAY)),(14,1,1,(CURDATE() + INTERVAL -72 DAY)),(15,1,2,(CURDATE() + INTERVAL -72 DAY)),(16,1,1,(CURDATE() + INTERVAL -71 DAY)),(16,5,2,(CURDATE() + INTERVAL -71 DAY)),
 (17,1,1,(CURDATE() + INTERVAL -70 DAY)),(17,5,3,(CURDATE() + INTERVAL -70 DAY)),(18,1,1,(CURDATE() + INTERVAL -70 DAY)),(18,4,2,(CURDATE() + INTERVAL -69 DAY)),(19,2,2,(CURDATE() + INTERVAL -69 DAY)),
 (19,3,3,(CURDATE() + INTERVAL -68 DAY)),(19,5,2,(CURDATE() + INTERVAL -68 DAY)),(20,2,3,(CURDATE() + INTERVAL -68 DAY)),(20,4,3,(CURDATE() + INTERVAL -67 DAY)),(20,3,2,(CURDATE() + INTERVAL -66 DAY));

INSERT INTO TEAM (team_id, name, created_at, sport_id, level_id) VALUES
 (1,'Kaslik Lions',(CURDATE() + INTERVAL -60 DAY),1,2), (2,'Hamra Hawks',(CURDATE() + INTERVAL -59 DAY),1,3),
 (3,'Cedars FC',(CURDATE() + INTERVAL -58 DAY),1,2),    (4,'Zahle Eagles',(CURDATE() + INTERVAL -55 DAY),1,1),
 (5,'Jounieh Ballers',(CURDATE() + INTERVAL -54 DAY),2,2), (6,'Byblos Smash',(CURDATE() + INTERVAL -52 DAY),3,3);

INSERT INTO MEMBER_OF (user_id, team_id, role, joined_at) VALUES
 (1,1,'captain',(CURDATE() + INTERVAL -60 DAY)),(2,1,'member',(CURDATE() + INTERVAL -60 DAY)),(3,1,'member',(CURDATE() + INTERVAL -59 DAY)),(4,1,'member',(CURDATE() + INTERVAL -59 DAY)),(5,1,'member',(CURDATE() + INTERVAL -58 DAY)),
 (6,2,'captain',(CURDATE() + INTERVAL -59 DAY)),(7,2,'member',(CURDATE() + INTERVAL -59 DAY)),(8,2,'member',(CURDATE() + INTERVAL -58 DAY)),(9,2,'member',(CURDATE() + INTERVAL -58 DAY)),(10,2,'member',(CURDATE() + INTERVAL -57 DAY)),
 (11,3,'captain',(CURDATE() + INTERVAL -58 DAY)),(12,3,'member',(CURDATE() + INTERVAL -58 DAY)),(13,3,'member',(CURDATE() + INTERVAL -57 DAY)),(14,3,'member',(CURDATE() + INTERVAL -57 DAY)),(15,3,'member',(CURDATE() + INTERVAL -56 DAY)),
 (16,4,'captain',(CURDATE() + INTERVAL -55 DAY)),(17,4,'member',(CURDATE() + INTERVAL -55 DAY)),(18,4,'member',(CURDATE() + INTERVAL -54 DAY)),
 (3,5,'captain',(CURDATE() + INTERVAL -54 DAY)),(19,5,'member',(CURDATE() + INTERVAL -54 DAY)),(20,5,'member',(CURDATE() + INTERVAL -53 DAY)),
 (9,6,'captain',(CURDATE() + INTERVAL -52 DAY)),(19,6,'member',(CURDATE() + INTERVAL -52 DAY));

-- Tournaments (the finished padel open is created 'open', filled, then closed)
INSERT INTO TOURNAMENT (tournament_id, name, start_date, end_date, max_teams, entry_fee, status, sport_id) VALUES
 (1,'Winter Futsal Cup',(CURDATE() + INTERVAL 23 DAY),(CURDATE() + INTERVAL 31 DAY),8,150,'open',1),
 (2,'Beirut 3x3 Hoops',(CURDATE() + INTERVAL 57 DAY),(CURDATE() + INTERVAL 59 DAY),12,60,'open',2),
 (3,'Autumn Padel Open',(CURDATE() + INTERVAL -26 DAY),(CURDATE() + INTERVAL -24 DAY),8,80,'open',3);

INSERT INTO TARGETS (tournament_id, level_id) VALUES (1,2),(1,3),(2,1),(2,2),(3,3),(3,4);
INSERT INTO USES (tournament_id, field_id) VALUES (1,1),(1,2),(1,4),(2,5),(2,3),(3,6),(3,7);

INSERT INTO REGISTERS_IN (team_id, tournament_id, registered_at, payment_status) VALUES
 (1,1,(CURDATE() + INTERVAL -17 DAY),'paid'),(2,1,(CURDATE() + INTERVAL -16 DAY),'paid'),(3,1,(CURDATE() + INTERVAL -9 DAY),'pending'),
 (5,2,(CURDATE() + INTERVAL -7 DAY),'pending'),(6,3,(CURDATE() + INTERVAL -49 DAY),'paid');

-- ---------------------------------------------------------------------
--  Games. The AFTER INSERT trigger creates sides A and B automatically.
-- ---------------------------------------------------------------------
INSERT INTO GAME (game_id, start_time, end_time, players_per_side, fill_deadline, status, cancel_reason,
                  field_id, sport_id, level_id, organizer_id, referee_id, tournament_id) VALUES
 -- past games (marked 'played' after their players are added)
 (1,TIMESTAMP(CURDATE() + INTERVAL -14 DAY, '19:00'),TIMESTAMP(CURDATE() + INTERVAL -14 DAY, '20:00'),5,TIMESTAMP(CURDATE() + INTERVAL -14 DAY, '12:00'),'open',NULL,1,1,NULL,1,1,NULL),
 (2,TIMESTAMP(CURDATE() + INTERVAL -11 DAY, '20:00'),TIMESTAMP(CURDATE() + INTERVAL -11 DAY, '21:30'),5,TIMESTAMP(CURDATE() + INTERVAL -11 DAY, '12:00'),'open',NULL,4,1,NULL,6,NULL,NULL),
 (3,TIMESTAMP(CURDATE() + INTERVAL -25 DAY, '10:00'),TIMESTAMP(CURDATE() + INTERVAL -25 DAY, '11:30'),2,TIMESTAMP(CURDATE() + INTERVAL -26 DAY, '20:00'),'open',NULL,6,3,NULL,9,4,3),
 -- upcoming games
 (4,TIMESTAMP(CURDATE() + INTERVAL 3 DAY, '19:00'),TIMESTAMP(CURDATE() + INTERVAL 3 DAY, '20:00'),5,TIMESTAMP(CURDATE() + INTERVAL 3 DAY, '12:00'),'open',NULL,1,1,2,2,NULL,NULL),
 (5,TIMESTAMP(CURDATE() + INTERVAL 4 DAY, '20:00'),TIMESTAMP(CURDATE() + INTERVAL 4 DAY, '21:00'),5,TIMESTAMP(CURDATE() + INTERVAL 4 DAY, '12:00'),'open',NULL,4,1,NULL,6,1,NULL),
 (6,TIMESTAMP(CURDATE() + INTERVAL 5 DAY, '18:00'),TIMESTAMP(CURDATE() + INTERVAL 5 DAY, '19:30'),3,TIMESTAMP(CURDATE() + INTERVAL 5 DAY, '10:00'),'open',NULL,5,2,2,20,NULL,NULL),
 (7,TIMESTAMP(CURDATE() + INTERVAL 6 DAY, '17:00'),TIMESTAMP(CURDATE() + INTERVAL 6 DAY, '18:30'),2,TIMESTAMP(CURDATE() + INTERVAL 6 DAY, '10:00'),'open',NULL,7,3,NULL,19,NULL,NULL),
 (8,TIMESTAMP(CURDATE() + INTERVAL 7 DAY, '19:00'),TIMESTAMP(CURDATE() + INTERVAL 7 DAY, '20:30'),4,TIMESTAMP(CURDATE() + INTERVAL 7 DAY, '12:00'),'open',NULL,3,5,NULL,17,3,NULL),
 (9,TIMESTAMP(CURDATE() + INTERVAL 2 DAY, '18:00'),TIMESTAMP(CURDATE() + INTERVAL 2 DAY, '19:00'),5,TIMESTAMP(CURDATE() + INTERVAL 2 DAY, '10:00'),'open',NULL,9,1,NULL,16,NULL,NULL),
 (10,TIMESTAMP(CURDATE() + INTERVAL 2 DAY, '19:00'),TIMESTAMP(CURDATE() + INTERVAL 2 DAY, '20:00'),5,TIMESTAMP(CURDATE() + INTERVAL 2 DAY, '10:00'),'open',NULL,9,1,NULL,5,NULL,NULL),
 (11,TIMESTAMP(CURDATE() + INTERVAL 1 DAY, '21:00'),TIMESTAMP(CURDATE() + INTERVAL 1 DAY, '22:00'),5,TIMESTAMP(CURDATE() + INTERVAL 1 DAY, '12:00'),'cancelled','Pitch closed for maintenance',2,1,NULL,11,NULL,NULL),
 (12,TIMESTAMP(CURDATE() + INTERVAL 9 DAY, '10:00'),TIMESTAMP(CURDATE() + INTERVAL 9 DAY, '11:30'),1,TIMESTAMP(CURDATE() + INTERVAL 8 DAY, '20:00'),'open',NULL,8,4,NULL,18,4,NULL),
 -- Winter Futsal Cup games
 (13,TIMESTAMP(CURDATE() + INTERVAL 23 DAY, '18:00'),TIMESTAMP(CURDATE() + INTERVAL 23 DAY, '19:00'),5,TIMESTAMP(CURDATE() + INTERVAL 22 DAY, '20:00'),'open',NULL,1,1,NULL,1,1,1),
 (14,TIMESTAMP(CURDATE() + INTERVAL 24 DAY, '19:00'),TIMESTAMP(CURDATE() + INTERVAL 24 DAY, '20:00'),5,TIMESTAMP(CURDATE() + INTERVAL 23 DAY, '20:00'),'open',NULL,4,1,NULL,11,1,1);

-- Sides represented by teams (team-vs-team games are closed to the public)
UPDATE GAME_SIDE SET team_id = 1, open_to_public = FALSE WHERE game_id = 1  AND label = 'A';
UPDATE GAME_SIDE SET team_id = 6, open_to_public = FALSE WHERE game_id = 3  AND label = 'A';
UPDATE GAME_SIDE SET team_id = 2, open_to_public = FALSE WHERE game_id = 5  AND label = 'A';
UPDATE GAME_SIDE SET team_id = 3, open_to_public = FALSE WHERE game_id = 5  AND label = 'B';
UPDATE GAME_SIDE SET team_id = 4                         WHERE game_id = 9  AND label = 'A';
UPDATE GAME_SIDE SET team_id = 1, open_to_public = FALSE WHERE game_id = 13 AND label = 'A';
UPDATE GAME_SIDE SET team_id = 2, open_to_public = FALSE WHERE game_id = 13 AND label = 'B';
UPDATE GAME_SIDE SET team_id = 3, open_to_public = FALSE WHERE game_id = 14 AND label = 'A';
UPDATE GAME_SIDE SET team_id = 1, open_to_public = FALSE WHERE game_id = 14 AND label = 'B';

INSERT INTO PLAYS_ON (user_id, game_id, label, status, joined_at) VALUES
 -- game 1: Kaslik Lions vs a pickup side
 (1,1,'A','confirmed',(CURDATE() + INTERVAL -18 DAY)),(2,1,'A','confirmed',(CURDATE() + INTERVAL -18 DAY)),(3,1,'A','confirmed',(CURDATE() + INTERVAL -18 DAY)),
 (4,1,'A','confirmed',(CURDATE() + INTERVAL -18 DAY)),(5,1,'A','confirmed',(CURDATE() + INTERVAL -18 DAY)),
 (11,1,'B','confirmed',(CURDATE() + INTERVAL -17 DAY)),(12,1,'B','confirmed',(CURDATE() + INTERVAL -17 DAY)),(13,1,'B','confirmed',(CURDATE() + INTERVAL -16 DAY)),
 (14,1,'B','confirmed',(CURDATE() + INTERVAL -16 DAY)),(15,1,'B','confirmed',(CURDATE() + INTERVAL -15 DAY)),
 -- game 2: open pickup game
 (6,2,'A','confirmed',(CURDATE() + INTERVAL -15 DAY)),(7,2,'A','confirmed',(CURDATE() + INTERVAL -15 DAY)),(8,2,'A','confirmed',(CURDATE() + INTERVAL -14 DAY)),
 (9,2,'A','confirmed',(CURDATE() + INTERVAL -14 DAY)),(13,2,'A','confirmed',(CURDATE() + INTERVAL -13 DAY)),
 (10,2,'B','confirmed',(CURDATE() + INTERVAL -14 DAY)),(2,2,'B','confirmed',(CURDATE() + INTERVAL -13 DAY)),(4,2,'B','confirmed',(CURDATE() + INTERVAL -13 DAY)),
 (11,2,'B','confirmed',(CURDATE() + INTERVAL -12 DAY)),(12,2,'B','confirmed',(CURDATE() + INTERVAL -12 DAY)),
 -- game 3: padel tournament match
 (9,3,'A','confirmed',(CURDATE() + INTERVAL -30 DAY)),(19,3,'A','confirmed',(CURDATE() + INTERVAL -30 DAY)),
 (1,3,'B','confirmed',(CURDATE() + INTERVAL -29 DAY)),(20,3,'B','confirmed',(CURDATE() + INTERVAL -29 DAY)),
 -- game 4: half-filled, level Intermediate+
 (2,4,'A','confirmed',(CURDATE() + INTERVAL -4 DAY)),(4,4,'A','confirmed',(CURDATE() + INTERVAL -4 DAY)),(10,4,'A','confirmed',(CURDATE() + INTERVAL -3 DAY)),
 (12,4,'B','confirmed',(CURDATE() + INTERVAL -3 DAY)),(15,4,'B','confirmed',(CURDATE() + INTERVAL -2 DAY)),
 -- game 5: Hamra Hawks vs Cedars FC (full)
 (6,5,'A','confirmed',(CURDATE() + INTERVAL -9 DAY)),(7,5,'A','confirmed',(CURDATE() + INTERVAL -9 DAY)),(8,5,'A','confirmed',(CURDATE() + INTERVAL -9 DAY)),
 (9,5,'A','confirmed',(CURDATE() + INTERVAL -9 DAY)),(10,5,'A','confirmed',(CURDATE() + INTERVAL -9 DAY)),
 (11,5,'B','confirmed',(CURDATE() + INTERVAL -8 DAY)),(12,5,'B','confirmed',(CURDATE() + INTERVAL -8 DAY)),(13,5,'B','confirmed',(CURDATE() + INTERVAL -8 DAY)),
 (14,5,'B','confirmed',(CURDATE() + INTERVAL -8 DAY)),(15,5,'B','confirmed',(CURDATE() + INTERVAL -8 DAY)),
 -- game 6: basketball 3x3, level Intermediate+
 (20,6,'A','confirmed',(CURDATE() + INTERVAL -2 DAY)),(3,6,'A','confirmed',(CURDATE() + INTERVAL -2 DAY)),(19,6,'B','confirmed',(CURDATE() + INTERVAL -1 DAY)),
 -- game 7: padel doubles
 (19,7,'A','confirmed',(CURDATE() + INTERVAL -1 DAY)),(9,7,'A','confirmed',(CURDATE() + INTERVAL -1 DAY)),
 -- game 8: volleyball 4v4
 (17,8,'A','confirmed',(CURDATE() + INTERVAL -3 DAY)),(16,8,'A','confirmed',(CURDATE() + INTERVAL -3 DAY)),(19,8,'B','confirmed',(CURDATE() + INTERVAL -2 DAY)),
 -- games 9 and 10: two short games in Zahle (merge candidates)
 (16,9,'A','confirmed',(CURDATE() + INTERVAL -5 DAY)),(17,9,'A','confirmed',(CURDATE() + INTERVAL -5 DAY)),(18,9,'A','confirmed',(CURDATE() + INTERVAL -4 DAY)),
 (14,9,'B','confirmed',(CURDATE() + INTERVAL -4 DAY)),
 (5,10,'A','confirmed',(CURDATE() + INTERVAL -4 DAY)),(1,10,'A','confirmed',(CURDATE() + INTERVAL -3 DAY)),
 -- game 12: tennis singles (full)
 (18,12,'A','confirmed',(CURDATE() + INTERVAL -1 DAY)),(20,12,'B','confirmed',(CURDATE() + INTERVAL -1 DAY)),
 -- game 13: tournament match Kaslik Lions vs Hamra Hawks
 (1,13,'A','confirmed',(CURDATE() + INTERVAL -7 DAY)),(2,13,'A','confirmed',(CURDATE() + INTERVAL -7 DAY)),(3,13,'A','confirmed',(CURDATE() + INTERVAL -7 DAY)),
 (4,13,'A','confirmed',(CURDATE() + INTERVAL -7 DAY)),(5,13,'A','confirmed',(CURDATE() + INTERVAL -7 DAY)),
 (6,13,'B','confirmed',(CURDATE() + INTERVAL -7 DAY)),(7,13,'B','confirmed',(CURDATE() + INTERVAL -7 DAY)),(8,13,'B','confirmed',(CURDATE() + INTERVAL -7 DAY)),
 (9,13,'B','confirmed',(CURDATE() + INTERVAL -7 DAY)),(10,13,'B','confirmed',(CURDATE() + INTERVAL -7 DAY)),
 -- a player on the waiting list of the full tennis game 12
 (3,12,'A','waiting',(CURDATE() + INTERVAL -1 DAY));

-- Past games are now played; the padel open is finished
UPDATE GAME SET status = 'played' WHERE game_id IN (1,2,3);
UPDATE TOURNAMENT SET status = 'finished' WHERE tournament_id = 3;

INSERT INTO WATCHES (user_id, game_id, checked_in_at) VALUES
 (16,1,TIMESTAMP(CURDATE() + INTERVAL -14 DAY, '18:55')),(18,5,NULL),(19,5,NULL),(17,13,NULL),(20,2,TIMESTAMP(CURDATE() + INTERVAL -11 DAY, '19:58'));

-- Game 10 (2 players) proposes to merge into game 9 (4 players) at 18:00
INSERT INTO MERGES_WITH (proposer_game_id, receiver_game_id, proposed_start, proposed_end, status, created_at) VALUES
 (10,9,TIMESTAMP(CURDATE() + INTERVAL 2 DAY, '18:00'),TIMESTAMP(CURDATE() + INTERVAL 2 DAY, '19:00'),'pending',TIMESTAMP(CURDATE(), '09:00'));

-- Make AUTO_INCREMENT continue after the explicit ids
ALTER TABLE USER AUTO_INCREMENT = 100;
ALTER TABLE GAME AUTO_INCREMENT = 100;
ALTER TABLE TEAM AUTO_INCREMENT = 100;
ALTER TABLE TOURNAMENT AUTO_INCREMENT = 100;
ALTER TABLE VENUE AUTO_INCREMENT = 100;
ALTER TABLE FIELD AUTO_INCREMENT = 100;
ALTER TABLE REFEREE AUTO_INCREMENT = 100;
