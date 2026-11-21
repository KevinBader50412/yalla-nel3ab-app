package lb.lau.yallanel3ab.ui.player;

import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import lb.lau.yallanel3ab.db.CatalogRepo;
import lb.lau.yallanel3ab.db.Database.Row;
import lb.lau.yallanel3ab.db.TeamRepo;
import lb.lau.yallanel3ab.model.Option;
import lb.lau.yallanel3ab.model.Session;
import lb.lau.yallanel3ab.ui.DataTable;
import lb.lau.yallanel3ab.ui.Ui;

/** The user's teams with their members, and other teams to join. */
public class TeamsPage {

    private static final Option ALL = new Option(0, "All sports");
    private final DataTable mine = new DataTable("You are not in a team yet. Create one or join one below.");
    private final DataTable members = new DataTable("Select one of your teams to see its members.");
    private final DataTable others = new DataTable("No other team for this sport.");
    private final ComboBox<Option> sportFilter = new ComboBox<>();

    public Node view() {
        Button create = Ui.button("Create a team", "accent");
        Button leave = Ui.button("Leave team", "danger");
        Button captain = Ui.button("Make selected member captain");
        Button join = Ui.button("Join this team", "accent");
        create.setOnAction(e -> create());
        leave.setOnAction(e -> leave());
        captain.setOnAction(e -> makeCaptain());
        join.setOnAction(e -> join());
        mine.getSelectionModel().selectedItemProperty().addListener((o, a, b) -> showMembers());

        Ui.attempt(() -> {
            sportFilter.getItems().add(ALL);
            sportFilter.getItems().addAll(CatalogRepo.sports());
        });
        sportFilter.setValue(ALL);
        sportFilter.setOnAction(e -> refresh());

        SplitPane top = new SplitPane(
                box(Ui.section("My teams"), mine, Ui.bar(create, leave)),
                box(Ui.section("Members"), members, Ui.bar(captain)));
        top.setDividerPositions(0.55);
        VBox bottom = box(Ui.bar(Ui.section("Other teams"), Ui.spacer(), new Label("Sport"), sportFilter), others, Ui.bar(join));

        SplitPane split = new SplitPane(top, bottom);
        split.setOrientation(javafx.geometry.Orientation.VERTICAL);
        split.setDividerPositions(0.55);
        refresh();
        mine.getSelectionModel().selectFirst();
        return Ui.page("Teams", "Play with the same friends every week, and enter tournaments together.", split);
    }

    private VBox box(Node header, DataTable table, Node actions) {
        VBox v = new VBox(8, header, table, actions);
        v.setPadding(new javafx.geometry.Insets(8));
        VBox.setVgrow(table, Priority.ALWAYS);
        return v;
    }

    private void refresh() {
        int me = Session.userId();
        Integer sport = sportFilter.getValue() == null || sportFilter.getValue().id() == 0 ? null : sportFilter.getValue().id();
        Ui.attempt(() -> {
            mine.setRows(TeamRepo.myTeams(me));
            others.setRows(TeamRepo.otherTeams(me, sport));
        });
        showMembers();
    }

    private void showMembers() {
        Row t = mine.selected();
        Ui.attempt(() -> members.setRows(t == null ? java.util.List.of() : TeamRepo.members(t.getInt("_id"))));
    }

    private void create() {
        TextField name = new TextField();
        ComboBox<Option> sport = new ComboBox<>();
        ComboBox<Option> level = new ComboBox<>();
        Ui.attempt(() -> { sport.getItems().setAll(CatalogRepo.sports()); level.getItems().setAll(CatalogRepo.levels()); });
        GridPane form = Ui.form();
        Ui.addRow(form, "Team name", name);
        Ui.addRow(form, "Sport", sport);
        Ui.addRow(form, "Level", level);
        while (Ui.formDialog("Create a team", form)) {
            if (Ui.attempt(() -> TeamRepo.create(Ui.require(name, "Team name"), Ui.require(sport, "a sport").id(),
                    Ui.require(level, "a level").id(), Session.userId()))) {
                Ui.info("Team created. You are its captain.");
                refresh();
                return;
            }
        }
    }

    private void leave() {
        Row t = mine.selected();
        if (t == null) { Ui.info("Select one of your teams first."); return; }
        if (Ui.confirm("Leave " + t.getString("Team") + "?"))
            Ui.attempt(() -> { TeamRepo.leave(Session.userId(), t.getInt("_id")); refresh(); });
    }

    private void makeCaptain() {
        Row t = mine.selected();
        Row m = members.selected();
        if (t == null || m == null) { Ui.info("Select your team, then the member who becomes captain."); return; }
        Ui.attempt(() -> {
            if (!TeamRepo.isCaptain(Session.userId(), t.getInt("_id"))) {
                Ui.info("Only the captain can pass on the role.");
                return;
            }
            TeamRepo.makeCaptain(t.getInt("_id"), m.getInt("_id"));
            refresh();
        });
    }

    private void join() {
        Row t = others.selected();
        if (t == null) { Ui.info("Select a team first."); return; }
        if (Ui.attempt(() -> TeamRepo.join(Session.userId(), t.getInt("_id")))) {
            Ui.info("Welcome to " + t.getString("Team") + "!");
            refresh();
        }
    }
}
