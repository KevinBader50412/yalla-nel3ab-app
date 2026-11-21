package lb.lau.yallanel3ab.ui.admin;

import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import lb.lau.yallanel3ab.db.CatalogRepo;
import lb.lau.yallanel3ab.db.Database.Row;
import lb.lau.yallanel3ab.db.TournamentRepo;
import lb.lau.yallanel3ab.model.Option;
import lb.lau.yallanel3ab.ui.CheckList;
import lb.lau.yallanel3ab.ui.DataTable;
import lb.lau.yallanel3ab.ui.Ui;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Create and manage tournaments: target levels, fields used, registrations and payments. */
public class TournamentAdminPage {

    private final DataTable table = new DataTable("No tournaments yet.");
    private final DataTable teams = new DataTable("Select a tournament to see its teams.");

    public Node view() {
        Button add = Ui.button("New tournament", "accent"), edit = Ui.button("Edit"), del = Ui.button("Delete", "danger");
        Button paid = Ui.button("Mark as paid", "success"), refund = Ui.button("Mark as refunded");
        add.setOnAction(e -> edit(null));
        edit.setOnAction(e -> { Row r = table.selected(); if (r != null) edit(r); else Ui.info("Select a tournament first."); });
        del.setOnAction(e -> {
            Row r = table.selected();
            if (r != null && Ui.confirm("Delete " + r.getString("Tournament") + " and its registrations?"))
                Ui.attempt(() -> { TournamentRepo.delete(r.getInt("_id")); refresh(); });
        });
        paid.setOnAction(e -> payment("paid"));
        refund.setOnAction(e -> payment("refunded"));
        table.getSelectionModel().selectedItemProperty().addListener((o, a, b) -> showTeams());

        VBox top = new VBox(8, table, Ui.bar(add, edit, del));
        VBox bottom = new VBox(8, Ui.section("Registered teams"), teams, Ui.bar(paid, refund));
        VBox.setVgrow(table, Priority.ALWAYS);
        VBox.setVgrow(teams, Priority.ALWAYS);
        SplitPane split = new SplitPane(top, bottom);
        split.setOrientation(javafx.geometry.Orientation.VERTICAL);
        refresh();
        return Ui.page("Tournaments", "Players are notified of open tournaments that target their level in the tournament's sport.", split);
    }

    private void refresh() {
        Ui.attempt(() -> table.setRows(TournamentRepo.all()));
        showTeams();
    }

    private void showTeams() {
        Row t = table.selected();
        Ui.attempt(() -> teams.setRows(t == null ? List.of() : TournamentRepo.registrations(t.getInt("_id"))));
    }

    private void payment(String status) {
        Row t = table.selected(), team = teams.selected();
        if (t == null || team == null) { Ui.info("Select a tournament, then a team."); return; }
        Ui.attempt(() -> { TournamentRepo.setPayment(team.getInt("_id"), t.getInt("_id"), status); showTeams(); });
    }

    private void edit(Row r) {
        TextField name = new TextField();
        ComboBox<Option> sport = new ComboBox<>();
        DatePicker start = new DatePicker(LocalDate.now().plusWeeks(3)), end = new DatePicker(LocalDate.now().plusWeeks(4));
        Spinner<Integer> max = new Spinner<>(2, 128, 8);
        TextField fee = new TextField("0");
        ComboBox<String> status = new ComboBox<>();
        status.getItems().addAll("open", "full", "ongoing", "finished", "cancelled");
        status.setValue("open");
        CheckList levels = new CheckList(List.of(), List.of());
        CheckList fields = new CheckList(List.of(), List.of());
        Integer id = r == null ? null : r.getInt("_id");
        List<Integer> chosenFields = new java.util.ArrayList<>();

        Ui.attempt(() -> {
            sport.getItems().setAll(CatalogRepo.sports());
            List<Integer> lv = List.of();
            if (id != null) {
                Row t = TournamentRepo.get(id);
                name.setText(t.getString("name"));
                int sid = t.getInt("sport_id");
                sport.getItems().stream().filter(o -> o.id() == sid).findFirst().ifPresent(sport::setValue);
                start.setValue(((java.sql.Date) toDate(t.get("start_date"))).toLocalDate());
                end.setValue(((java.sql.Date) toDate(t.get("end_date"))).toLocalDate());
                max.getValueFactory().setValue(t.getInt("max_teams"));
                fee.setText(((BigDecimal) t.get("entry_fee")).stripTrailingZeros().toPlainString());
                status.setValue(t.getString("status"));
                lv = TournamentRepo.levelIds(id);
                chosenFields.addAll(TournamentRepo.fieldIds(id));
            }
            levels.setOptions(CatalogRepo.levels(), lv);
        });
        Runnable loadFields = () -> Ui.attempt(() -> fields.setOptions(
                sport.getValue() == null ? List.of() : CatalogRepo.fieldsFor(sport.getValue().id()), chosenFields));
        loadFields.run();
        sport.setOnAction(e -> loadFields.run());

        GridPane form = Ui.form();
        Ui.addRow(form, "Name", name);
        Ui.addRow(form, "Sport", sport);
        Ui.addRow(form, "Starts", start);
        Ui.addRow(form, "Ends", end);
        Ui.addRow(form, "Maximum teams", max);
        Ui.addRow(form, "Entry fee ($)", fee);
        Ui.addRow(form, "Status", status);
        Ui.addRow(form, "Target levels", levels);
        Ui.addRow(form, "Fields used", fields);
        fields.setPrefWrapLength(420);
        while (Ui.formDialog(r == null ? "New tournament" : "Edit tournament", form)) {
            if (Ui.attempt(() -> {
                BigDecimal f;
                try { f = new BigDecimal(Ui.require(fee, "Entry fee")); }
                catch (NumberFormatException ex) { throw new IllegalArgumentException("The entry fee must be a number."); }
                if (levels.checkedIds().isEmpty()) throw new IllegalArgumentException("Tick at least one target level.");
                TournamentRepo.save(id, Ui.require(name, "Name"), Ui.require(sport, "a sport").id(), start.getValue(),
                        end.getValue(), max.getValue(), f, status.getValue(), levels.checkedIds(), fields.checkedIds());
            })) { refresh(); return; }
        }
    }

    private static Object toDate(Object o) {
        return o instanceof LocalDate d ? java.sql.Date.valueOf(d) : o;
    }
}
