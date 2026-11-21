package lb.lau.yallanel3ab.web;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import lb.lau.yallanel3ab.db.*;
import lb.lau.yallanel3ab.db.Database.Row;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The web version of Yalla Nel3ab. A small HTTP server (built into Java, no framework)
 * serves the browser pages from /web and a JSON API on /api that calls the same
 * repositories as the desktop app, so every SQL query and every trigger rule is shared.
 *
 * Start it, then open http://localhost:8080 in a browser.
 */
public final class WebServer {

    /** One API call: query/form parameters, the parts captured from the path, the signed-in user. */
    static final class Req {
        final Map<String, List<String>> params;
        final Matcher path;
        final Integer user;
        Req(Map<String, List<String>> params, Matcher path, Integer user) {
            this.params = params; this.path = path; this.user = user;
        }
        String str(String k) {
            List<String> v = params.get(k);
            String s = v == null || v.isEmpty() ? null : v.get(0).trim();
            return s == null || s.isEmpty() ? null : s;
        }
        String need(String k, String label) {
            String s = str(k);
            if (s == null) throw new IllegalArgumentException(label + " is required.");
            return s;
        }
        Integer intOrNull(String k) { String s = str(k); return s == null ? null : Integer.valueOf(s); }
        int num(String k, String label) { return Integer.parseInt(need(k, label)); }
        boolean bool(String k) { return "true".equals(str(k)) || "on".equals(str(k)); }
        List<Integer> ints(String k) {
            List<Integer> out = new ArrayList<>();
            for (String s : params.getOrDefault(k, List.of())) if (!s.isBlank()) out.add(Integer.valueOf(s.trim()));
            return out;
        }
        LocalDate date(String k) { String s = str(k); return s == null ? null : LocalDate.parse(s); }
        LocalDateTime dateTime(String k) { String s = str(k); return s == null ? null : LocalDateTime.parse(s); }
        BigDecimal money(String k, String label) {
            try { return new BigDecimal(need(k, label)); }
            catch (NumberFormatException e) { throw new IllegalArgumentException(label + " must be a number."); }
        }
        int pathInt(int group) { return Integer.parseInt(path.group(group)); }
        int me() {
            if (user == null) throw new IllegalArgumentException("Please sign in again.");
            return user;
        }
    }

    @FunctionalInterface
    interface Handler { Object handle(Req r) throws SQLException; }

    private record Route(String method, Pattern pattern, Handler handler) {}

    private final List<Route> routes = new ArrayList<>();

    private void get(String path, Handler h) { routes.add(new Route("GET", Pattern.compile(path), h)); }
    private void post(String path, Handler h) { routes.add(new Route("POST", Pattern.compile(path), h)); }

    private static Map<String, Object> ok() { return Map.of("ok", true); }

