package lb.lau.yallanel3ab.ui.player;

import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;
import lb.lau.yallanel3ab.db.*;
import lb.lau.yallanel3ab.model.Option;
import lb.lau.yallanel3ab.model.Session;
import lb.lau.yallanel3ab.ui.Shell;
import lb.lau.yallanel3ab.ui.Ui;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;

/** Book a field and open a game: the triggers check the field, time slot, referee and tournament. */
public class BookGamePage {

    private static final Option NONE = new Option(0, "None");
    /** Usual number of players per side for each sport name. */
    private static final Map<String, Integer> DEFAULT_PLAYERS = Map.of(
            "Football 5-a-side", 5, "Basketball", 3, "Padel", 2, "Tennis", 1, "Volleyball", 6);

    private final Shell shell;
    private final ComboBox<Option> sport = new ComboBox<>();
    private final ComboBox<Option> field = new ComboBox<>();
    private final DatePicker date = new DatePicker(LocalDate.now().plusDays(1));
    private final ComboBox<LocalTime> time = new ComboBox<>();
    private final ComboBox<Integer> minutes = new ComboBox<>();
    private final Spinner<Integer> players = new Spinner<>(1, 11, 5);
    private final ComboBox<Option> level = new ComboBox<>();
    private final ComboBox<Integer> deadline = new ComboBox<>();
    private final ComboBox<Option> referee = new ComboBox<>();
    private final ComboBox<Option> tournament = new ComboBox<>();
    private final ComboBox<Option> teamA = new ComboBox<>();
    private final CheckBox teamAOpen = new CheckBox("Let other players fill side A");
    private final ComboBox<Option> teamB = new ComboBox<>();
    private final CheckBox iPlay = new CheckBox("I play on side A");
    private final Label summary = new Label();

    public BookGamePage(Shell shell) { this.shell = shell; }

    public Node view() {
        Ui.attempt(() -> {
            sport.getItems().setAll(CatalogRepo.sports());
            level.getItems().add(new Option(0, "Any level"));
            level.getItems().addAll(CatalogRepo.levels());
        });
        level.setValue(level.getItems().isEmpty() ? null : level.getItems().get(0));
        for (int h = 7; h <= 23; h++) {
            time.getItems().add(LocalTime.of(h, 0));
            if (h < 23) time.getItems().add(LocalTime.of(h, 30));
        }
        time.setValue(LocalTime.of(19, 0));
        minutes.getItems().addAll(60, 90, 120);
        minutes.setValue(60);
        minutes.setConverter(new javafx.util.StringConverter<>() {
            public String toString(Integer m) { return m == null ? "" : m / 60 + "h" + (m % 60 == 0 ? "" : " 30"); }
            public Integer fromString(String s) { return null; }
        });
        deadline.getItems().addAll(2, 6, 12, 24, 48);
        deadline.setValue(6);
        deadline.setConverter(new javafx.util.StringConverter<>() {
            public String toString(Integer h) { return h == null ? "" : h + " hours before the game"; }
            public Integer fromString(String s) { return null; }
        });
        teamAOpen.setSelected(true);
        iPlay.setSelected(true);
        players.setEditable(true);

        sport.setOnAction(e -> sportChanged());
        field.setOnAction(e -> fieldChanged());
        tournament.setOnAction(e -> tournamentChanged());
        for (var c : List.of(time, minutes)) c.setOnAction(e -> updateSummary());
        players.valueProperty().addListener((o, a, b) -> updateSummary());
        date.setOnAction(e -> updateSummary());

        GridPane form = Ui.form();
        Ui.addRow(form, "Sport", sport);
        Ui.addRow(form, "Field", field);
        Ui.addRow(form, "Date", date);
        Ui.addRow(form, "Start time", time);
        Ui.addRow(form, "Duration", minutes);
        Ui.addRow(form, "Players per side", players);
        Ui.addRow(form, "Minimum level", level);
        Ui.addRow(form, "Fill deadline", deadline);
        Ui.addRow(form, "Referee (optional)", referee);
        Ui.addRow(form, "Tournament (optional)", tournament);
        Ui.addRow(form, "Side A team", teamA);
        Ui.addRow(form, "", teamAOpen);
        Ui.addRow(form, "Side B team", teamB);
        Ui.addRow(form, "", iPlay);
        form.setMaxWidth(640);

        summary.getStyleClass().add("summary");
        summary.setWrapText(true);
        Button book = Ui.button("Book this game", "accent");
        book.setDefaultButton(true);
        book.setOnAction(e -> book());

        VBox page = Ui.page("Book a game",
                "Choose a sport and a field. Leave the team boxes empty for a pickup game anyone can join.",
                form, summary, Ui.bar(book));
        return new ScrollPane(page) {{ setFitToWidth(true); getStyleClass().add("content"); }};
    }

