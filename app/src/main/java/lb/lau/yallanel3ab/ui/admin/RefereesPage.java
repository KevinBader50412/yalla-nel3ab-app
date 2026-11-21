package lb.lau.yallanel3ab.ui.admin;

import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import lb.lau.yallanel3ab.db.CatalogRepo;
import lb.lau.yallanel3ab.db.Database.Row;
import lb.lau.yallanel3ab.ui.CheckList;
import lb.lau.yallanel3ab.ui.DataTable;
import lb.lau.yallanel3ab.ui.Ui;

import java.math.BigDecimal;
import java.util.List;

/** Referees, the sports they are qualified for and the venues they work for. */
public class RefereesPage {

    private final DataTable table = new DataTable("No referees yet.");

    public Node view() {
        Button add = Ui.button("Add referee", "accent"), edit = Ui.button("Edit"), del = Ui.button("Delete", "danger");
        add.setOnAction(e -> edit(null));
        edit.setOnAction(e -> { Row r = table.selected(); if (r != null) edit(r); else Ui.info("Select a referee first."); });
        del.setOnAction(e -> {
            Row r = table.selected();
            if (r != null && Ui.confirm("Delete " + r.getString("Referee") + "? Their games will have no referee."))
                Ui.attempt(() -> { CatalogRepo.deleteReferee(r.getInt("_id")); refresh(); });
        });
        table.setOnMouseClicked(e -> { if (e.getClickCount() == 2 && table.selected() != null) edit(table.selected()); });
        refresh();
        return Ui.page("Referees", "A referee can only be assigned to games of a sport he is qualified for, at a venue he works for.",
                table, Ui.bar(add, edit, del));
    }

    private void refresh() {
        Ui.attempt(() -> table.setRows(CatalogRepo.refereeTable()));
    }

    private void edit(Row r) {
        TextField name = new TextField(), phone = new TextField(), cert = new TextField(), fee = new TextField();
        CheckList sports = new CheckList(List.of(), List.of());
        CheckList venues = new CheckList(List.of(), List.of());
        Ui.attempt(() -> {
            Integer id = r == null ? null : r.getInt("_id");
            if (id != null) {
                Row full = CatalogRepo.referee(id);
                name.setText(full.getString("name"));
                phone.setText(full.getString("phone"));
                cert.setText(full.getString("certification"));
                fee.setText(((BigDecimal) full.get("fee_per_game")).stripTrailingZeros().toPlainString());
            }
            sports.setOptions(CatalogRepo.sports(), id == null ? List.of() : CatalogRepo.refereeSports(id));
            venues.setOptions(CatalogRepo.venues(), id == null ? List.of() : CatalogRepo.refereeVenues(id));
        });
        GridPane form = Ui.form();
        Ui.addRow(form, "Name", name);
        Ui.addRow(form, "Phone", phone);
        Ui.addRow(form, "Certification", cert);
        Ui.addRow(form, "Fee per game ($)", fee);
        Ui.addRow(form, "Qualified for", sports);
        Ui.addRow(form, "Works for", venues);
        while (Ui.formDialog(r == null ? "New referee" : "Edit referee", form)) {
            if (Ui.attempt(() -> {
                BigDecimal f;
                try { f = new BigDecimal(Ui.require(fee, "Fee")); }
                catch (NumberFormatException ex) { throw new IllegalArgumentException("The fee must be a number."); }
                CatalogRepo.saveReferee(r == null ? null : r.getInt("_id"), Ui.require(name, "Name"), Ui.require(phone, "Phone"),
                        Ui.require(cert, "Certification"), f, sports.checkedIds(), venues.checkedIds());
            })) { refresh(); return; }
        }
    }
}
