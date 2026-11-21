package lb.lau.yallanel3ab.ui.player;

import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;
import lb.lau.yallanel3ab.db.Database.Row;
import lb.lau.yallanel3ab.db.GameRepo;
import lb.lau.yallanel3ab.model.Session;
import lb.lau.yallanel3ab.ui.DataTable;
import lb.lau.yallanel3ab.ui.Ui;

import java.time.LocalDateTime;
import java.time.LocalTime;

/** The user's games: upcoming, history, and merge proposals for games he organizes. */
public class MyGamesPage {

    private final DataTable upcoming = new DataTable("No upcoming games.");
    private final DataTable history = new DataTable("No past games yet.");
    private final DataTable merges = new DataTable("No merge proposals.");

    public Node view() {
        Button lineup = Ui.button("See line-up");
        Button leave = Ui.button("Leave game", "danger");
        Button unwatch = Ui.button("Stop watching");
        Button playAnyway = Ui.button("Play with current players", "success");
        Button merge = Ui.button("Propose a merge");
        Button cancel = Ui.button("Cancel game", "danger");
        lineup.setOnAction(e -> lineup(upcoming));
        leave.setOnAction(e -> leave());
        unwatch.setOnAction(e -> unwatch());
        playAnyway.setOnAction(e -> playAnyway());
        merge.setOnAction(e -> proposeMerge());
        cancel.setOnAction(e -> cancel());
        upcoming.setOnMouseClicked(e -> { if (e.getClickCount() == 2) lineup(upcoming); });
        history.setOnMouseClicked(e -> { if (e.getClickCount() == 2) lineup(history); });

        Label organizerTools = new Label("As organizer:");
        organizerTools.getStyleClass().add("form-label");
        VBox upcomingBox = new VBox(10, upcoming,
                Ui.bar(lineup, leave, unwatch, Ui.spacer(), organizerTools, playAnyway, merge, cancel));
        VBox.setVgrow(upcoming, javafx.scene.layout.Priority.ALWAYS);

        Button accept = Ui.button("Accept merge", "success");
        Button decline = Ui.button("Decline", "danger");
        accept.setOnAction(e -> answerMerge(true));
        decline.setOnAction(e -> answerMerge(false));
        Label help = Ui.subtitle("When two games are short of players, one organizer can propose to play together. "
                + "If the other organizer accepts, every player moves into one game at the proposed time.");
        VBox mergeBox = new VBox(10, help, merges, Ui.bar(accept, decline));
        VBox.setVgrow(merges, javafx.scene.layout.Priority.ALWAYS);

        TabPane tabs = new TabPane(
                new Tab("Upcoming", upcomingBox),
                new Tab("History", history),
                new Tab("Merge proposals", mergeBox));
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        for (Tab t : tabs.getTabs()) ((javafx.scene.layout.Region) t.getContent()).setPadding(new javafx.geometry.Insets(12, 0, 0, 0));

        refresh();
        return Ui.page("My games", "Games you play in, organize or watch.", tabs);
    }

    private void refresh() {
        int me = Session.userId();
        Ui.attempt(() -> {
            upcoming.setRows(GameRepo.myGames(me, false));
            history.setRows(GameRepo.myGames(me, true));
            merges.setRows(GameRepo.mergeRequests(me));
        });
    }

    private Row chosen(DataTable t) {
        Row r = t.selected();
        if (r == null) Ui.info("Select a game in the list first.");
        return r;
    }

    private Row organized() {
        Row r = chosen(upcoming);
        if (r == null) return null;
        if (r.getInt("_organizer") != Session.userId()) {
            Ui.info("Only the organizer of this game can do that.");
            return null;
        }
        return r;
    }

    private void lineup(DataTable t) {
        Row g = chosen(t);
        if (g != null) FindGamePage.showLineup(g.getInt("_id"),
                g.getString("Sport") + " at " + g.getString("Venue") + ", " + DataTable.format(g.get("When")));
    }

    private void leave() {
        Row g = chosen(upcoming);
        if (g == null || !Ui.confirm("Leave this game?")) return;
        Ui.attempt(() -> {
            String replacement = GameRepo.leave(Session.userId(), g.getInt("_id"));
            if (replacement != null) Ui.info(replacement + " was on the waiting list and takes your place.");
            refresh();
        });
    }

    private void unwatch() {
        Row g = chosen(upcoming);
        if (g == null) return;
        Ui.attempt(() -> { GameRepo.stopWatching(Session.userId(), g.getInt("_id")); refresh(); });
    }

    private void playAnyway() {
        Row g = organized();
        if (g == null) return;
        if (Ui.confirm("Confirm the game with the players you have (" + g.getString("Players") + ")?"))
            Ui.attempt(() -> { GameRepo.confirmAnyway(g.getInt("_id")); refresh(); });
    }

    private void cancel() {
        Row g = organized();
        if (g == null) return;
        Ui.ask("Why are you cancelling? Players will see this reason.", "").ifPresent(reason ->
                Ui.attempt(() -> { GameRepo.cancel(g.getInt("_id"), reason); refresh(); }));
    }

    private void proposeMerge() {
        Row g = organized();
        if (g == null) return;
        DataTable candidates = new DataTable("No other open game of this sport on that day.");
        if (!Ui.attempt(() -> candidates.setRows(GameRepo.mergeCandidates(g.getInt("_id"))))) return;
        candidates.setPrefSize(680, 220);

        LocalDateTime current = FindGamePage.toLdt(g.get("When"));
        ComboBox<LocalTime> start = new ComboBox<>();
        for (int h = 7; h <= 23; h++) { start.getItems().add(LocalTime.of(h, 0)); start.getItems().add(LocalTime.of(h, 30)); }
        start.setValue(current.toLocalTime());
        ComboBox<Integer> length = new ComboBox<>();
        length.getItems().addAll(60, 90, 120);
        length.setValue(60);

        GridPane form = Ui.form();
        Ui.addRow(form, "Merge into", candidates);
        Ui.addRow(form, "New start time", start);
        Ui.addRow(form, "Duration (minutes)", length);
        if (!Ui.formDialog("Propose a merge", form)) return;
        Row other = candidates.selected();
        if (other == null) { Ui.info("Choose the game to merge with."); return; }
        LocalDateTime s = current.toLocalDate().atTime(start.getValue());
        if (Ui.attempt(() -> GameRepo.proposeMerge(g.getInt("_id"), other.getInt("_id"), s, s.plusMinutes(length.getValue())))) {
            Ui.info("Proposal sent to " + other.getString("Organizer") + ".");
            refresh();
        }
    }

    private void answerMerge(boolean accept) {
        Row m = merges.selected();
        if (m == null) { Ui.info("Select a proposal first."); return; }
        if (!"Received".equals(m.getString("Direction")) || !"pending".equals(m.getString("Status"))) {
            Ui.info("You can only answer pending proposals sent to you.");
            return;
        }
        if (accept && !Ui.confirm("Accept? All players of the other game will join yours at the new time.")) return;
        Ui.attempt(() -> {
            if (accept) GameRepo.acceptMerge(m.getInt("_proposer"), m.getInt("_receiver"));
            else GameRepo.declineMerge(m.getInt("_proposer"), m.getInt("_receiver"));
            refresh();
            if (accept) Ui.info("Games merged. Check the new line-up in Upcoming.");
        });
    }
}