    // =======================================================================
    //  API routes: each one is a thin call to a repository method
    // =======================================================================
    private void defineRoutes() {
        // ---- sign in, profile ------------------------------------------------
        get("/api/users", r -> UserRepo.allUsers());
        post("/api/users", r -> Map.of("id", UserRepo.create(r.need("name", "Name"), r.need("email", "E-mail"),
                r.need("phone", "Phone"), r.date("birthdate"), r.need("city", "City"))));
        get("/api/me", r -> UserRepo.get(r.me()));
        post("/api/me", r -> { UserRepo.update(r.me(), r.need("name", "Name"), r.need("email", "E-mail"),
                r.need("phone", "Phone"), r.date("birthdate"), r.need("city", "City")); return ok(); });
        get("/api/me/stats", r -> UserRepo.stats(r.me()));
        get("/api/me/profiles", r -> UserRepo.profiles(r.me()));
        post("/api/me/profiles", r -> { UserRepo.saveProfile(r.me(), r.num("sport", "A sport"), r.num("level", "A level")); return ok(); });
        post("/api/me/profiles/(\\d+)/delete", r -> { UserRepo.deleteProfile(r.pathInt(1)); return ok(); });

        // ---- reference data ---------------------------------------------------
        get("/api/sports", r -> CatalogRepo.sports());
        get("/api/levels", r -> CatalogRepo.levels());
        get("/api/cities", r -> CatalogRepo.cities());
        get("/api/venues", r -> CatalogRepo.venues());
        get("/api/fields", r -> CatalogRepo.fieldsFor(r.num("sport", "A sport")));
        get("/api/referees", r -> CatalogRepo.refereesFor(r.num("sport", "A sport"), r.num("field", "A field")));
        get("/api/tournaments/using", r -> TournamentRepo.usingField(r.num("sport", "A sport"), r.num("field", "A field")));

        // ---- games --------------------------------------------------------------
        get("/api/games/search", r -> GameRepo.search(r.intOrNull("sport"), r.str("city"), r.date("from"),
                r.bool("free"), r.bool("level"), r.me()));
        get("/api/games/mine", r -> GameRepo.myGames(r.me(), r.bool("past")));
        get("/api/games/short", r -> GameRepo.shortGames(r.me()));
        get("/api/games/(\\d+)", r -> GameRepo.details(r.pathInt(1)));
        get("/api/games/(\\d+)/lineup", r -> GameRepo.lineup(r.pathInt(1)));
        get("/api/games/(\\d+)/side/([AB])", r -> GameRepo.side(r.pathInt(1), r.path.group(2)));
        post("/api/games/(\\d+)/join", r -> { GameRepo.join(r.me(), r.pathInt(1), r.need("side", "A side"), r.bool("waiting")); return ok(); });
        post("/api/games/(\\d+)/leave", r -> {
            String replacement = GameRepo.leave(r.me(), r.pathInt(1));
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("ok", true);
            m.put("replacement", replacement);
            return m;
        });
        post("/api/games/(\\d+)/watch", r -> { GameRepo.watch(r.me(), r.pathInt(1)); return ok(); });
        post("/api/games/(\\d+)/unwatch", r -> { GameRepo.stopWatching(r.me(), r.pathInt(1)); return ok(); });
        post("/api/games/(\\d+)/cancel", r -> { organizer(r); GameRepo.cancel(r.pathInt(1), r.need("reason", "A reason")); return ok(); });
        post("/api/games/(\\d+)/confirm", r -> { organizer(r); GameRepo.confirmAnyway(r.pathInt(1)); return ok(); });
        get("/api/games/(\\d+)/merge-candidates", r -> GameRepo.mergeCandidates(r.pathInt(1)));
        post("/api/games/(\\d+)/merge", r -> {
            organizer(r);
            LocalDateTime start = r.dateTime("start");
            if (start == null) throw new IllegalArgumentException("A start time is required.");
            GameRepo.proposeMerge(r.pathInt(1), r.num("other", "The other game"), start, start.plusMinutes(r.num("minutes", "A duration")));
            return ok();
        });
        post("/api/games", r -> {
            LocalDateTime start = r.dateTime("start");
            if (start == null) throw new IllegalArgumentException("Please choose a date and a start time.");
            if (start.isBefore(LocalDateTime.now())) throw new IllegalArgumentException("The start time is in the past.");
            LocalDateTime fill = start.minusHours(r.num("deadline", "A fill deadline"));
            if (fill.isBefore(LocalDateTime.now())) fill = start;
            Integer a = r.intOrNull("teamA"), b = r.intOrNull("teamB");
            if (a != null && a.equals(b)) throw new IllegalArgumentException("A team cannot play against itself.");
            int id = GameRepo.create(new GameRepo.NewGame(start, start.plusMinutes(r.num("minutes", "A duration")),
                    r.num("players", "Players per side"), fill, r.num("field", "A field"), r.num("sport", "A sport"),
                    r.intOrNull("level"), r.me(), r.intOrNull("referee"), r.intOrNull("tournament"),
                    a, a == null || r.bool("teamAOpen"), b, r.bool("iPlay")));
            return Map.of("id", id);
        });
        get("/api/merges", r -> GameRepo.mergeRequests(r.me()));
        post("/api/merges/accept", r -> { GameRepo.acceptMerge(r.num("proposer", "Game"), r.num("receiver", "Game")); return ok(); });
        post("/api/merges/decline", r -> { GameRepo.declineMerge(r.num("proposer", "Game"), r.num("receiver", "Game")); return ok(); });

        // ---- teams ----------------------------------------------------------------
        get("/api/teams/mine", r -> TeamRepo.myTeams(r.me()));
        get("/api/teams/other", r -> TeamRepo.otherTeams(r.me(), r.intOrNull("sport")));
        get("/api/teams/mine-for", r -> TeamRepo.myTeamsFor(r.me(), r.num("sport", "A sport")));
        get("/api/teams/for", r -> TeamRepo.teamsFor(r.num("sport", "A sport")));
        get("/api/teams/captain-of", r -> TeamRepo.captainOf(r.me(), r.num("sport", "A sport")));
        get("/api/teams/(\\d+)/members", r -> TeamRepo.members(r.pathInt(1)));
        post("/api/teams", r -> Map.of("id", TeamRepo.create(r.need("name", "Team name"), r.num("sport", "A sport"),
                r.num("level", "A level"), r.me())));
        post("/api/teams/(\\d+)/join", r -> { TeamRepo.join(r.me(), r.pathInt(1)); return ok(); });
        post("/api/teams/(\\d+)/leave", r -> { TeamRepo.leave(r.me(), r.pathInt(1)); return ok(); });
        post("/api/teams/(\\d+)/captain", r -> {
            if (!TeamRepo.isCaptain(r.me(), r.pathInt(1))) throw new IllegalArgumentException("Only the captain can pass on the role.");
            TeamRepo.makeCaptain(r.pathInt(1), r.num("user", "A member"));
            return ok();
        });

        // ---- tournaments --------------------------------------------------------------
        get("/api/tournaments", r -> TournamentRepo.all());
        get("/api/tournaments/alerts", r -> TournamentRepo.alerts(r.me()));
        get("/api/tournaments/(\\d+)", r -> TournamentRepo.get(r.pathInt(1)));
        get("/api/tournaments/(\\d+)/registrations", r -> TournamentRepo.registrations(r.pathInt(1)));
        get("/api/tournaments/(\\d+)/games", r -> TournamentRepo.games(r.pathInt(1)));
        get("/api/tournaments/(\\d+)/teams", r -> TournamentRepo.registeredTeams(r.pathInt(1)));
        get("/api/tournaments/(\\d+)/levels", r -> TournamentRepo.levelIds(r.pathInt(1)));
        get("/api/tournaments/(\\d+)/fields", r -> TournamentRepo.fieldIds(r.pathInt(1)));
        post("/api/tournaments/(\\d+)/register", r -> {
            int team = r.num("team", "A team");
            Row t = TournamentRepo.get(r.pathInt(1));
            boolean captain = TeamRepo.captainOf(r.me(), t.getInt("sport_id")).stream().anyMatch(o -> o.id() == team);
            if (!captain) throw new IllegalArgumentException("Only the captain of the team can register it.");
            TournamentRepo.register(team, r.pathInt(1));
            return ok();
        });
        post("/api/tournaments/(\\d+)/withdraw", r -> {
            int team = r.num("team", "A team");
            if (!TeamRepo.isCaptain(r.me(), team)) throw new IllegalArgumentException("Only the captain of the team can withdraw it.");
            TournamentRepo.withdraw(team, r.pathInt(1));
            return ok();
        });

        // ---- venue administration -----------------------------------------------------------
        get("/api/admin/venues", r -> CatalogRepo.venueTable());
        post("/api/admin/venues", r -> {
            Integer id = r.intOrNull("id");
            if (id == null) CatalogRepo.addVenue(r.need("name", "Name"), r.need("address", "Address"), r.need("city", "City"));
            else CatalogRepo.updateVenue(id, r.need("name", "Name"), r.need("address", "Address"), r.need("city", "City"));
            return ok();
        });
        post("/api/admin/venues/(\\d+)/delete", r -> { CatalogRepo.deleteVenue(r.pathInt(1)); return ok(); });
        get("/api/admin/venues/(\\d+)/fields", r -> CatalogRepo.fieldTable(r.pathInt(1)));
        get("/api/admin/fields/(\\d+)/sports", r -> CatalogRepo.fieldSports(r.pathInt(1)));
        post("/api/admin/fields", r -> {
            if (r.ints("sports").isEmpty()) throw new IllegalArgumentException("Tick at least one sport.");
            CatalogRepo.saveField(r.intOrNull("id"), r.num("venue", "A venue"), r.need("name", "Name"),
                    r.need("surface", "Surface"), r.money("price", "The price"), r.ints("sports"));
            return ok();
        });
        post("/api/admin/fields/(\\d+)/delete", r -> { CatalogRepo.deleteField(r.pathInt(1)); return ok(); });
        get("/api/admin/referees", r -> CatalogRepo.refereeTable());
        get("/api/admin/referees/(\\d+)", r -> {
            Map<String, Object> m = new LinkedHashMap<>(CatalogRepo.referee(r.pathInt(1)));
            m.put("sports", CatalogRepo.refereeSports(r.pathInt(1)));
            m.put("venues", CatalogRepo.refereeVenues(r.pathInt(1)));
            return m;
        });
        post("/api/admin/referees", r -> {
            CatalogRepo.saveReferee(r.intOrNull("id"), r.need("name", "Name"), r.need("phone", "Phone"),
                    r.need("certification", "Certification"), r.money("fee", "The fee"), r.ints("sports"), r.ints("venues"));
            return ok();
        });
        post("/api/admin/referees/(\\d+)/delete", r -> { CatalogRepo.deleteReferee(r.pathInt(1)); return ok(); });
        post("/api/admin/tournaments", r -> {
            if (r.ints("levels").isEmpty()) throw new IllegalArgumentException("Tick at least one target level.");
            TournamentRepo.save(r.intOrNull("id"), r.need("name", "Name"), r.num("sport", "A sport"), r.date("start"),
                    r.date("end"), r.num("maxTeams", "Maximum teams"), r.money("fee", "The entry fee"),
                    r.need("status", "Status"), r.ints("levels"), r.ints("fields"));
            return ok();
        });
        post("/api/admin/tournaments/(\\d+)/delete", r -> { TournamentRepo.delete(r.pathInt(1)); return ok(); });
        post("/api/admin/tournaments/(\\d+)/payment", r -> {
            TournamentRepo.setPayment(r.num("team", "A team"), r.pathInt(1), r.need("status", "A status"));
            return ok();
        });
        get("/api/admin/reports", r -> new ArrayList<>(ReportRepo.REPORTS.keySet()));
        get("/api/admin/report", r -> ReportRepo.run(r.need("title", "A report")));
        post("/api/admin/sql", r -> Database.execute(stripSemicolon(r.need("sql", "A statement"))));
    }

