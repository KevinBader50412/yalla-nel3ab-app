package lb.lau.yallanel3ab.ui;

import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.FXCollections;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import lb.lau.yallanel3ab.db.Database.Row;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * A table that shows any query result. Columns come from the column labels
 * of the SQL; labels starting with "_" (ids) are kept in the row but hidden.
 */
public class DataTable extends TableView<Row> {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("EEE d MMM HH:mm", Locale.ENGLISH);
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);
    private static final Set<String> BADGE_COLUMNS = Set.of("Status", "Payment", "Direction", "Role", "My role");

    private List<String> columnsShown = List.of();

    public DataTable(String emptyText) {
        setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        setPlaceholder(new Label(emptyText));
        getStyleClass().add("data-table");
    }

    public void setRows(List<Row> rows) {
        List<String> labels = rows.isEmpty() ? columnsShown
                : rows.get(0).keySet().stream().filter(k -> !k.startsWith("_")).toList();
        if (!labels.equals(columnsShown)) {
            getColumns().clear();
            for (String label : labels) getColumns().add(column(label));
            columnsShown = labels;
        }
        setItems(FXCollections.observableArrayList(rows));
        sizeColumns(rows);
    }

    /** Gives each column a width that matches its longest value (first 60 rows). */
    private void sizeColumns(List<Row> rows) {
        for (TableColumn<Row, ?> col : getColumns()) {
            int chars = col.getText().length() + 2;
            boolean neverCut = false;   // dates, times and numbers are compared, so they never get an ellipsis
            for (int i = 0; i < Math.min(rows.size(), 60); i++) {
                Object v = rows.get(i).get(col.getText());
                if (v == null) continue;
                chars = Math.max(chars, format(v).length());
                if (v instanceof Number || v instanceof java.time.temporal.Temporal || v instanceof java.util.Date
                        || col.getText().equals("Players")) neverCut = true;
            }
            col.setMinWidth((neverCut ? chars : Math.min(chars, 17)) * 7.2 + 18);
        }
    }

    public Row selected() {
        return getSelectionModel().getSelectedItem();
    }

    private TableColumn<Row, Object> column(String label) {
        TableColumn<Row, Object> col = new TableColumn<>(label);
        col.setCellValueFactory(cd -> new SimpleObjectProperty<>(cd.getValue().get(label)));
        boolean badge = BADGE_COLUMNS.contains(label);
        col.setCellFactory(c -> new TableCell<>() {
            @Override protected void updateItem(Object value, boolean empty) {
                super.updateItem(value, empty);
                setGraphic(null);
                setText(null);
                if (empty || value == null) { setTooltip(null); return; }
                String text = format(value);
                if (badge) {
                    Label l = new Label(text);
                    l.getStyleClass().addAll("badge", "badge-" + text.toLowerCase().split("[ ,(]")[0]);
                    setGraphic(l);
                } else {
                    setText(text);
                    // the full value stays readable when the column is too narrow
                    setTooltip(text.length() > 14 ? new javafx.scene.control.Tooltip(text) : null);
                }
            }
        });
        return col;
    }

    /** Readable text for dates, money and yes/no values. */
    public static String format(Object v) {
        if (v instanceof byte[] bytes) return new String(bytes, java.nio.charset.StandardCharsets.UTF_8);
        if (v instanceof Timestamp ts) v = ts.toLocalDateTime();
        if (v instanceof java.sql.Date d) v = d.toLocalDate();
        if (v instanceof LocalDateTime t) return t.format(DATE_TIME);
        if (v instanceof LocalDate d) return d.format(DATE);
        if (v instanceof BigDecimal b) return b.stripTrailingZeros().toPlainString();
        if (v instanceof Boolean b) return b ? "Yes" : "No";
        return v.toString();
    }
}
