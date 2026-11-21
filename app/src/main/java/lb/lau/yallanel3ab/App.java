package lb.lau.yallanel3ab;

import atlantafx.base.theme.PrimerLight;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Stage;
import lb.lau.yallanel3ab.db.Database;
import lb.lau.yallanel3ab.db.UserRepo;
import lb.lau.yallanel3ab.model.Option;
import lb.lau.yallanel3ab.model.Session;
import lb.lau.yallanel3ab.ui.Shell;
import lb.lau.yallanel3ab.ui.Ui;

import java.sql.SQLException;
import java.time.LocalDate;

/** Entry point: the sign-in screen, then the main window for a player or the admin. */
public class App extends Application {

    private Stage stage;

    public static void main(String[] args) { launch(args); }

    @Override
    public void start(Stage stage) {
        this.stage = stage;
        Application.setUserAgentStylesheet(new PrimerLight().getUserAgentStylesheet());
        // Brand typefaces (SIL Open Font License), bundled so the app looks the same on every computer
        for (String f : new String[]{"Inter-Regular", "Inter-SemiBold", "SpaceGrotesk-Medium", "SpaceGrotesk-Bold"}) {
            javafx.scene.text.Font.loadFont(App.class.getResourceAsStream("/fonts/" + f + ".ttf"), 13);
        }
        stage.setTitle("Yalla Nel3ab");
        stage.setMinWidth(1100);
        stage.setMinHeight(700);
        showLogin();
        stage.show();
    }

    private void setRoot(Region root) {
        if (stage.getScene() == null) {
            Scene scene = new Scene(root, 1280, 800);
            scene.getStylesheets().add(App.class.getResource("/styles.css").toExternalForm());
            stage.setScene(scene);
        } else {
            stage.getScene().setRoot(root);
        }
    }

    // ---- sign in ------------------------------------------------------------
    public void showLogin() {
        Session.signOut();
        Label logo = new Label("Yalla Nel3ab");
        logo.getStyleClass().add("logo-big");
        Label tag = new Label("Your game is missing players. Not anymore.");
        tag.getStyleClass().add("page-subtitle");

        ComboBox<Option> users = new ComboBox<>();
        users.setPromptText("Choose your account");
        users.setMaxWidth(Double.MAX_VALUE);
        Label status = new Label();
        status.getStyleClass().add("text-danger");
        status.setWrapText(true);
        try {
            users.getItems().setAll(UserRepo.allUsers());
        } catch (SQLException e) {
            status.setText(Database.friendly(e));
        }

        Button signIn = Ui.button("Sign in", "accent");
        signIn.setDefaultButton(true);
        signIn.setMaxWidth(Double.MAX_VALUE);
        signIn.setOnAction(e -> {
            if (users.getValue() == null) { status.setText("Choose an account first."); return; }
            Option u = users.getValue();
            Session.signIn(new Option(u.id(), u.label().split("  -  ")[0]));
            setRoot(new Shell(this, false));
        });

        Hyperlink create = new Hyperlink("New here? Create an account");
        create.setOnAction(e -> createAccount(users));
        Hyperlink admin = new Hyperlink("Venue administration");
        admin.setOnAction(e -> setRoot(new Shell(this, true)));

        VBox card = new VBox(14, logo, tag, new Separator(), new Label("Sign in as"), users, signIn, status,
                new HBox(12, create, admin));
        card.getStyleClass().add("login-card");
        card.setPadding(new Insets(36));
        card.setMaxWidth(440);
        card.setMaxHeight(Region.USE_PREF_SIZE);

        StackPane root = new StackPane(card);
        root.getStyleClass().add("login-root");
        StackPane.setAlignment(card, Pos.CENTER);
        setRoot(root);
    }

    private void createAccount(ComboBox<Option> users) {
        TextField name = new TextField();
        TextField email = new TextField();
        TextField phone = new TextField("+961 ");
        DatePicker birth = new DatePicker(LocalDate.of(2004, 1, 1));
        TextField city = new TextField();
        GridPane form = Ui.form();
        Ui.addRow(form, "Full name", name);
        Ui.addRow(form, "E-mail", email);
        Ui.addRow(form, "Phone", phone);
        Ui.addRow(form, "Date of birth", birth);
        Ui.addRow(form, "City", city);
        while (Ui.formDialog("Create an account", form)) {
            boolean ok = Ui.attempt(() -> {
                int id = UserRepo.create(Ui.require(name, "Name"), Ui.require(email, "E-mail"),
                        Ui.require(phone, "Phone"), birth.getValue(), Ui.require(city, "City"));
                users.getItems().setAll(UserRepo.allUsers());
                users.getItems().stream().filter(o -> o.id() == id).findFirst().ifPresent(users::setValue);
            });
            if (ok) {
                Ui.info("Welcome! Sign in, then add your sports and levels under My profile.");
                return;
            }
        }
    }

    @Override
    public void stop() {
        Database.close();
    }
}