    private static String stripSemicolon(String s) {
        s = s.trim();
        return s.endsWith(";") ? s.substring(0, s.length() - 1) : s;
    }

    private static void organizer(Req r) throws SQLException {
        Row g = GameRepo.details(r.pathInt(1));
        if (g == null || g.getInt("organizer_id") != r.me())
            throw new IllegalArgumentException("Only the organizer of this game can do that.");
    }

    // =======================================================================
    //  HTTP plumbing
    // =======================================================================
    private static Map<String, List<String>> parse(String query, Map<String, List<String>> into) {
        if (query == null || query.isEmpty()) return into;
        for (String pair : query.split("&")) {
            if (pair.isEmpty()) continue;
            int eq = pair.indexOf('=');
            String k = URLDecoder.decode(eq < 0 ? pair : pair.substring(0, eq), StandardCharsets.UTF_8);
            String v = eq < 0 ? "" : URLDecoder.decode(pair.substring(eq + 1), StandardCharsets.UTF_8);
            into.computeIfAbsent(k, x -> new ArrayList<>()).add(v);
        }
        return into;
    }

    private static void send(HttpExchange ex, int status, String type, byte[] body) throws IOException {
        ex.getResponseHeaders().set("Content-Type", type);
        ex.getResponseHeaders().set("Cache-Control", "no-store");
        ex.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        ex.sendResponseHeaders(status, body.length);
        try (OutputStream os = ex.getResponseBody()) { os.write(body); }
    }

