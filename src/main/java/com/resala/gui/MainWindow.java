package com.resala.gui;

import com.resala.auth.Role;
import com.resala.auth.User;
import com.resala.gui.components.ModalOverlay;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.util.Map;

/**
 * MVC view (Head First's DJ View): the one window of the app. It sends every user action to its
 * Controller (Strategy) and is a ModelObserver, so the model tells it to refresh after each change.
 * After login it shows the ClientPortalView (USER) or the AdminView (ADMIN).
 */
public class MainWindow implements ModelObserver {

    private User currentUser;
    private final Controller controller;
    private final Stage stage;
    private final Ui ui;
    private final StackPane screen = new StackPane();
    private ClientPortalView portal;
    private AdminView adminView;
    private boolean refreshing;

    public MainWindow(Stage stage, Controller controller) {
        this.stage = stage;
        this.controller = controller;
        this.ui = new Ui(stage, controller);

        StackPane overlay = new StackPane();
        overlay.getStyleClass().add("modal-overlay");
        overlay.setVisible(false);
        overlay.setManaged(false);
        StackPane root = new StackPane(screen, overlay);
        root.getStyleClass().add("root");

        Scene scene = new Scene(root, 1280, 800);
        scene.getProperties().put(ModalOverlay.OVERLAY_PROPERTY, overlay);
        scene.getStylesheets().add(MainWindow.class.getResource("/styles.css").toExternalForm());
        stage.setScene(scene);
        stage.setTitle("Resala Charity System");
    }

    public void showLogin() {
        currentUser = null;
        portal = null;
        adminView = null;
        screen.getChildren().setAll(loginScreen());
        stage.setTitle("Resala Charity System");
    }

    public void showFor(Role role) {
        if (role == Role.ADMIN) {
            portal = null;
            adminView = new AdminView(ui, currentUser, this::logout);
            screen.getChildren().setAll(adminView.getRoot());
            stage.setTitle("Resala Charity System - Admin");
        } else {
            adminView = null;
            portal = new ClientPortalView(ui, currentUser, this::logout);
            screen.getChildren().setAll(portal.getRoot());
            stage.setTitle("Resala Charity System - My portal");
        }
    }

    @Override
    public void modelChanged() {
        if (refreshing) {
            return;
        }
        refreshing = true;
        try {
            if (adminView != null) {
                adminView.refresh();
            } else if (portal != null) {
                portal.refresh();
            }
        } finally {
            refreshing = false;
        }
    }

    public User getCurrentUser() {
        return currentUser;
    }

    public Stage getStage() {
        return stage;
    }

    // package-private: used by the GUI snapshot tool in src/test
    AdminView adminView() {
        return adminView;
    }

    ClientPortalView portal() {
        return portal;
    }

    /** Logs in through the controller (used by the login button and by the GUI smoke test). */
    public boolean login(String username, String password) {
        User user = ui.ask("login", "username", username, "password", password);
        if (user == null) {
            return false;
        }
        currentUser = user;
        showFor(user.getRole());
        ui.ok("Welcome, " + user.getUsername() + "!");
        return true;
    }

    private void logout() {
        controller.handle("logout", Map.of());
        showLogin();
    }

    private Region loginScreen() {
        Label title = new Label("Resala");
        title.getStyleClass().add("auth-brand-title");
        Label subtitle = new Label("Charity management system");
        subtitle.getStyleClass().add("auth-brand-subtitle");

        TextField username = new TextField();
        username.setPromptText("Username");
        username.getStyleClass().add("input");
        PasswordField password = new PasswordField();
        password.setPromptText("Password");
        password.getStyleClass().add("input");

        Button login = new Button("Log in");
        login.getStyleClass().addAll("btn", "btn-primary", "auth-submit-btn");
        login.setMaxWidth(Double.MAX_VALUE);
        login.setDefaultButton(true);
        login.setOnAction(e -> login(username.getText(), password.getText()));

        Button register = new Button("Create an account");
        register.getStyleClass().addAll("btn", "btn-ghost");
        register.setMaxWidth(Double.MAX_VALUE);
        register.setOnAction(e -> {
            if (username.getText().isBlank() || password.getText().isBlank()) {
                ui.info("Type a username and a password, then press Create an account.");
            } else if (ui.ask("register", "username", username.getText(), "password", password.getText()) != null) {
                login(username.getText(), password.getText());
            }
        });

        Label hint = new Label("Demo accounts:  admin / admin   and   user / user");
        hint.getStyleClass().add("auth-hint-text");
        VBox hintBox = new VBox(hint);
        hintBox.getStyleClass().add("auth-hint-box");

        VBox card = new VBox(12, title, subtitle, username, password, login, register, hintBox);
        card.getStyleClass().add("auth-card");
        card.setPadding(new Insets(32));
        card.setMaxWidth(380);
        card.setMaxHeight(Region.USE_PREF_SIZE);

        StackPane screenPane = new StackPane(card);
        screenPane.getStyleClass().add("auth-screen");
        StackPane.setAlignment(card, Pos.CENTER);
        VBox.setVgrow(screenPane, Priority.ALWAYS);
        Platform.runLater(username::requestFocus);
        return screenPane;
    }
}
