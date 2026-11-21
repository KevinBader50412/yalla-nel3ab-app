package lb.lau.yallanel3ab.ui;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import lb.lau.yallanel3ab.db.Database;

import java.sql.SQLException;
import java.util.Optional;

/** Small helpers shared by every screen: dialogs, buttons, layout. */
public final class Ui {
    private Ui() {}

    @FunctionalInterface
    public interface DbAction { void run() throws SQLException; }

    /** Runs a database action and shows a readable message if a rule is broken. */
    public static boolean attempt(DbAction action) {
        try {
            action.run();
            return true;
        } catch (SQLException e) {
            error(Database.friendly(e));
            return false;
        } catch (RuntimeException e) {
            error(e.getMessage() == null ? e.toString() : e.getMessage());
            return false;
        }
    }

    public static void error(String message) {
        Alert a = new Alert(Alert.AlertType.WARNING, message, ButtonType.OK);
        a.setHeaderText("That didn't work");
        a.setTitle("Yalla Nel3ab");
        a.showAndWait();
    }

    public static void info(String message) {
        Alert a = new Alert(Alert.AlertType.INFORMATION, message, ButtonType.OK);
        a.setHeaderText(null);
        a.setTitle("Yalla Nel3ab");
        a.showAndWait();
    }

    public static boolean confirm(String question) {
        Alert a = new Alert(Alert.AlertType.CONFIRMATION, question, ButtonType.YES, ButtonType.NO);
        a.setHeaderText(null);
        a.setTitle("Yalla Nel3ab");
        return a.showAndWait().orElse(ButtonType.NO) == ButtonType.YES;
    }

    public static Optional<String> ask(String question, String initial) {
        TextInputDialog d = new TextInputDialog(initial);
        d.setHeaderText(null);
        d.setTitle("Yalla Nel3ab");
        d.setContentText(question);
        return d.showAndWait().map(String::trim).filter(s -> !s.isEmpty());
    }

    public static Button button(String text, String... styles) {
        Button b = new Button(text);
        b.getStyleClass().addAll(styles);
        return b;
    }

    public static Label title(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("page-title");
        return l;
    }

    public static Label subtitle(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("page-subtitle");
        l.setWrapText(true);
        return l;
    }

    public static Label section(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("section-title");
        return l;
    }

    public static Region spacer() {
        Region r = new Region();
        HBox.setHgrow(r, Priority.ALWAYS);
        return r;
    }

    public static HBox bar(Node... nodes) {
        HBox h = new HBox(8, nodes);
        h.setAlignment(Pos.CENTER_LEFT);
        return h;
    }

    /** Standard page: title, subtitle, then content that grows. */
    public static VBox page(String title, String subtitle, Node... content) {
        VBox v = new VBox(12);
        v.getChildren().addAll(title(title), subtitle(subtitle));
        v.getChildren().addAll(content);
        v.setPadding(new Insets(24, 28, 24, 28));
        for (Node n : content) if (n instanceof TableView<?> || n instanceof SplitPane || n instanceof TabPane) VBox.setVgrow(n, Priority.ALWAYS);
        return v;
    }

    /** A two-column form: label on the left, field on the right. */
    public static GridPane form() {
        GridPane g = new GridPane();
        g.setHgap(12);
        g.setVgap(10);
        ColumnConstraints c1 = new ColumnConstraints();
        c1.setMinWidth(150);
        ColumnConstraints c2 = new ColumnConstraints();
        c2.setHgrow(Priority.ALWAYS);
        c2.setFillWidth(true);
        g.getColumnConstraints().addAll(c1, c2);
        return g;
    }

    public static void addRow(GridPane form, String label, Node field) {
        int row = form.getRowCount();
        Label l = new Label(label);
        l.getStyleClass().add("form-label");
        form.add(l, 0, row);
        form.add(field, 1, row);
        if (field instanceof Control c) c.setMaxWidth(Double.MAX_VALUE);
    }

    /** A dialog holding a form, with OK / Cancel. Returns true on OK. */
    public static boolean formDialog(String title, GridPane form) {
        Dialog<ButtonType> d = new Dialog<>();
        d.setTitle(title);
        d.setHeaderText(title);
        form.setPadding(new Insets(10, 4, 4, 4));
        form.setPrefWidth(460);
        d.getDialogPane().setContent(form);
        d.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        return d.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK;
    }

    /** Shows a read-only table in a dialog. */
    public static void tableDialog(String title, String header, DataTable table) {
        Dialog<ButtonType> d = new Dialog<>();
        d.setTitle(title);
        d.setHeaderText(header);
        table.setPrefSize(720, 340);
        d.getDialogPane().setContent(table);
        d.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        d.showAndWait();
    }

    public static String require(TextInputControl field, String name) {
        String v = field.getText() == null ? "" : field.getText().trim();
        if (v.isEmpty()) throw new IllegalArgumentException(name + " is required.");
        return v;
    }

    public static <T> T require(ComboBox<T> box, String name) {
        T v = box.getValue();
        if (v == null) throw new IllegalArgumentException("Please choose " + name + ".");
        return v;
    }

    /** A card with a big number, used on the home screen. */
    public static VBox stat(String number, String caption) {
        Label n = new Label(number);
        n.getStyleClass().add("stat-number");
        Label c = new Label(caption);
        c.getStyleClass().add("stat-caption");
        VBox card = new VBox(2, n, c);
        card.getStyleClass().add("card");
        card.setPadding(new Insets(14, 18, 14, 18));
        HBox.setHgrow(card, Priority.ALWAYS);
        card.setMaxWidth(Double.MAX_VALUE);
        return card;
    }
}