    private static void sendJson(HttpExchange ex, int status, Object value) throws IOException {
        send(ex, status, "application/json; charset=utf-8", Json.write(value).getBytes(StandardCharsets.UTF_8));
    }

    private void handleApi(HttpExchange ex) throws IOException {
        String method = ex.getRequestMethod();
        String path = ex.getRequestURI().getPath();
        try {
            Map<String, List<String>> params = parse(ex.getRequestURI().getRawQuery(), new HashMap<>());
            if ("POST".equals(method)) {
                try (InputStream in = ex.getRequestBody()) {
                    parse(new String(in.readAllBytes(), StandardCharsets.UTF_8), params);
                }
            }
            String userHeader = ex.getRequestHeaders().getFirst("X-User");
            Integer user = userHeader == null || userHeader.isBlank() ? null : Integer.valueOf(userHeader);
            for (Route route : routes) {
                if (!route.method().equals(method)) continue;
                Matcher m = route.pattern().matcher(path);
                if (m.matches()) {
                    sendJson(ex, 200, route.handler().handle(new Req(params, m, user)));
                    return;
                }
            }
            sendJson(ex, 404, Map.of("error", "Unknown address: " + path));
        } catch (SQLException e) {
            sendJson(ex, 400, Map.of("error", Database.friendly(e)));
        } catch (IllegalArgumentException | java.time.format.DateTimeParseException e) {
            String msg = e.getMessage() == null ? "Something is missing." : e.getMessage();
            if (e instanceof NumberFormatException) msg = "A number was expected.";
            if (e instanceof java.time.format.DateTimeParseException) msg = "That date or time is not valid.";
            sendJson(ex, 400, Map.of("error", msg));
        } catch (RuntimeException e) {
            e.printStackTrace();
            sendJson(ex, 500, Map.of("error", "Something went wrong on the server: " + e));
        }
    }

