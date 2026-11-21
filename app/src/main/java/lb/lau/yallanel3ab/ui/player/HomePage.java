package lb.lau.yallanel3ab.ui.player;

import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import lb.lau.yallanel3ab.db.Database;
import lb.lau.yallanel3ab.db.Database.Row;
import lb.lau.yallanel3ab.db.GameRepo;
import lb.lau.yallanel3ab.db.TournamentRepo;
import lb.lau.yallanel3ab.db.UserRepo;
import lb.lau.yallanel3ab.model.Session;
import lb.lau.yallanel3ab.ui.DataTable;
import lb.lau.yallanel3ab.ui.Shell;
import lb.lau.yallanel3ab.ui.Ui;

import java.sql.SQLException;
import java.util.List;

/** Dashboard: numbers, tournament notifications, next games, games needing a decision. */
public class HomePage {
    private final Shell shell;

    public HomePage(Shell shell) { this.shell = shell; }

    public Node view() {
        int me = Session.userId();
        String first = Session.user().label().split(" ")[0];
        VBox page = Ui.page("Hi " + first + "!", "Here is what's happening in your games.");

        try {
            Row s = UserRepo.stats(me);
            HBox stats = new HBox(12,
                    Ui.stat(s.getString("upcoming"), "Upcoming games"),
                    Ui.stat(s.getString("played"), "Games played"),
                    Ui.stat(s.getString("teams"), "Teams"),
                    Ui.stat(s.getString("alerts"), "Tournaments for your level"));
            page.getChildren().add(stats);

            // Games the user organizes that passed their fill deadline without enough players
            List<Row> shortGames = GameRepo.shortGames(me);
            for (Row g : shortGames) {
                int missing = g.getInt("missing");
                Label warn = new Label("Your " + g.getString("sport") + " game on "
                        + DataTable.format(g.get("start_time")) + " is still missing " + missing
                        + (missing == 1 ? " player" : " players")
                        + " and its fill deadline has passed. Play with fewer, cancel, or propose a merge in My games.");
                warn.setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
                warn.setWrapText(true);
                warn.getStyleClass().add("banner-warning");
                warn.setMaxWidth(Double.MAX_VALUE);
                warn.setOnMouseClicked(e -> shell.go("My games"));
                page.getChildren().add(warn);
            }

            DataTable alerts = new DataTable("No open tournament matches your sports and levels right now.");
            alerts.setRows(TournamentRepo.alerts(me));
            alerts.setPrefHeight(150);
            DataTable next = new DataTable("No upcoming games. Find one or book a field!");
            next.setRows(GameRepo.myGames(me, false));

            page.getChildren().addAll(
                    Ui.bar(Ui.section("Tournament alerts for your level"), Ui.spacer(),
                            link("See tournaments", "Tournaments")),
                    alerts,
                    Ui.bar(Ui.section("Your next games"), Ui.spacer(),
                            link("Find a game", "Find a game"), link("Book a game", "Book a game")),
                    next);
            VBox.setVgrow(next, javafx.scene.layout.Priority.ALWAYS);
        } catch (SQLException e) {
            page.getChildren().add(new Label(Database.friendly(e)));
        }
        return page;
    }

    private Node link(String text, String target) {
        var b = Ui.button(text, "flat", "accent");
        b.setOnAction(e -> shell.go(target));
        return b;
    }
}
