package lb.lau.yallanel3ab.ui.admin;

import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import lb.lau.yallanel3ab.db.CatalogRepo;
import lb.lau.yallanel3ab.db.Database.Row;
import lb.lau.yallanel3ab.ui.CheckList;
import lb.lau.yallanel3ab.ui.DataTable;
import lb.lau.yallanel3ab.ui.Ui;

import java.math.BigDecimal;
import java.util.List;

/** Venues and their fields, with the sports each field supports. */
public class VenuesPage {

    private final DataTable venues = new DataTable("No venues yet.");
    private final DataTable fields = new DataTable("Select a venue to see its fields.");

    public Node view() {
        Button addV = Ui.button("Add venue", "accent"), editV = Ui.button("Edit"), delV = Ui.button("Delete", "danger");
        Button addF = Ui.button("Add field", "accent"), editF = Ui.button("Edit"), delF = Ui.button("Delete", "danger");
        addV.setOnAction(e -> editVenue(null));
        editV.setOnAction(e -> { Row r = venues.selected(); if (r != null) editVenue(r); });
        delV.setOnAction(e -> {
            Row r = venues.selected();
            if (r != null && Ui.confirm("Delete " + r.getString("Venue") + " and all its fields?"))
                Ui.attempt(() -> { CatalogRepo.deleteVenue(r.getInt("_id")); refresh(); });
        });
        addF.setOnAction(e -> editField(null));
        editF.setOnAction(e -> { Row r = fields.selected(); if (r != null) editField(r); });
        delF.setOnAction(e -> {
            Row r = fields.selected();
            if (r != null && Ui.confirm("Delete field " + r.getString("Field") + "?"))
                Ui.attempt(() -> { CatalogRepo.deleteField(r.getInt("_id")); showFields(); });
        });
        venues.getSelectionModel().selectedItemProperty().addListener((o, a, b) -> showFields());

        VBox top = new VBox(8, Ui.section("Venues"), venues, Ui.bar(addV, editV, delV));
        VBox bottom = new VBox(8, Ui.section("Fields of the selected venue"), fields, Ui.bar(addF, editF, delF));
        VBox.setVgrow(venues, Priority.ALWAYS);
        VBox.setVgrow(fields, Priority.ALWAYS);
        SplitPane split = new SplitPane(top, bottom);
        split.setOrientation(javafx.geometry.Orientation.VERTICAL);
        refresh();
        venues.getSelectionModel().selectFirst();
        return Ui.page("Venues & fields", "Each field supports one or more sports. Games can only be booked on a field for a sport it supports.", split);
    }

    private void refresh() {
        Ui.attempt(() -> venues.setRows(CatalogRepo.venueTable()));
        showFields();
    }

    private void showFields() {
        Row v = venues.selected();
        Ui.attempt(() -> fields.setRows(v == null ? List.of() : CatalogRepo.fieldTable(v.getInt("_id"))));
    }

    private void editVenue(Row r) {
        TextField name = new TextField(r == null ? "" : r.getString("Venue"));
        TextField address = new TextField(r == null ? "" : r.getString("Address"));
        TextField city = new TextField(r == null ? "" : r.getString("City"));
        GridPane form = Ui.form();
        Ui.addRow(form, "Name", name);
        Ui.addRow(form, "Address", address);
        Ui.addRow(form, "City", city);
        while (Ui.formDialog(r == null ? "New venue" : "Edit venue", form)) {
            if (Ui.attempt(() -> {
                if (r == null) CatalogRepo.addVenue(Ui.require(name, "Name"), Ui.require(address, "Address"), Ui.require(city, "City"));
                else CatalogRepo.updateVenue(r.getInt("_id"), Ui.require(name, "Name"), Ui.require(address, "Address"), Ui.require(city, "City"));
            })) { refresh(); return; }
        }
    }

    private void editField(Row r) {
        Row v = venues.selected();
        if (v == null) { Ui.info("Select a venue first."); return; }
        TextField name = new TextField(r == null ? "" : r.getString("Field"));
        TextField surface = new TextField(r == null ? "" : r.getString("Surface"));
        TextField price = new TextField(r == null ? "" : r.getString("Price / hour"));
        CheckList sports = new CheckList(List.of(), List.of());
        Ui.attempt(() -> sports.setOptions(CatalogRepo.sports(),
                r == null ? List.of() : CatalogRepo.fieldSports(r.getInt("_id"))));
        GridPane form = Ui.form();
        Ui.addRow(form, "Name", name);
        Ui.addRow(form, "Surface", surface);
        Ui.addRow(form, "Price per hour ($)", price);
        Ui.addRow(form, "Sports", sports);
        while (Ui.formDialog(r == null ? "New field at " + v.getString("Venue") : "Edit field", form)) {
            if (Ui.attempt(() -> {
                BigDecimal p;
                try { p = new BigDecimal(Ui.require(price, "Price")); }
                catch (NumberFormatException ex) { throw new IllegalArgumentException("The price must be a number."); }
                if (sports.checkedIds().isEmpty()) throw new IllegalArgumentException("Tick at least one sport.");
                CatalogRepo.saveField(r == null ? null : r.getInt("_id"), v.getInt("_id"),
                        Ui.require(name, "Name"), Ui.require(surface, "Surface"), p, sports.checkedIds());
            })) { refresh(); return; }
        }
    }
}
