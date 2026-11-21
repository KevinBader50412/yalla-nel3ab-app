# Yalla Nel3ab

COE 418 Database Systems project, Fall 2026. Yalla Nel3ab is a multisport booking app. Players book a field, fill their game with others at their level, team up, merge short-staffed games, and get told about tournaments that match their level.

- **Database:** MySQL 8, with 21 tables, 18 user-defined rules enforced by triggers, 4 stored procedures and 2 views
- **Web app (main deliverable):** a Java 21 web server (built-in `HttpServer`, no framework) with a JSON API, and a browser front end in HTML, CSS and JavaScript at http://localhost:8080. It works on desktop and phone, in light and dark mode.
- **Desktop app (same database and queries):** Java 21 + JavaFX 21, styled with AtlantaFX (an open-source theme, MIT licence), connected to MySQL through JDBC (MySQL Connector/J)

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
app/                       Maven project: the web app (web/ package + resources/web/)
                           and the JavaFX desktop app, sharing the same db/ repositories
docs/
  yalla-nel3ab-cdm.drawio  conceptual data model (Merise), with a PNG preview
  yalla-nel3ab-ldm.drawio  logical data model
  report/report.pdf        the 5-page IEEE Computer Society report (LaTeX source next to it)
  presentation/            CDM/LDM presentation, 9 slides (PowerPoint and PDF)
  demo-script.md           the 20-minute demo, step by step
  screenshots/             figures used in the report
website/                   optional landing page (not required by the brief)
```

## Deliverables

| Brief asks for | Where |
| --- | --- |
| ER diagram (CDM) and relational schema (LDM) | `docs/*.drawio`, slides 4 to 7 of the presentation |
| RDBMS implementation with data respecting every constraint | `sql/01` to `sql/03` |
| Test queries | `sql/04_queries.sql` (30 queries), `sql/05_constraint_tests.sql` (29 refusals) |
| Graphical application for non-expert users | the web app in `app/` |
| 3-5 page IEEE report | `docs/report/report.pdf` |
| 5-7 minute CDM/LDM presentation | `docs/presentation/` |
| 20-minute demo | `docs/demo-script.md` |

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

## 3b. Run the desktop app (optional)

1. Edit `app/src/main/resources/db.properties` and set `db.password` to your MySQL root password.
2. From the `app` folder:

```bash
cd app
mvn javafx:run
```

The first run downloads JavaFX, AtlantaFX and the MySQL driver.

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

- JavaFX: openjfx.io
- AtlantaFX theme by mkpaz: github.com/mkpaz/atlantafx (MIT licence)
- MySQL Connector/J: dev.mysql.com
