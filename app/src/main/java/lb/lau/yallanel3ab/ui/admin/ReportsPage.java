package lb.lau.yallanel3ab.ui.admin;

import javafx.collections.FXCollections;
import javafx.scene.Node;
import javafx.scene.control.ListView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import lb.lau.yallanel3ab.db.ReportRepo;
import lb.lau.yallanel3ab.ui.DataTable;
import lb.lau.yallanel3ab.ui.Ui;

/** Ready-made statistics on bookings, players, referees and tournaments. */
public class ReportsPage {

    public Node view() {
        ListView<String> list = new ListView<>(FXCollections.observableArrayList(ReportRepo.REPORTS.keySet()));
        list.setPrefWidth(300);
        list.setMinWidth(260);
        DataTable result = new DataTable("Choose a report on the left.");
        list.getSelectionModel().selectedItemProperty().addListener((o, a, title) -> {
            if (title != null) Ui.attempt(() -> result.setRows(ReportRepo.run(title)));
        });
        list.getSelectionModel().selectFirst();
        HBox.setHgrow(result, Priority.ALWAYS);
        HBox body = new HBox(16, list, result);
        VBox.setVgrow(body, Priority.ALWAYS);
        return Ui.page("Reports", "Each report is one SQL query with joins, grouping and aggregates.", body);
    }
}
