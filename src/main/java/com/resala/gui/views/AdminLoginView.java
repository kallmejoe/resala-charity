package com.resala.gui.views;

import com.resala.auth.AuthException;
import com.resala.auth.AuthService;
import com.resala.auth.Role;
import com.resala.auth.User;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.function.Consumer;

public class AdminLoginView extends BorderPane {

    private final AuthService authService;
    private final Consumer<User> onAdminAuthenticated;
    private final Consumer<Boolean> onThemeChanged;

    private boolean darkTheme;
    private Button themeBtn;

    private Label bannerLabel;
    private TextField loginUsernameField;
    private PasswordField loginPasswordField;

    public AdminLoginView(AuthService authService,
                          boolean darkTheme,
                          Consumer<User> onAdminAuthenticated,
                          Consumer<Boolean> onThemeChanged) {
        this.authService = authService;
        this.darkTheme = darkTheme;
        this.onAdminAuthenticated = onAdminAuthenticated;
        this.onThemeChanged = onThemeChanged;

        getStyleClass().addAll("root", "auth-screen");
        if (darkTheme) {
            getStyleClass().add("dark-theme");
        }

        setTop(buildTopBar());
        setCenter(buildCenterContent());

        Platform.runLater(() -> loginUsernameField.requestFocus());
    }

    private HBox buildTopBar() {
        HBox topBar = new HBox();
        topBar.getStyleClass().add("auth-topbar");
        topBar.setAlignment(Pos.CENTER_RIGHT);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        themeBtn = new Button(darkTheme ? "Light Theme" : "Dark Theme");
        themeBtn.getStyleClass().addAll("btn", "btn-ghost");
        themeBtn.setOnAction(e -> toggleTheme());

        topBar.getChildren().addAll(spacer, themeBtn);
        return topBar;
    }

    private Node buildCenterContent() {
        VBox card = new VBox(18);
        card.getStyleClass().add("auth-card");
        card.setMaxWidth(420);
        card.setMinWidth(380);
        card.setPrefWidth(410);

        VBox header = buildHeader();

        bannerLabel = new Label();
        bannerLabel.setWrapText(true);
        bannerLabel.setMaxWidth(Double.MAX_VALUE);
        bannerLabel.setVisible(false);
        bannerLabel.setManaged(false);

        VBox signInForm = buildSignInForm();

        card.getChildren().addAll(header, bannerLabel, signInForm);

        VBox wrapper = new VBox(card);
        wrapper.setAlignment(Pos.CENTER);
        wrapper.setPadding(new Insets(16, 24, 48, 24));

        ScrollPane scroll = new ScrollPane(wrapper);
        scroll.getStyleClass().add("modal-scroll");
        scroll.setFitToWidth(true);
        scroll.setFitToHeight(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        return scroll;
    }

    private VBox buildHeader() {
        HBox brandRow = new HBox(10);
        brandRow.setAlignment(Pos.CENTER_LEFT);

        try {
            var iconStream = getClass().getResourceAsStream("/app-icon-64.png");
            if (iconStream != null) {
                ImageView iconView = new ImageView(new Image(iconStream));
                iconView.setFitWidth(28);
                iconView.setFitHeight(28);
                iconView.setPreserveRatio(true);
                brandRow.getChildren().add(iconView);
            }
        } catch (Exception ignored) {}

        Label title = new Label("Resala Charity");
        title.getStyleClass().add("auth-brand-title");

        Label badge = new Label("ADMIN PORTAL");
        badge.getStyleClass().addAll("role-badge", "role-badge-admin");

        brandRow.getChildren().addAll(title, badge);

        Label subtitle = new Label("Sign in with an administrator account to manage operations and users.");
        subtitle.getStyleClass().add("auth-brand-subtitle");
        subtitle.setWrapText(true);

        return new VBox(6, brandRow, subtitle);
    }

    private VBox buildSignInForm() {
        loginUsernameField = new TextField();
        loginUsernameField.getStyleClass().add("input");
        loginUsernameField.setPromptText("Enter admin username");

        loginPasswordField = new PasswordField();
        loginPasswordField.getStyleClass().add("input");
        loginPasswordField.setPromptText("Enter password");

        loginUsernameField.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ENTER) handleSignIn();
        });
        loginPasswordField.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ENTER) handleSignIn();
        });

        Button submitBtn = new Button("Sign In to Admin Portal");
        submitBtn.getStyleClass().addAll("btn", "btn-primary", "auth-submit-btn");
        submitBtn.setMaxWidth(Double.MAX_VALUE);
        submitBtn.setOnAction(e -> handleSignIn());

        VBox hintBox = new VBox(2);
        hintBox.getStyleClass().add("auth-hint-box");
        Label hintText = new Label("Demo admin credentials:  admin / admin");
        hintText.getStyleClass().add("auth-hint-text");
        hintBox.getChildren().add(hintText);

        return new VBox(14,
            fieldBlock("Username", loginUsernameField),
            fieldBlock("Password", loginPasswordField),
            submitBtn,
            hintBox
        );
    }

    private static VBox fieldBlock(String labelText, Node control) {
        Label label = new Label(labelText);
        label.getStyleClass().add("form-label");
        return new VBox(5, label, control);
    }

    private void handleSignIn() {
        clearBanner();
        String username = loginUsernameField.getText();
        String password = loginPasswordField.getText();

        if (username == null || username.isBlank() || password == null || password.isEmpty()) {
            showError("Please enter both your username and password.");
            return;
        }

        try {
            User user = authService.login(username, password);
            if (user.getRole() != Role.ADMIN) {
                authService.logout();
                showError("Admin privileges required. Standard USER accounts should sign in via the User Portal.");
                return;
            }
            onAdminAuthenticated.accept(user);
        } catch (AuthException ex) {
            showError(ex.getMessage());
            loginPasswordField.clear();
            loginPasswordField.requestFocus();
        } catch (Exception ex) {
            showError("Sign-in failed: " + ex.getMessage());
        }
    }

    private void toggleTheme() {
        darkTheme = !darkTheme;
        if (darkTheme) {
            if (!getStyleClass().contains("dark-theme")) {
                getStyleClass().add("dark-theme");
            }
            themeBtn.setText("Light Theme");
        } else {
            getStyleClass().remove("dark-theme");
            themeBtn.setText("Dark Theme");
        }
        if (onThemeChanged != null) {
            onThemeChanged.accept(darkTheme);
        }
    }

    private void showError(String message) {
        bannerLabel.setText(message);
        bannerLabel.getStyleClass().setAll("auth-banner", "auth-banner-error");
        bannerLabel.setVisible(true);
        bannerLabel.setManaged(true);
    }

    private void clearBanner() {
        bannerLabel.setText("");
        bannerLabel.setVisible(false);
        bannerLabel.setManaged(false);
    }
}
