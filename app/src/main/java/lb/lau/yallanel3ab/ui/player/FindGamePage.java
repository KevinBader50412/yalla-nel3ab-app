package lb.lau.yallanel3ab.ui.player;

import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import lb.lau.yallanel3ab.db.CatalogRepo;
import lb.lau.yallanel3ab.db.Database.Row;
import lb.lau.yallanel3ab.db.GameRepo;
import lb.lau.yallanel3ab.model.Option;
import lb.lau.yallanel3ab.model.Session;
import lb.lau.yallanel3ab.ui.DataTable;
import lb.lau.yallanel3ab.ui.Ui;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.SQLException;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** Search upcoming games and join a side, the waiting list, or watch. */
public class FindGamePage {

    private static final Option ALL = new Option(0, "All sports");
    private final ComboBox<Option> sport = new ComboBox<>();
    private final ComboBox<String> city = new ComboBox<>();
    private final DatePicker from = new DatePicker(LocalDate.now());
    private final CheckBox onlyFree = new CheckBox("Only games with free spots");
    private final CheckBox myLevel = new CheckBox("Only games at my level");
    private final DataTable table = new DataTable("No game matches these filters.");

    public Node view() {
        Ui.attempt(() -> {
            sport.getItems().add(ALL);
            sport.getItems().addAll(CatalogRepo.sports());
            city.getItems().add("All cities");
            city.getItems().addAll(CatalogRepo.cities());
        });
        sport.setValue(ALL);
        city.setValue("All cities");
        onlyFree.setSelected(true);
        myLevel.setSelected(true);
        sport.setOnAction(e -> search());
        city.setOnAction(e -> search());
        from.setOnAction(e -> search());
        onlyFree.setOnAction(e -> search());
        myLevel.setOnAction(e -> search());

        Button joinA = Ui.button("Join side A", "accent");
        Button joinB = Ui.button("Join side B", "accent");
        Button waiting = Ui.button("Join waiting list");
        Button watch = Ui.button("Watch as spectator");
        Button lineup = Ui.button("See line-up");
        joinA.setOnAction(e -> join("A", false));
        joinB.setOnAction(e -> join("B", false));
        waiting.setOnAction(e -> joinWaiting());
        watch.setOnAction(e -> watch());
        lineup.setOnAction(e -> lineup());
        table.setOnMouseClicked(e -> { if (e.getClickCount() == 2) lineup(); });

        VBox page = Ui.page("Find a game", "Upcoming games looking for players. Pick one and choose your side.",
                Ui.bar(new Label("Sport"), sport, new Label("City"), city, new Label("From"), from),
                Ui.bar(onlyFree, myLevel),
                table,
                Ui.bar(joinA, joinB, waiting, Ui.spacer(), watch, lineup));
        search();
        return page;
    }

    private void search() {
        Ui.attempt(() -> table.setRows(GameRepo.search(
                sport.getValue() == null || sport.getValue().id() == 0 ? null : sport.getValue().id(),
                city.getValue() == null || city.getValue().startsWith("All") ? null : city.getValue(),
                from.getValue(), onlyFree.isSelected(), myLevel.isSelected(), Session.userId())));
    }

    private Row chosen() {
        Row r = table.selected();
        if (r == null) Ui.info("Select a game in the list first.");
        return r;
    }

    /** Each player's share of the field price for the whole game. */
    static String share(Row game) throws SQLException {
        Row d = GameRepo.details(game.getInt("_id"));
        BigDecimal price = (BigDecimal) d.get("price_per_hour");
        LocalDateTime start = toLdt(d.get("start_time")), end = toLdt(d.get("end_time"));
        long minutes = Duration.between(start, end).toMinutes();
        BigDecimal total = price.multiply(BigDecimal.valueOf(minutes)).divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP);
        BigDecimal each = total.divide(BigDecimal.valueOf(2L * d.getInt("players_per_side")), 2, RoundingMode.HALF_UP);
        return "$" + each.stripTrailingZeros().toPlainString() + " each (field: $" + total.stripTrailingZeros().toPlainString() + ")";
    }

    static LocalDateTime toLdt(Object o) {
        return o instanceof java.sql.Timestamp t ? t.toLocalDateTime() : (LocalDateTime) o;
    }

    private void join(String side, boolean waitingList) {
        Row g = chosen();
        if (g == null) return;
        try {
            Row s = GameRepo.side(g.getInt("_id"), side);
            String team = s.getString("team") == null ? "" : " (" + s.getString("team") + ")";
            if (!Ui.confirm("Join side " + side + team + " for " + g.getString("Sport") + " at " + g.getString("Venue")
                    + ", " + DataTable.format(g.get("When")) + "?\nCost: " + share(g))) return;
        } catch (SQLException ex) {
            Ui.attempt(() -> { throw ex; });
            return;
        }
        if (Ui.attempt(() -> GameRepo.join(Session.userId(), g.getInt("_id"), side, waitingList))) {
            Ui.info(waitingList ? "You're on the waiting list for side " + side + ". You'll get the first free place."
                                : "You're in! See you on the field.");
            search();
        }
    }

    private void joinWaiting() {
        Row g = chosen();
        if (g == null) return;
        ChoiceDialog<String> d = new ChoiceDialog<>("A", "A", "B");
        d.setHeaderText(null);
        d.setTitle("Waiting list");
        d.setContentText("Which side do you want to wait for?");
        d.showAndWait().ifPresent(side -> {
            if (Ui.attempt(() -> GameRepo.join(Session.userId(), g.getInt("_id"), side, true))) {
                Ui.info("You're on the waiting list for side " + side + ".");
                search();
            }
        });
    }

    private void watch() {
        Row g = chosen();
        if (g == null) return;
        if (Ui.attempt(() -> GameRepo.watch(Session.userId(), g.getInt("_id"))))
            Ui.info("Added to your games as a spectator.");
    }

    private void lineup() {
        Row g = chosen();
        if (g == null) return;
        showLineup(g.getInt("_id"), g.getString("Sport") + " at " + g.getString("Venue") + ", " + DataTable.format(g.get("When")));
    }

    static void showLineup(int gameId, String header) {
        DataTable t = new DataTable("Nobody has joined yet.");
        if (Ui.attempt(() -> t.setRows(GameRepo.lineup(gameId))))
            Ui.tableDialog("Line-up", header, t);
    }
}
