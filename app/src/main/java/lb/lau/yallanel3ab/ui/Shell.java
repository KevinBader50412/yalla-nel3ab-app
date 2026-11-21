package lb.lau.yallanel3ab.ui;

import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import lb.lau.yallanel3ab.App;
import lb.lau.yallanel3ab.model.Session;
import lb.lau.yallanel3ab.ui.admin.*;
import lb.lau.yallanel3ab.ui.player.*;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

/** Main window: navigation on the left, the current page on the right. */
public class Shell extends BorderPane {

    private final Map<String, Supplier<Node>> pages = new LinkedHashMap<>();
    private final Map<String, Button> navButtons = new LinkedHashMap<>();

    public Shell(App app, boolean admin) {
        if (admin) {
            pages.put("Venues & fields", () -> new VenuesPage().view());
            pages.put("Referees", () -> new RefereesPage().view());
            pages.put("Tournaments", () -> new TournamentAdminPage().view());
            pages.put("Reports", () -> new ReportsPage().view());
            pages.put("SQL console", () -> new SqlConsolePage().view());
        } else {
            pages.put("Home", () -> new HomePage(this).view());
            pages.put("Find a game", () -> new FindGamePage().view());
            pages.put("Book a game", () -> new BookGamePage(this).view());
            pages.put("My games", () -> new MyGamesPage().view());
            pages.put("Teams", () -> new TeamsPage().view());
            pages.put("Tournaments", () -> new TournamentsPage().view());
            pages.put("My profile", () -> new ProfilePage().view());
        }

        Label logo = new Label("Yalla Nel3ab");
        logo.getStyleClass().add("logo");
        Label who = new Label(admin ? "Venue administration" : Session.user().label());
        who.getStyleClass().add("nav-user");
        who.setWrapText(true);

        VBox nav = new VBox(4, logo, who);
        nav.getStyleClass().add("sidebar");
        nav.setPadding(new Insets(22, 14, 18, 14));
        nav.setPrefWidth(210);
        nav.setMinWidth(210);
        Region gap = new Region();
        gap.setMinHeight(14);
        nav.getChildren().add(gap);
        for (String name : pages.keySet()) {
            Button b = new Button(name);
            b.getStyleClass().add("nav-button");
            b.setMaxWidth(Double.MAX_VALUE);
            b.setOnAction(e -> go(name));
            navButtons.put(name, b);
            nav.getChildren().add(b);
        }
        Region push = new Region();
        VBox.setVgrow(push, Priority.ALWAYS);
        Button signOut = new Button("Sign out");
        signOut.getStyleClass().addAll("nav-button", "nav-signout");
        signOut.setMaxWidth(Double.MAX_VALUE);
        signOut.setOnAction(e -> app.showLogin());
        nav.getChildren().addAll(push, signOut);

        setLeft(nav);
        go(pages.keySet().iterator().next());
    }

    /** Opens a page; pages are rebuilt each time so they always show fresh data. */
    public void go(String name) {
        navButtons.forEach((n, b) -> b.getStyleClass().remove("nav-active"));
        navButtons.get(name).getStyleClass().add("nav-active");
        Node page = pages.get(name).get();
        if (page instanceof Region r && !(page instanceof ScrollPane)) r.getStyleClass().add("content");
        setCenter(page);
    }
}
