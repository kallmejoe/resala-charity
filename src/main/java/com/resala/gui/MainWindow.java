package com.resala.gui;

import com.resala.auth.Role;
import com.resala.auth.User;
import com.resala.gui.components.ModalOverlay;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Screen;
import javafx.stage.Stage;

import java.util.Map;
import java.util.prefs.Preferences;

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
    private final StackPane root;
    private ClientPortalView portal;
    private AdminView adminView;
    private boolean refreshing;
    private boolean darkTheme = false;
    /** Only the real app remembers the theme (see rememberTheme); tests and snapshots leave the user's settings alone. */
    private Preferences savedSettings;
    private Runnable themeSync;
    private Runnable switchToSignUp;

    public MainWindow(Stage stage, Controller controller) {
        this.stage = stage;
        this.controller = controller;
        this.ui = new Ui(stage, controller);

        StackPane overlay = new StackPane();
        overlay.getStyleClass().add("modal-overlay");
        overlay.setVisible(false);
        overlay.setManaged(false);
        // Pattern X-ray: a card on the right that explains which patterns the last action used.
        PatternXrayPanel xray = new PatternXrayPanel();
        StackPane.setAlignment(xray, Pos.TOP_RIGHT);
        StackPane.setMargin(xray, new Insets(76, 20, 20, 20));
        ui.setActionListener(xray::record);
        ui.setXrayToggle(xray::toggle);

        this.root = new StackPane(screen, xray, overlay);
        this.root.getStyleClass().add("root");

        double width = 1280;
        double height = 720;
        try {
            Rectangle2D bounds = Screen.getPrimary().getVisualBounds();
            if (bounds != null && bounds.getWidth() > 0 && bounds.getHeight() > 0) {
                width = Math.min(1360, Math.max(960, Math.round(bounds.getWidth() * 0.86)));
                height = Math.round(width * 9.0 / 16.0);
                if (height > bounds.getHeight() * 0.88) {
                    height = Math.max(600, Math.round(bounds.getHeight() * 0.88));
                    width = Math.min(bounds.getWidth() * 0.92, Math.round(height * 16.0 / 9.0));
                }
            }
        } catch (Exception ignored) {}

        Scene scene = new Scene(root, width, height);
        scene.getProperties().put(ModalOverlay.OVERLAY_PROPERTY, overlay);
        scene.getStylesheets().add(MainWindow.class.getResource("/styles.css").toExternalForm());
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.X, KeyCombination.SHORTCUT_DOWN, KeyCombination.SHIFT_DOWN),
            xray::toggle);
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.N, KeyCombination.SHORTCUT_DOWN), () -> {
            if (adminView != null) {
                adminView.newRecord();
            }
        });
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.F, KeyCombination.SHORTCUT_DOWN), () -> {
            if (adminView != null) {
                adminView.focusSearch();
            }
        });
        // Ctrl+Z: undo the newest command (admins only; the user portal has no undo).
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.Z, KeyCombination.SHORTCUT_DOWN), () -> {
            if (adminView != null) {
                adminView.undoLastAction();
            }
        });
        stage.setScene(scene);
        stage.setMinWidth(960);
        stage.setMinHeight(600);
        stage.centerOnScreen();
        stage.setTitle("Resala Charity System");
    }

    public boolean isDarkTheme() {
        return darkTheme;
    }

    /** Starts in the theme the user picked last time, and saves every change from now on. */
    public void rememberTheme() {
        savedSettings = Preferences.userNodeForPackage(MainWindow.class);
        if (savedSettings.getBoolean("darkTheme", false) != darkTheme) {
            toggleTheme();
        }
    }

    public void toggleTheme() {
        darkTheme = !darkTheme;
        if (savedSettings != null) {
            savedSettings.putBoolean("darkTheme", darkTheme);
        }
        if (darkTheme) {
            if (!root.getStyleClass().contains("dark-theme")) {
                root.getStyleClass().add("dark-theme");
            }
        } else {
            root.getStyleClass().remove("dark-theme");
        }
        if (themeSync != null) {
            themeSync.run();
        }
    }

    public void showLogin() {
        currentUser = null;
        portal = null;
        adminView = null;
        switchToSignUp = null;
        screen.getChildren().setAll(loginScreen());
        stage.setTitle("Resala Charity System");
    }

    public void showFor(Role role) {
        if (role == Role.ADMIN) {
            portal = null;
            adminView = new AdminView(ui, currentUser, this::logout, this::isDarkTheme, this::toggleTheme);
            themeSync = adminView::syncTheme;
            screen.getChildren().setAll(adminView.getRoot());
            stage.setTitle("Resala Charity System - Admin");
        } else {
            adminView = null;
            portal = new ClientPortalView(ui, currentUser, this::logout, this::isDarkTheme, this::toggleTheme);
            themeSync = portal::syncTheme;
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

    /** For GuiSnapshots (same package): run an action the way a button would. */
    Ui ui() {
        return ui;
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

    void showSignUpTab() {
        if (switchToSignUp != null) {
            switchToSignUp.run();
        }
    }

    /** Logs in through the controller (used by the login button and by the GUI smoke test). */
    public boolean login(String username, String password) {
        User user = ui.askQuietly("login", "username", username, "password", password);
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
        Button themeBtn = Ui.iconThemeToggleButton(this::isDarkTheme, this::toggleTheme);
        themeSync = () -> Ui.syncIconThemeButton(themeBtn, darkTheme);

        Region topSpacer = new Region();
        HBox.setHgrow(topSpacer, Priority.ALWAYS);
        HBox topBar = new HBox(topSpacer, themeBtn);
        topBar.getStyleClass().add("auth-topbar");
        topBar.setAlignment(Pos.CENTER_RIGHT);

        Label title = new Label("Resala");
        title.getStyleClass().add("auth-brand-title");
        Label subtitle = new Label("Sign in to your account");
        subtitle.getStyleClass().add("auth-brand-subtitle");
        VBox brandBlock = new VBox(4, title, subtitle);

        Button signInTab = new Button("Sign In");
        signInTab.getStyleClass().addAll("auth-tab", "active");
        signInTab.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(signInTab, Priority.ALWAYS);

        Button signUpTab = new Button("Create Account");
        signUpTab.getStyleClass().add("auth-tab");
        signUpTab.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(signUpTab, Priority.ALWAYS);

        HBox tabs = new HBox(4, signInTab, signUpTab);
        tabs.getStyleClass().add("auth-tabs");

        Label errorBanner = new Label();
        errorBanner.getStyleClass().addAll("auth-banner", "auth-banner-error");
        errorBanner.setWrapText(true);
        errorBanner.setMaxWidth(Double.MAX_VALUE);
        errorBanner.setVisible(false);
        errorBanner.setManaged(false);

        // ---- Sign In pane
        TextField signInUser = new TextField();
        signInUser.setPromptText("Enter your username");
        signInUser.getStyleClass().add("input");

        PasswordField signInPass = new PasswordField();
        signInPass.setPromptText("Enter your password");
        signInPass.getStyleClass().add("input");

        Button signInSubmit = new Button("Sign In");
        signInSubmit.getStyleClass().addAll("btn", "btn-primary", "auth-submit-btn");
        signInSubmit.setMaxWidth(Double.MAX_VALUE);

        Label hint = new Label("Demo accounts: admin / admin · user / user");
        hint.getStyleClass().add("auth-hint-text");
        hint.setWrapText(true);
        VBox hintBox = new VBox(hint);
        hintBox.getStyleClass().add("auth-hint-box");

        VBox signInPane = new VBox(12,
            labeledField("Username", signInUser),
            labeledField("Password", signInPass),
            signInSubmit,
            hintBox);

        Runnable submitSignIn = () -> {
            String u = signInUser.getText();
            String p = signInPass.getText();
            if (u == null || u.isBlank() || p == null || p.isEmpty()) {
                showAuthError(errorBanner, "Please enter both your username and password.");
                return;
            }
            clearAuthError(errorBanner);
            if (!login(u.trim(), p)) {
                showAuthError(errorBanner, ui.lastError() == null ? "Sign in failed. Check your username and password." : ui.lastError());
            }
        };
        signInSubmit.setOnAction(e -> submitSignIn.run());
        signInUser.setOnAction(e -> signInPass.requestFocus());
        signInPass.setOnAction(e -> submitSignIn.run());

        // ---- Create Account (Sign Up) pane
        TextField signUpUser = new TextField();
        signUpUser.setPromptText("Choose a username");
        signUpUser.getStyleClass().add("input");

        TextField signUpEmail = new TextField();
        signUpEmail.setPromptText("you@example.com");
        signUpEmail.getStyleClass().add("input");

        PasswordField signUpPass = new PasswordField();
        signUpPass.setPromptText("Create a password");
        signUpPass.getStyleClass().add("input");

        PasswordField signUpConfirm = new PasswordField();
        signUpConfirm.setPromptText("Re-enter your password");
        signUpConfirm.getStyleClass().add("input");

        Button signUpSubmit = new Button("Create Account");
        signUpSubmit.getStyleClass().addAll("btn", "btn-primary", "auth-submit-btn");
        signUpSubmit.setMaxWidth(Double.MAX_VALUE);

        VBox signUpPane = new VBox(12,
            labeledField("Username", signUpUser),
            labeledField("Email", signUpEmail),
            labeledField("Password", signUpPass),
            labeledField("Confirm Password", signUpConfirm),
            signUpSubmit);
        signUpPane.setVisible(false);
        signUpPane.setManaged(false);

        Runnable submitSignUp = () -> {
            String u = signUpUser.getText() == null ? "" : signUpUser.getText().trim();
            String em = signUpEmail.getText() == null ? "" : signUpEmail.getText().trim();
            String p = signUpPass.getText() == null ? "" : signUpPass.getText();
            String c = signUpConfirm.getText() == null ? "" : signUpConfirm.getText();
            if (u.isEmpty()) {
                showAuthError(errorBanner, "Username is required.");
                return;
            }
            if (em.isEmpty() || !em.contains("@") || em.startsWith("@") || em.endsWith("@")) {
                showAuthError(errorBanner, "Please enter a valid email address (e.g. you@example.com).");
                return;
            }
            if (p.isBlank()) {
                showAuthError(errorBanner, "Password is required.");
                return;
            }
            if (!p.equals(c)) {
                showAuthError(errorBanner, "Passwords do not match.");
                return;
            }
            clearAuthError(errorBanner);
            User created = ui.askQuietly("register", "username", u, "email", em, "password", p);
            if (created == null) {
                showAuthError(errorBanner, ui.lastError() == null ? "Could not create account. Try a different username or email." : ui.lastError());
                return;
            }
            login(u, p);
        };
        signUpSubmit.setOnAction(e -> submitSignUp.run());
        signUpUser.setOnAction(e -> signUpEmail.requestFocus());
        signUpEmail.setOnAction(e -> signUpPass.requestFocus());
        signUpPass.setOnAction(e -> signUpConfirm.requestFocus());
        signUpConfirm.setOnAction(e -> submitSignUp.run());

        // ---- Tab switching
        signInTab.setOnAction(e -> {
            if (!signInTab.getStyleClass().contains("active")) {
                signInTab.getStyleClass().add("active");
            }
            signUpTab.getStyleClass().remove("active");
            subtitle.setText("Sign in to your account");
            clearAuthError(errorBanner);
            signInPane.setVisible(true);
            signInPane.setManaged(true);
            signUpPane.setVisible(false);
            signUpPane.setManaged(false);
            signInUser.requestFocus();
        });

        switchToSignUp = () -> {
            if (!signUpTab.getStyleClass().contains("active")) {
                signUpTab.getStyleClass().add("active");
            }
            signInTab.getStyleClass().remove("active");
            subtitle.setText("Create a new member account");
            clearAuthError(errorBanner);
            signUpPane.setVisible(true);
            signUpPane.setManaged(true);
            signInPane.setVisible(false);
            signInPane.setManaged(false);
            signUpUser.requestFocus();
        };
        signUpTab.setOnAction(e -> switchToSignUp.run());

        VBox card = new VBox(16, brandBlock, tabs, errorBanner, signInPane, signUpPane);
        card.getStyleClass().add("auth-card");
        card.setPadding(new Insets(30, 34, 30, 34));
        card.setMaxWidth(410);
        card.setMinWidth(380);
        card.setMaxHeight(Region.USE_PREF_SIZE);

        StackPane center = new StackPane(card);
        StackPane.setAlignment(card, Pos.CENTER);

        BorderPane screenPane = new BorderPane();
        screenPane.getStyleClass().add("auth-screen");
        screenPane.setTop(topBar);
        screenPane.setCenter(center);
        Platform.runLater(signInUser::requestFocus);
        return screenPane;
    }

    private static VBox labeledField(String labelText, Region field) {
        Label label = new Label(labelText);
        label.getStyleClass().add("form-label");
        VBox box = new VBox(5, label, field);
        field.setMaxWidth(Double.MAX_VALUE);
        return box;
    }

    private static void showAuthError(Label banner, String message) {
        banner.setText(message);
        banner.setVisible(true);
        banner.setManaged(true);
    }

    private static void clearAuthError(Label banner) {
        banner.setText("");
        banner.setVisible(false);
        banner.setManaged(false);
    }
}