    private int id(ComboBox<Option> box) {
        return box.getValue() == null ? 0 : box.getValue().id();
    }

    private Integer idOrNull(ComboBox<Option> box) {
        int id = id(box);
        return id == 0 ? null : id;
    }

    private void sportChanged() {
        if (sport.getValue() == null) return;
        int s = sport.getValue().id();
        players.getValueFactory().setValue(DEFAULT_PLAYERS.getOrDefault(sport.getValue().label(), 5));
        Ui.attempt(() -> {
            field.getItems().setAll(CatalogRepo.fieldsFor(s));
            teamA.getItems().setAll(NONE);
            teamA.getItems().addAll(TeamRepo.myTeamsFor(Session.userId(), s));
            teamB.getItems().setAll(NONE);
            teamB.getItems().addAll(TeamRepo.teamsFor(s));
        });
        teamA.setValue(NONE);
        teamB.setValue(NONE);
        field.setValue(field.getItems().isEmpty() ? null : field.getItems().get(0));
        fieldChanged();
    }

    private void fieldChanged() {
        referee.getItems().setAll(NONE);
        tournament.getItems().setAll(NONE);
        if (sport.getValue() != null && field.getValue() != null) {
            Ui.attempt(() -> {
                referee.getItems().addAll(CatalogRepo.refereesFor(sport.getValue().id(), field.getValue().id()));
                tournament.getItems().addAll(TournamentRepo.usingField(sport.getValue().id(), field.getValue().id()));
            });
        }
        referee.setValue(NONE);
        tournament.setValue(NONE);
        updateSummary();
    }

    /** A tournament game is played between registered teams. */
    private void tournamentChanged() {
        Integer t = idOrNull(tournament);
        if (sport.getValue() == null) return;
        Ui.attempt(() -> {
            List<Option> teams = t == null ? TeamRepo.teamsFor(sport.getValue().id()) : TournamentRepo.registeredTeams(t);
            teamB.getItems().setAll(NONE);
            teamB.getItems().addAll(teams);
            if (t != null) {
                teamA.getItems().setAll(NONE);
                teamA.getItems().addAll(teams);
            } else {
                teamA.getItems().setAll(NONE);
                teamA.getItems().addAll(TeamRepo.myTeamsFor(Session.userId(), sport.getValue().id()));
            }
        });
        teamA.setValue(NONE);
        teamB.setValue(NONE);
        if (t != null) { teamAOpen.setSelected(false); iPlay.setSelected(false); }
    }

    private void updateSummary() {
        if (field.getValue() == null || time.getValue() == null || minutes.getValue() == null) {
            summary.setText("");
            return;
        }
        String label = field.getValue().label();
        int dollar = label.indexOf('$');
        int slash = label.indexOf("/h");
        try {
            double price = Double.parseDouble(label.substring(dollar + 1, slash).replace(",", ""));
            double total = price * minutes.getValue() / 60.0;
            double each = total / (2.0 * players.getValue());
            summary.setText(String.format("Field cost: $%.0f in total, about $%.2f per player for %d vs %d.",
                    total, each, players.getValue(), players.getValue()));
        } catch (RuntimeException e) {
            summary.setText("");
        }
    }

    private void book() {
        Ui.attempt(() -> {
            Option s = Ui.require(sport, "a sport");
            Option f = Ui.require(field, "a field");
            if (date.getValue() == null) throw new IllegalArgumentException("Please choose a date.");
            LocalDateTime start = LocalDateTime.of(date.getValue(), Ui.require(time, "a start time"));
            if (start.isBefore(LocalDateTime.now())) throw new IllegalArgumentException("The start time is in the past.");
            LocalDateTime end = start.plusMinutes(minutes.getValue());
            LocalDateTime fill = start.minusHours(deadline.getValue());
            if (fill.isBefore(LocalDateTime.now())) fill = start;
            Integer a = idOrNull(teamA), b = idOrNull(teamB);
            if (a != null && a.equals(b)) throw new IllegalArgumentException("A team cannot play against itself.");

            int id = GameRepo.create(new GameRepo.NewGame(start, end, players.getValue(), fill, f.id(), s.id(),
                    idOrNull(level), Session.userId(), idOrNull(referee), idOrNull(tournament),
                    a, a == null || teamAOpen.isSelected(), b, iPlay.isSelected()));
            Ui.info("Game #" + id + " is booked. Share it so players can join!");
            shell.go("My games");
        });
    }
}
