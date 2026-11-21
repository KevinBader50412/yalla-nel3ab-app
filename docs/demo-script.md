# Yalla Nel3ab: 20-minute demo script

Three presenters (A, B, C below; put your names in). Rehearse it once with a stopwatch. Each block lists who talks, what to click, and what the audience should see.

## Before the demo (10 minutes earlier)

1. Start MySQL: `brew services start mysql`.
2. Reset the data so the sample games are dated from today:
   ```bash
   mysql -u root -p < sql/01_schema.sql
   mysql -u root -p < sql/02_constraints.sql
   mysql -u root -p < sql/03_data.sql
   ```
3. In IntelliJ, run `web/WebServer.java` (green ▶ next to `main`).
4. Open `http://localhost:8080/#login` in the browser. Zoom the browser to 125% so the room can read it.
5. Keep a terminal open in the project folder for the SQL part, and MySQL Workbench as a backup.

Dates below are relative: the scripts always create a game "in 2 days", "in 3 days" and so on.

## Running order

| Time | Who | Part |
| --- | --- | --- |
| 0:00 – 1:30 | A | The idea and the architecture |
| 1:30 – 6:00 | A | A player's day: home, search, join, the level rule |
| 6:00 – 10:00 | B | Organizing: booking, double booking, waiting list, merge |
| 10:00 – 13:00 | B | Teams and tournaments |
| 13:00 – 17:30 | C | The database side: admin, reports, SQL console, rule tests |
| 17:30 – 20:00 | All | Wrap-up and questions |

## 0:00 – 1:30 · The idea (A)

- One sentence: players in Lebanon book a field and fill a pickup game with people at their level.
- Show the architecture: browser → Java server → MySQL. All 18 business rules live in MySQL triggers, so they hold for any client.
- Stay on the sign-in page: there are no passwords, because authentication is out of scope; you pick a fictional player.

## 1:30 – 6:00 · A player's day (A)

1. **Sign in as Charbel Daher.**
   - **Home** shows his next game as a big card, his record, and "Tournaments at your level". He is Advanced in football and Intermediate in basketball, so he gets matching alerts. Say: this list is the view `v_tournament_alerts`.
2. **Find a game.**
   - Tick **At my level**. Say: this compares `LEVEL.rank_value` with the game's minimum rank in an `EXISTS` subquery.
   - Click the **Padel** chip. Say: each filter adds one `AND ... = ?` to a query on `v_game_overview`.
   - Open the padel game **in 6 days** at Jounieh Racket Center and show the line-up: two sides, a dot per place. Side A is full (2/2), side B is empty.
   - Click **Join side B**. The places left go down by one. Say: when the last place goes, the game turns **full** by itself (trigger `refresh_game_status`).
3. **Sign out, then sign in as Anthony Matar** (a beginner).
   - Find the football game at **Kaslik Sports Club in 3 days, 19:00** (minimum level Intermediate). Click **Join side A**.
   - The red message reads "Your level in this sport is below the level the game requires" (**rule C12**). Say: the trigger refused the INSERT, and the app only shows the message.

## 6:00 – 10:00 · Organizing (B)

1. **Sign in as Joe Rizk. Book a field.**
   - Sport **Football 5-a-side**, field **Kaslik Sports Club, Pitch 1**, date **in 3 days**, time **19:00**. Click **Book this field**.
   - Refused: "The field is already booked during this time slot" (**rule C2**). Change the time to **21:00** and book again: it works, and Joe is the first player on side A, all in one transaction.
2. **Waiting list.** Still as Joe, open the **tennis game in 9 days** (one player per side, full). The buttons offer **Waiting list** instead of Join.
3. **Sign in as Christelle Aoun.** My games → the tennis game → **Leave game**.
   - Toast: Charbel, who was first on the waiting list, took her place. Say: leaving runs one transaction that deletes her row and promotes the first `waiting` player.
4. **Sign in as Nour Sfeir.** My games → **Merge requests**.
   - Another Zahle game, with 2 players, asks to join hers, which has 4. Click **Accept**.
   - Say: this runs the stored procedure `accept_merge` in one transaction. It moves the players to the side with fewer players and marks the other game **merged**. Show the game now at 3 against 3.

## 10:00 – 13:00 · Teams and tournaments (B)

1. **Sign in as Ziad Fakhoury**, captain of Kaslik Lions. **Teams**: open Kaslik Lions and show the members and the captain badge. Say: rule C14 allows only one captain.
2. **Tournaments**: withdraw Kaslik Lions from the **Winter Futsal Cup**, then register it again.
3. **Sign in as Nour Sfeir**, captain of the beginner team Zahle Eagles. Try to register Zahle Eagles in the **Winter Futsal Cup**.
   - Refused: the team level is not one of the tournament's target levels (**rule C15**).

## 13:00 – 17:30 · The database side (C)

1. **Sign out, then click "Venue admin"** on the sign-in page.
   - **Venues**: show a venue and its fields. Add a field to show the insert and the sports it supports (the SUPPORTS table).
   - **Reports**: click two or three reports, for example *Bookings and revenue per venue* (JOIN + GROUP BY + SUM) and *Games per sport and status*.
2. **SQL console.** Type and run:
   ```sql
   SELECT sport, venue, start_time, players_a, players_b
     FROM v_game_overview
    WHERE status = 'open' ORDER BY start_time;
   ```
   Then show a rule refusing a direct insert, without the app:
   ```sql
   INSERT INTO PLAYS_ON (user_id, game_id, label) VALUES (2, 12, 'A')
   ```
   Result: "This side is already full. (rule C9)". Say: the same rule protects the database from the app, the console and Workbench alike.
3. **Terminal.** Show the test scripts briefly:
   ```bash
   mysql -u root -p -t < sql/04_queries.sql          # 30 queries: joins, GROUP BY, nested, division
   mysql -u root -p --force < sql/05_constraint_tests.sql   # 29 statements, every one refused
   ```
   Scroll to one division query (users who play every sport offered in Jounieh) and to two refusals.

## 17:30 – 20:00 · Wrap-up (all)

- Numbers to say: 21 tables, 18 business rules in 17 triggers and 4 procedures, 2 views, 30 test queries, 29 constraint tests, about 70 web routes.
- Limits, said honestly: no real passwords; one server handles one request at a time; no online payment.
- Next steps: authentication, payments, results that update player levels, a mobile app.
- Take questions. Short answers to the likely ones are in the team study guide.

## If something goes wrong

| Problem | Do this |
| --- | --- |
| "Cannot reach the database" | `brew services start mysql`, then refresh |
| A step was already done in rehearsal | Rerun the three SQL scripts (30 seconds) and restart the server |
| The app skips the sign-in page | Click **Sign out**, or open `#login` |
| The browser froze | Show the same rule in the SQL console instead |
