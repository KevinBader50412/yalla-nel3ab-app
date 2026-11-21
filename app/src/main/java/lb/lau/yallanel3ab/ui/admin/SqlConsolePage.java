package lb.lau.yallanel3ab.ui.admin;

import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import lb.lau.yallanel3ab.db.Database;
import lb.lau.yallanel3ab.ui.DataTable;
import lb.lau.yallanel3ab.ui.Ui;

import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;

/** Expert console: runs any SQL statement against the database and shows the result. */
public class SqlConsolePage {

    private static final Map<String, String> EXAMPLES = new LinkedHashMap<>();
    static {
        EXAMPLES.put("Upcoming games with venue and organizer (join)", """
            SELECT g.game_id, s.name AS sport, v.name AS venue, u.name AS organizer, g.start_time, g.status
              FROM GAME g JOIN SPORT s ON s.sport_id = g.sport_id
              JOIN FIELD f ON f.field_id = g.field_id JOIN VENUE v ON v.venue_id = f.venue_id
              JOIN USER u ON u.user_id = g.organizer_id
             WHERE g.start_time > NOW() ORDER BY g.start_time;""");
        EXAMPLES.put("Users from Zahle OR Jbeil", "SELECT name, city, email FROM USER WHERE city = 'Zahle' OR city = 'Jbeil';");
        EXAMPLES.put("Open games without a level AND without a referee",
                "SELECT game_id, start_time, players_per_side FROM GAME WHERE status = 'open' AND level_id IS NULL AND referee_id IS NULL;");
        EXAMPLES.put("Free spots per open game (GROUP BY / HAVING)", """
            SELECT g.game_id, 2 * g.players_per_side - COUNT(p.user_id) AS free_spots
              FROM GAME g LEFT JOIN PLAYS_ON p ON p.game_id = g.game_id AND p.status = 'confirmed'
             WHERE g.status = 'open' GROUP BY g.game_id, g.players_per_side HAVING free_spots > 0;""");
        EXAMPLES.put("Break a rule: join a full side (trigger C9)",
                "INSERT INTO PLAYS_ON (user_id, game_id, label) VALUES (2, 12, 'A');");
        EXAMPLES.put("Break a rule: double-book a field (trigger C2)", """
            INSERT INTO GAME (start_time, end_time, players_per_side, fill_deadline, field_id, sport_id, organizer_id)
            SELECT start_time + INTERVAL 30 MINUTE, end_time + INTERVAL 30 MINUTE, 5, start_time, field_id, sport_id, 3
              FROM GAME WHERE game_id = 4;""");
        EXAMPLES.put("Tournament alerts for every user (view)", "SELECT * FROM v_tournament_alerts ORDER BY user_id;");
    }

    public Node view() {
        TextArea sql = new TextArea("SELECT * FROM v_game_overview;");
        sql.getStyleClass().add("sql-editor");
        sql.setPrefRowCount(7);
        ComboBox<String> examples = new ComboBox<>();
        examples.getItems().addAll(EXAMPLES.keySet());
        examples.setPromptText("Load an example...");
        examples.setOnAction(e -> { if (examples.getValue() != null) sql.setText(EXAMPLES.get(examples.getValue())); });

        DataTable result = new DataTable("Run a query to see its result.");
        Label status = new Label();
        status.getStyleClass().add("page-subtitle");
        Button run = Ui.button("Run  (Ctrl+Enter)", "accent");
        Runnable execute = () -> {
            String text = sql.getText().trim();
            if (text.endsWith(";")) text = text.substring(0, text.length() - 1);
            long t0 = System.currentTimeMillis();
            try {
                var rows = Database.execute(text);
                result.setRows(rows);
                status.setText(rows.size() + " row(s) in " + (System.currentTimeMillis() - t0) + " ms");
                status.getStyleClass().remove("text-danger");
            } catch (SQLException ex) {
                status.setText("Error " + ex.getErrorCode() + ": " + ex.getMessage());
                if (!status.getStyleClass().contains("text-danger")) status.getStyleClass().add("text-danger");
            }
        };
        run.setOnAction(e -> execute.run());
        sql.setOnKeyPressed(e -> { if (e.getCode() == KeyCode.ENTER && e.isShortcutDown()) { execute.run(); e.consume(); } });

        VBox page = Ui.page("SQL console", "For expert users: any statement runs directly on the database, and every constraint still applies.",
                Ui.bar(examples, Ui.spacer(), run), sql, status, result);
        VBox.setVgrow(result, Priority.ALWAYS);
        return page;
    }
}