    private static final Map<String, String> TYPES = Map.of(
            "html", "text/html; charset=utf-8", "css", "text/css; charset=utf-8",
            "js", "text/javascript; charset=utf-8", "svg", "image/svg+xml",
            "png", "image/png", "jpg", "image/jpeg", "ttf", "font/ttf", "ico", "image/x-icon");

    private void handleStatic(HttpExchange ex) throws IOException {
        String path = ex.getRequestURI().getPath();
        if (path.equals("/") || path.isEmpty()) path = "/index.html";
        if (path.contains("..")) { send(ex, 400, "text/plain", "Bad path".getBytes()); return; }
        String resource = path.startsWith("/fonts/") ? path : "/web" + path;
        try (InputStream in = WebServer.class.getResourceAsStream(resource)) {
            if (in == null) { send(ex, 404, "text/plain; charset=utf-8", "Not found".getBytes()); return; }
            String ext = path.substring(path.lastIndexOf('.') + 1);
            send(ex, 200, TYPES.getOrDefault(ext, "application/octet-stream"), in.readAllBytes());
        }
    }

    public static void main(String[] args) throws Exception {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : 8080;
        WebServer app = new WebServer();
        app.defineRoutes();
        // Bound to this computer only. One request at a time, so the single
        // JDBC connection is never shared between two requests.
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);
        server.createContext("/api/", app::handleApi);
        server.createContext("/", app::handleStatic);
        server.setExecutor(null);
        server.start();
        try {
            Database.get();
            System.out.println("Connected to MySQL.");
        } catch (SQLException e) {
            System.out.println("Warning: " + Database.friendly(e));
        }
        System.out.println("Yalla Nel3ab is running: open http://localhost:" + port + " in your browser.");
        Runtime.getRuntime().addShutdownHook(new Thread(Database::close));
    }
}
