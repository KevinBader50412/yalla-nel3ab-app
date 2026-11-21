package lb.lau.yallanel3ab.ui.player;

import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ChoiceDialog;
import javafx.scene.control.TabPane;
import javafx.scene.control.Tab;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import lb.lau.yallanel3ab.db.Database.Row;
import lb.lau.yallanel3ab.db.TeamRepo;
import lb.lau.yallanel3ab.db.TournamentRepo;
import lb.lau.yallanel3ab.model.Option;
import lb.lau.yallanel3ab.model.Session;
import lb.lau.yallanel3ab.ui.DataTable;
import lb.lau.yallanel3ab.ui.Ui;

import java.util.List;

/** Tournament notifications for the user's levels, all tournaments, and team registration. */
public class TournamentsPage {

    private final DataTable forYou = new DataTable("No open tournament targets your level in your sports yet.");
    private final DataTable all = new DataTable("No tournaments.");

    public Node view() {
        Button register1 = Ui.button("Register my team", "accent");
        Button details1 = Ui.button("Teams and games");
        register1.setOnAction(e -> register(forYou));
        details1.setOnAction(e -> details(forYou));
        Button register2 = Ui.button("Register my team", "accent");
        Button withdraw = Ui.button("Withdraw my team", "danger");
        Button details2 = Ui.button("Teams and games");
        register2.setOnAction(e -> register(all));
        withdraw.setOnAction(e -> withdraw());
        details2.setOnAction(e -> details(all));

        VBox a = new VBox(10, Ui.subtitle("Open tournaments in the sports you play, targeting your level. "
                + "Only team captains can register a team."), forYou, Ui.bar(register1, details1));
        VBox b = new VBox(10, all, Ui.bar(register2, withdraw, Ui.spacer(), details2));
        VBox.setVgrow(forYou, Priority.ALWAYS);
        VBox.setVgrow(all, Priority.ALWAYS);
        TabPane tabs = new TabPane(new Tab("For you", a), new Tab("All tournaments", b));
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        a.setPadding(new javafx.geometry.Insets(12, 0, 0, 0));
        b.setPadding(new javafx.geometry.Insets(12, 0, 0, 0));
        refresh();
        return Ui.page("Tournaments", "Compete with your team.", tabs);
    }

    private void refresh() {
        Ui.attempt(() -> {
            forYou.setRows(TournamentRepo.alerts(Session.userId()));
            all.setRows(TournamentRepo.all());
        });
    }

    private Row chosen(DataTable t) {
        Row r = t.selected();
        if (r == null) Ui.info("Select a tournament first.");
        return r;
    }

    private void register(DataTable from) {
        Row t = chosen(from);
        if (t == null) return;
        Ui.attempt(() -> {
            Row full = TournamentRepo.get(t.getInt("_id"));
            List<Option> teams = TeamRepo.captainOf(Session.userId(), full.getInt("sport_id"));
            if (teams.isEmpty()) {
                Ui.info("You need to be captain of a team in this sport to register.");
                return;
            }
            ChoiceDialog<Option> d = new ChoiceDialog<>(teams.get(0), teams);
            d.setTitle("Register");
            d.setHeaderText(t.getString("Tournament"));
            d.setContentText("Team:");
            var team = d.showAndWait();
            if (team.isEmpty()) return;
            TournamentRepo.register(team.get().id(), t.getInt("_id"));
            Ui.info(team.get().label() + " is registered. Pay the entry fee at the venue to confirm.");
            refresh();
        });
    }

    private void withdraw() {
        Row t = chosen(all);
        if (t == null) return;
        Ui.attempt(() -> {
            Row full = TournamentRepo.get(t.getInt("_id"));
            List<Option> mine = TeamRepo.captainOf(Session.userId(), full.getInt("sport_id"));
            List<Integer> registered = TournamentRepo.registrations(t.getInt("_id")).stream().map(r -> r.getInt("_id")).toList();
            Option team = mine.stream().filter(o -> registered.contains(o.id())).findFirst().orElse(null);
            if (team == null) { Ui.info("None of the teams you captain is registered here."); return; }
            if (Ui.confirm("Withdraw " + team.label() + " from " + t.getString("Tournament") + "?")) {
                TournamentRepo.withdraw(team.id(), t.getInt("_id"));
                refresh();
            }
        });
    }

    private void details(DataTable from) {
        Row t = chosen(from);
        if (t == null) return;
        DataTable teams = new DataTable("No team registered yet.");
        DataTable games = new DataTable("No games scheduled yet.");
        Ui.attempt(() -> {
            teams.setRows(TournamentRepo.registrations(t.getInt("_id")));
            games.setRows(TournamentRepo.games(t.getInt("_id")));
        });
        teams.setPrefHeight(180);
        games.setPrefHeight(200);
        VBox content = new VBox(8, Ui.section("Registered teams"), teams, Ui.section("Games"), games);
        content.setPrefWidth(760);
        javafx.scene.control.Dialog<Void> d = new javafx.scene.control.Dialog<>();
        d.setTitle("Tournament");
        d.setHeaderText(t.getString("Tournament"));
        d.getDialogPane().setContent(content);
        d.getDialogPane().getButtonTypes().add(javafx.scene.control.ButtonType.CLOSE);
        d.showAndWait();
    }
}
