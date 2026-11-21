package lb.lau.yallanel3ab.ui.player;

import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import lb.lau.yallanel3ab.db.CatalogRepo;
import lb.lau.yallanel3ab.db.Database.Row;
import lb.lau.yallanel3ab.db.UserRepo;
import lb.lau.yallanel3ab.model.Option;
import lb.lau.yallanel3ab.model.Session;
import lb.lau.yallanel3ab.ui.DataTable;
import lb.lau.yallanel3ab.ui.Ui;

import java.time.LocalDate;

/** Personal details and the level in each sport (SPORT_PROFILE). */
public class ProfilePage {

    private final DataTable sports = new DataTable("Add the sports you play so games and tournaments can match your level.");

    public Node view() {
        int me = Session.userId();
        TextField name = new TextField(), email = new TextField(), phone = new TextField(), city = new TextField();
        DatePicker birth = new DatePicker();
        Ui.attempt(() -> {
            Row u = UserRepo.get(me);
            name.setText(u.getString("name"));
            email.setText(u.getString("email"));
            phone.setText(u.getString("phone"));
            city.setText(u.getString("city"));
            Object b = u.get("birthdate");
            birth.setValue(b instanceof java.sql.Date d ? d.toLocalDate() : (LocalDate) b);
        });
        GridPane form = Ui.form();
        Ui.addRow(form, "Full name", name);
        Ui.addRow(form, "E-mail", email);
        Ui.addRow(form, "Phone", phone);
        Ui.addRow(form, "Date of birth", birth);
        Ui.addRow(form, "City", city);
        Button save = Ui.button("Save details", "accent");
        save.setOnAction(e -> {
            if (Ui.attempt(() -> UserRepo.update(me, Ui.require(name, "Name"), Ui.require(email, "E-mail"),
                    Ui.require(phone, "Phone"), birth.getValue(), Ui.require(city, "City"))))
                Ui.info("Your details are saved.");
        });
        VBox left = new VBox(12, Ui.section("Personal details"), form, Ui.bar(save));
        left.setPrefWidth(420);

        ComboBox<Option> sport = new ComboBox<>();
        ComboBox<Option> level = new ComboBox<>();
        Ui.attempt(() -> { sport.getItems().setAll(CatalogRepo.sports()); level.getItems().setAll(CatalogRepo.levels()); });
        sport.setPromptText("Sport");
        level.setPromptText("Level");
        Button set = Ui.button("Add / change level", "accent");
        Button remove = Ui.button("Remove sport", "danger");
        set.setOnAction(e -> Ui.attempt(() -> {
            UserRepo.saveProfile(me, Ui.require(sport, "a sport").id(), Ui.require(level, "a level").id());
            refresh();
        }));
        remove.setOnAction(e -> {
            Row r = sports.selected();
            if (r == null) { Ui.info("Select a sport in the list first."); return; }
            if (Ui.confirm("Remove " + r.getString("Sport") + " from your profile?"))
                Ui.attempt(() -> { UserRepo.deleteProfile(r.getInt("_id")); refresh(); });
        });
        sports.getSelectionModel().selectedItemProperty().addListener((o, a, r) -> {
            if (r == null) return;
            sport.getItems().stream().filter(s -> s.id() == r.getInt("_sport")).findFirst().ifPresent(sport::setValue);
            level.getItems().stream().filter(l -> l.label().equals(r.getString("Level"))).findFirst().ifPresent(level::setValue);
        });
        VBox right = new VBox(12, Ui.section("My sports and levels"), sports, Ui.bar(sport, level, set), Ui.bar(remove));
        VBox.setVgrow(sports, Priority.ALWAYS);
        HBox.setHgrow(right, Priority.ALWAYS);

        refresh();
        HBox body = new HBox(32, left, right);
        VBox.setVgrow(body, Priority.ALWAYS);
        return Ui.page("My profile", "Your level per sport decides which games you can join and which tournaments you are told about.", body);
    }

    private void refresh() {
        Ui.attempt(() -> sports.setRows(UserRepo.profiles(Session.userId())));
    }
}
