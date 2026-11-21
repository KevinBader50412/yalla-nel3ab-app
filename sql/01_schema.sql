-- =====================================================================
--  Yalla Nel3ab - multisport booking database
--  COE 418 Database Systems, Fall 2026
--  01_schema.sql : tables, keys and CHECK constraints (MySQL 8)
--
--  Mapping from the LDM:
--   * every entity becomes a table, its identifier the primary key
--   * every (1,1) link becomes a foreign key on that side
--   * every n-n association becomes its own table, keyed by both sides
--   * GAME_SIDE is a weak entity: key (#game_id, label)
--   Two columns are renamed because they are reserved words in MySQL 8:
--     LEVEL.rank  -> LEVEL.rank_value
--   Tables are named exactly as in the LDM (USER is not reserved in MySQL).
-- =====================================================================

DROP DATABASE IF EXISTS yalla_nel3ab;
CREATE DATABASE yalla_nel3ab CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE yalla_nel3ab;

-- ---------------------------------------------------------------------
--  Independent entities
-- ---------------------------------------------------------------------
CREATE TABLE USER (
  user_id    INT AUTO_INCREMENT PRIMARY KEY,
  name       VARCHAR(80)  NOT NULL,
  email      VARCHAR(120) NOT NULL UNIQUE,
  phone      VARCHAR(20)  NOT NULL UNIQUE,
  birthdate  DATE         NOT NULL,
  city       VARCHAR(60)  NOT NULL,
  CONSTRAINT chk_user_email CHECK (email LIKE '%_@_%._%')
);

CREATE TABLE SPORT (
  sport_id  INT AUTO_INCREMENT PRIMARY KEY,
  name      VARCHAR(40) NOT NULL UNIQUE
);

CREATE TABLE LEVEL (
  level_id    INT AUTO_INCREMENT PRIMARY KEY,
  label       VARCHAR(30) NOT NULL UNIQUE,
  rank_value  TINYINT     NOT NULL UNIQUE,      -- 1 = lowest, used to compare levels
  CONSTRAINT chk_level_rank CHECK (rank_value BETWEEN 1 AND 10)
);

CREATE TABLE VENUE (
  venue_id  INT AUTO_INCREMENT PRIMARY KEY,
  name      VARCHAR(80)  NOT NULL,
  address   VARCHAR(160) NOT NULL,
  city      VARCHAR(60)  NOT NULL
);

CREATE TABLE REFEREE (
  referee_id     INT AUTO_INCREMENT PRIMARY KEY,
  name           VARCHAR(80)  NOT NULL,
  phone          VARCHAR(20)  NOT NULL UNIQUE,
  certification  VARCHAR(60)  NOT NULL,
  fee_per_game   DECIMAL(8,2) NOT NULL,
  CONSTRAINT chk_ref_fee CHECK (fee_per_game >= 0)
);

-- ---------------------------------------------------------------------
--  Entities that carry foreign keys from (1,1) links
-- ---------------------------------------------------------------------
-- USER (0,n) OWNS (1,1) SPORT_PROFILE, FOR (1,1) SPORT, RATED_AT (1,1) LEVEL
CREATE TABLE SPORT_PROFILE (
  profile_id  INT AUTO_INCREMENT PRIMARY KEY,
  created_at  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  user_id     INT NOT NULL,
  sport_id    INT NOT NULL,
  level_id    INT NOT NULL,
  CONSTRAINT uq_profile UNIQUE (user_id, sport_id),          -- one level per user per sport
  CONSTRAINT fk_prof_user  FOREIGN KEY (user_id)  REFERENCES USER(user_id)   ON DELETE CASCADE,
  CONSTRAINT fk_prof_sport FOREIGN KEY (sport_id) REFERENCES SPORT(sport_id),
  CONSTRAINT fk_prof_level FOREIGN KEY (level_id) REFERENCES LEVEL(level_id)
);

-- TEAM (1,1) PRACTICES SPORT, (1,1) COMPETES_AT LEVEL
CREATE TABLE TEAM (
  team_id     INT AUTO_INCREMENT PRIMARY KEY,
  name        VARCHAR(80) NOT NULL UNIQUE,
  created_at  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  sport_id    INT NOT NULL,
  level_id    INT NOT NULL,
  CONSTRAINT fk_team_sport FOREIGN KEY (sport_id) REFERENCES SPORT(sport_id),
  CONSTRAINT fk_team_level FOREIGN KEY (level_id) REFERENCES LEVEL(level_id)
);

-- VENUE (1,n) HAS (1,1) FIELD
CREATE TABLE FIELD (
  field_id        INT AUTO_INCREMENT PRIMARY KEY,
  name            VARCHAR(60)  NOT NULL,
  surface         VARCHAR(40)  NOT NULL,
  price_per_hour  DECIMAL(8,2) NOT NULL,
  venue_id        INT NOT NULL,
  CONSTRAINT uq_field_name UNIQUE (venue_id, name),
  CONSTRAINT chk_field_price CHECK (price_per_hour >= 0),
  CONSTRAINT fk_field_venue FOREIGN KEY (venue_id) REFERENCES VENUE(venue_id) ON DELETE CASCADE
);

-- TOURNAMENT (1,1) IS_OF SPORT
CREATE TABLE TOURNAMENT (
  tournament_id  INT AUTO_INCREMENT PRIMARY KEY,
  name           VARCHAR(100) NOT NULL,
  start_date     DATE NOT NULL,
  end_date       DATE NOT NULL,
  max_teams      SMALLINT NOT NULL,
  entry_fee      DECIMAL(8,2) NOT NULL DEFAULT 0,
  status         VARCHAR(20) NOT NULL DEFAULT 'open',
  sport_id       INT NOT NULL,
  CONSTRAINT chk_tour_dates  CHECK (end_date >= start_date),
  CONSTRAINT chk_tour_teams  CHECK (max_teams BETWEEN 2 AND 128),
  CONSTRAINT chk_tour_fee    CHECK (entry_fee >= 0),
  CONSTRAINT chk_tour_status CHECK (status IN ('open','full','ongoing','finished','cancelled')),
  CONSTRAINT fk_tour_sport FOREIGN KEY (sport_id) REFERENCES SPORT(sport_id)
);

-- GAME (1,1) TAKES_PLACE_ON FIELD, (1,1) IS_OF SPORT, (0,1) REQUIRES LEVEL,
-- USER (0,n) ORGANIZES (1,1) GAME, (0,1) OFFICIATED by REFEREE, (0,1) PART_OF TOURNAMENT
CREATE TABLE GAME (
  game_id           INT AUTO_INCREMENT PRIMARY KEY,
  start_time        DATETIME NOT NULL,
  end_time          DATETIME NOT NULL,
  players_per_side  TINYINT  NOT NULL,
  fill_deadline     DATETIME NOT NULL,
  status            VARCHAR(20) NOT NULL DEFAULT 'open',
  cancel_reason     VARCHAR(200) NULL,
  field_id          INT NOT NULL,
  sport_id          INT NOT NULL,
  level_id          INT NULL,        -- optional: minimum level required
  organizer_id      INT NOT NULL,
  referee_id        INT NULL,        -- optional
  tournament_id     INT NULL,        -- optional: set for tournament games
  CONSTRAINT chk_game_time     CHECK (end_time > start_time),
  CONSTRAINT chk_game_deadline CHECK (fill_deadline <= start_time),
  CONSTRAINT chk_game_players  CHECK (players_per_side BETWEEN 1 AND 11),
  CONSTRAINT chk_game_status   CHECK (status IN ('open','full','confirmed','played','cancelled','merged')),
  CONSTRAINT chk_game_cancel   CHECK (status <> 'cancelled' OR cancel_reason IS NOT NULL),
  CONSTRAINT fk_game_field   FOREIGN KEY (field_id)      REFERENCES FIELD(field_id),
  CONSTRAINT fk_game_sport   FOREIGN KEY (sport_id)      REFERENCES SPORT(sport_id),
  CONSTRAINT fk_game_level   FOREIGN KEY (level_id)      REFERENCES LEVEL(level_id),
  CONSTRAINT fk_game_org     FOREIGN KEY (organizer_id)  REFERENCES USER(user_id),
  CONSTRAINT fk_game_ref     FOREIGN KEY (referee_id)    REFERENCES REFEREE(referee_id) ON DELETE SET NULL,
  CONSTRAINT fk_game_tour    FOREIGN KEY (tournament_id) REFERENCES TOURNAMENT(tournament_id) ON DELETE SET NULL
);

-- Weak entity: GAME (2,2) HAS (1,1)(R) GAME_SIDE ; GAME_SIDE (0,1) REPRESENTED_BY TEAM
CREATE TABLE GAME_SIDE (
  game_id         INT NOT NULL,
  label           CHAR(1) NOT NULL,
  open_to_public  BOOLEAN NOT NULL DEFAULT TRUE,
  team_id         INT NULL,
  PRIMARY KEY (game_id, label),
  CONSTRAINT chk_side_label CHECK (label IN ('A','B')),
  CONSTRAINT fk_side_game FOREIGN KEY (game_id) REFERENCES GAME(game_id) ON DELETE CASCADE,
  CONSTRAINT fk_side_team FOREIGN KEY (team_id) REFERENCES TEAM(team_id) ON DELETE SET NULL
);

-- ---------------------------------------------------------------------
--  Tables from n-n associations
-- ---------------------------------------------------------------------
CREATE TABLE MEMBER_OF (
  user_id    INT NOT NULL,
  team_id    INT NOT NULL,
  role       VARCHAR(10) NOT NULL DEFAULT 'member',
  joined_at  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (user_id, team_id),
  CONSTRAINT chk_member_role CHECK (role IN ('captain','member')),
  CONSTRAINT fk_mem_user FOREIGN KEY (user_id) REFERENCES USER(user_id) ON DELETE CASCADE,
  CONSTRAINT fk_mem_team FOREIGN KEY (team_id) REFERENCES TEAM(team_id) ON DELETE CASCADE
);

CREATE TABLE SUPPORTS (
  field_id  INT NOT NULL,
  sport_id  INT NOT NULL,
  PRIMARY KEY (field_id, sport_id),
  CONSTRAINT fk_sup_field FOREIGN KEY (field_id) REFERENCES FIELD(field_id) ON DELETE CASCADE,
  CONSTRAINT fk_sup_sport FOREIGN KEY (sport_id) REFERENCES SPORT(sport_id) ON DELETE CASCADE
);

CREATE TABLE QUALIFIED_FOR (
  referee_id  INT NOT NULL,
  sport_id    INT NOT NULL,
  PRIMARY KEY (referee_id, sport_id),
  CONSTRAINT fk_qual_ref   FOREIGN KEY (referee_id) REFERENCES REFEREE(referee_id) ON DELETE CASCADE,
  CONSTRAINT fk_qual_sport FOREIGN KEY (sport_id)   REFERENCES SPORT(sport_id) ON DELETE CASCADE
);

CREATE TABLE WORKS_FOR (
  referee_id  INT NOT NULL,
  venue_id    INT NOT NULL,
  PRIMARY KEY (referee_id, venue_id),
  CONSTRAINT fk_works_ref   FOREIGN KEY (referee_id) REFERENCES REFEREE(referee_id) ON DELETE CASCADE,
  CONSTRAINT fk_works_venue FOREIGN KEY (venue_id)   REFERENCES VENUE(venue_id) ON DELETE CASCADE
);

CREATE TABLE USES (
  tournament_id  INT NOT NULL,
  field_id       INT NOT NULL,
  PRIMARY KEY (tournament_id, field_id),
  CONSTRAINT fk_uses_tour  FOREIGN KEY (tournament_id) REFERENCES TOURNAMENT(tournament_id) ON DELETE CASCADE,
  CONSTRAINT fk_uses_field FOREIGN KEY (field_id)      REFERENCES FIELD(field_id) ON DELETE CASCADE
);

CREATE TABLE TARGETS (
  tournament_id  INT NOT NULL,
  level_id       INT NOT NULL,
  PRIMARY KEY (tournament_id, level_id),
  CONSTRAINT fk_targ_tour  FOREIGN KEY (tournament_id) REFERENCES TOURNAMENT(tournament_id) ON DELETE CASCADE,
  CONSTRAINT fk_targ_level FOREIGN KEY (level_id)      REFERENCES LEVEL(level_id) ON DELETE CASCADE
);

CREATE TABLE REGISTERS_IN (
  team_id         INT NOT NULL,
  tournament_id   INT NOT NULL,
  registered_at   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  payment_status  VARCHAR(10) NOT NULL DEFAULT 'pending',
  PRIMARY KEY (team_id, tournament_id),
  CONSTRAINT chk_reg_pay CHECK (payment_status IN ('pending','paid','refunded')),
  CONSTRAINT fk_reg_team FOREIGN KEY (team_id)       REFERENCES TEAM(team_id) ON DELETE CASCADE,
  CONSTRAINT fk_reg_tour FOREIGN KEY (tournament_id) REFERENCES TOURNAMENT(tournament_id) ON DELETE CASCADE
);

CREATE TABLE WATCHES (
  user_id        INT NOT NULL,
  game_id        INT NOT NULL,
  checked_in_at  DATETIME NULL,      -- NULL until the spectator actually arrives
  PRIMARY KEY (user_id, game_id),
  CONSTRAINT fk_watch_user FOREIGN KEY (user_id) REFERENCES USER(user_id) ON DELETE CASCADE,
  CONSTRAINT fk_watch_game FOREIGN KEY (game_id) REFERENCES GAME(game_id) ON DELETE CASCADE
);

-- Reflexive association GAME (proposer) MERGES_WITH GAME (receiver)
CREATE TABLE MERGES_WITH (
  proposer_game_id  INT NOT NULL,
  receiver_game_id  INT NOT NULL,
  proposed_start    DATETIME NOT NULL,
  proposed_end      DATETIME NOT NULL,
  status            VARCHAR(10) NOT NULL DEFAULT 'pending',
  created_at        DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (proposer_game_id, receiver_game_id),
  CONSTRAINT chk_merge_time   CHECK (proposed_end > proposed_start),
  CONSTRAINT chk_merge_status CHECK (status IN ('pending','accepted','declined')),
  CONSTRAINT fk_merge_prop FOREIGN KEY (proposer_game_id) REFERENCES GAME(game_id) ON DELETE CASCADE,
  CONSTRAINT fk_merge_recv FOREIGN KEY (receiver_game_id) REFERENCES GAME(game_id) ON DELETE CASCADE
);

-- USER (0,n) PLAYS_ON (0,n) GAME_SIDE  -> FK (game_id, label) references the weak entity
CREATE TABLE PLAYS_ON (
  user_id    INT NOT NULL,
  game_id    INT NOT NULL,
  label      CHAR(1) NOT NULL,
  status     VARCHAR(10) NOT NULL DEFAULT 'confirmed',
  joined_at  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (user_id, game_id, label),
  CONSTRAINT chk_plays_status CHECK (status IN ('confirmed','waiting','left')),
  CONSTRAINT fk_plays_user FOREIGN KEY (user_id) REFERENCES USER(user_id) ON DELETE CASCADE,
  CONSTRAINT fk_plays_side FOREIGN KEY (game_id, label) REFERENCES GAME_SIDE(game_id, label) ON DELETE CASCADE
);

-- Indexes for the searches the app runs most often
CREATE INDEX idx_game_start  ON GAME(start_time);
CREATE INDEX idx_venue_city  ON VENUE(city);
CREATE INDEX idx_plays_game  ON PLAYS_ON(game_id, label, status);
