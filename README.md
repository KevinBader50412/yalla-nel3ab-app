# Yalla Nel3ab

A multisport booking web app for Lebanon, backed by a MySQL database that enforces every business rule itself. Players book a field, fill a game with others at their level, join as individuals or as a team, merge two short-staffed games, and get alerts for tournaments that target their level. Venue admins manage venues, fields, referees and tournaments, run reports, and query the database from a built-in SQL console.

Team project for COE 418 Database Systems (Fall 2026), Lebanese American University. Original team repository: [elie-jabbour/Yalla-nel3ab](https://github.com/elie-jabbour/Yalla-nel3ab).

## Highlights

- **MySQL 8 database:** 21 tables designed from a conceptual (Merise) and logical data model, with primary and foreign keys and CHECK constraints.
- **18 business rules enforced in the database** by triggers and stored procedures, for example no double booking of a field, no player above a side's capacity, and a minimum level per game. Because the rules live in MySQL, they hold for any client.
- **Stored procedures and views:** a transactional `accept_merge` procedure that moves the players of one game into another, and views for game overviews and level-based tournament alerts.
- **Java 21 backend with no framework:** the JDK's built-in `HttpServer`, a JSON API of about 70 routes, and repositories that talk to MySQL through JDBC with prepared statements only.
- **Browser front end** in plain HTML, CSS and JavaScript that works on desktop and phone, in light and dark mode.
- **Tested:** 30 expert queries (`sql/04_queries.sql`) and 29 statements that must be rejected, one per rule (`sql/05_constraint_tests.sql`).

## Tech stack

MySQL 8 · SQL (triggers, stored procedures, views, transactions) · Java 21 · JDBC (MySQL Connector/J) · Maven · HTML, CSS, JavaScript

## How it works

```
Browser (app.js)  --HTTP + form data-->  Java server (WebServer.java)
                                           |  matches the URL to a route
                                           v
                                         Repositories (db/*Repo.java)
                                           |  prepared SQL through JDBC
                                           v
                                         MySQL: tables + triggers check every rule
Browser  <--JSON--  Java server  <--rows, or an error naming the broken rule--
```

## Folders

```
sql/
  01_schema.sql            tables, primary/foreign keys, CHECK constraints
  02_constraints.sql       business rules C1-C18 (triggers), stored procedures, views
  03_data.sql              sample data (dates are relative to today)
  04_queries.sql           30 expert test queries: selection, projection, AND/OR, joins,
                           grouping, nested queries, insert/update/delete
  04_queries_output.txt    what those queries return on the sample data
  05_constraint_tests.sql  29 statements that must FAIL (one per rule), plus the merge procedure
  06_worst_case_data.sql   stress data: very long names, non-Latin text, empty games
app/                       Maven project: the web server and API (web/), the browser
                           front end (resources/web/) and the db/ repositories that hold all the SQL
docs/
  yalla-nel3ab-cdm.drawio  conceptual data model (Merise), with a PNG preview
  yalla-nel3ab-ldm.drawio  logical data model
  report/report.pdf        5-page IEEE Computer Society report (LaTeX source next to it)
  presentation/            data-model presentation (PowerPoint and PDF)
  screenshots/             figures used in the report
```

## Run it in the browser with GitHub Codespaces (nothing to install)

1. On the repository page, click **Code → Codespaces → Create codespace on main**.
2. Wait 3 to 5 minutes the first time: Codespaces starts Java 21 and MySQL 8, and loads `sql/01` to `sql/03`.
3. The server starts in the terminal by itself. When the **Ports** tab shows 8080, open it (globe icon) to use the app.

To reset the data, run in the Codespace terminal:

```bash
for f in sql/01_schema.sql sql/02_constraints.sql sql/03_data.sql; do mysql -h 127.0.0.1 -u root < $f; done
```

Stop the Codespace when you are done (Code → Codespaces → ⋯ → Stop) so it does not use your free hours.

## 1. Install the tools (macOS)

1. **Java 21**: install the Temurin JDK 21 from adoptium.net, or run `brew install --cask temurin@21`.
2. **Maven**: run `brew install maven`. IntelliJ IDEA also works, since it has Maven built in.
3. **MySQL 8**: install MySQL Community Server from dev.mysql.com, or run `brew install mysql` then `brew services start mysql`. Note the root password you choose. MySQL Workbench is useful for running the scripts.

## 2. Create the database

Run the scripts in order, either from the terminal in the project folder:

```bash
mysql -u root -p < sql/01_schema.sql
mysql -u root -p < sql/02_constraints.sql
mysql -u root -p < sql/03_data.sql
```

or in MySQL Workbench, by opening each file and clicking the lightning icon.

**Reset before a demo:** run the three scripts again. The sample games are dated relative to the day you load them, so there are always upcoming games.

To see the tests:

```bash
mysql -u root -p -t < sql/04_queries.sql
mysql -u root -p --force < sql/05_constraint_tests.sql   # every error shown is expected
```

## 3. Run the web app

1. Make sure `app/src/main/resources/db.properties` has the right MySQL user and password.
2. Start the server, either:
   - in IntelliJ: open `app/src/main/java/lb/lau/yallanel3ab/web/WebServer.java` and click the green ▶ next to `main`, or
   - in a terminal: `cd app && mvn compile exec:java`
3. Open **http://localhost:8080** in a browser. Sign in by choosing a player, or click **Venue admin** for the venue, referee, tournament, reports and SQL-console screens.

To try it on your phone, the server listens on this computer only (127.0.0.1). Open the browser's device mode (Chrome: ⌥⌘I, then the phone icon) to see the phone layout.

## 4. Demo accounts and what to show

All people are fictional. Sign in by picking a name; there are no passwords, because authentication is out of scope.

| Sign in as | Shows |
|---|---|
| **Charbel Daher** | Home with 2 tournament alerts (Advanced in football, Intermediate in basketball); Find a game; joining the basketball game |
| **Anthony Matar** (beginner) | Joining game 4 (Intermediate minimum) is refused by rule C12 |
| **Joe Rizk** | Joining the full tennis game is refused by rule C9; joining its waiting list works |
| **Christelle Aoun** | Leaving the tennis game: Charbel, first on the waiting list, takes her place automatically |
| **Nour Sfeir** | My games → Merge proposals: accept game 10 merging into game 9 (runs the stored procedure `accept_merge`). As captain of the beginner team Zahle Eagles, registering in the Winter Futsal Cup (All tournaments tab) is refused by rule C15 |
| **Ziad Fakhoury** | Captain of Kaslik Lions: Teams with members; Tournaments → withdraw Kaslik Lions from the Winter Futsal Cup and register it again |
| **Venue administration** | CRUD on venues, fields, referees and tournaments, Reports, and the SQL console for expert queries |

In **Book a game**, trying 7 p.m. in 3 days on Kaslik Sports Club Pitch 1 shows the double-booking rule (C2).

## Business rules enforced by the database

| Rule | Meaning |
|---|---|
| C1 | A game's sport must be supported by its field |
| C2 | No two games on the same field at the same time |
| C3-C5 | A referee must be qualified for the sport, work at the venue, and not be double-booked |
| C6 | A tournament game uses one of the tournament's fields, its sport and its dates |
| C7 | Every game gets exactly two sides, A and B (created by trigger) |
| C8 | A team representing a side must play that sport |
| C9 | A side cannot exceed its number of players |
| C10 | A player cannot be on both sides |
| C11 | A player cannot play two overlapping games |
| C12 | A player must meet the game's minimum level in that sport |
| C13 | Nobody joins a cancelled, merged or finished game |
| C14 | One captain per team |
| C15 | Tournament registration needs the right sport, a target level and a free place |
| C16 | Merges only between open games of the same sport |
| C17 | A player of a game cannot also be its spectator |
| C18 | A team-only side accepts only that team's members |

Game status (open/full) and tournament status (open/full) are updated automatically by triggers.

## Credits

- MySQL Connector/J: dev.mysql.com
