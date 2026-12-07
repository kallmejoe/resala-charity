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

public class UserLoginView extends BorderPane {

    private final AuthService authService;
    private final Consumer<User> onAuthenticated;
    private final Consumer<Boolean> onThemeChanged;

    private boolean darkTheme;
    private Button themeBtn;

    private Button signInTabBtn;
    private Button registerTabBtn;
    private VBox signInForm;
    private VBox registerForm;
    private Label bannerLabel;

    private TextField loginUsernameField;
    private PasswordField loginPasswordField;

    private TextField regUsernameField;
    private TextField regEmailField;
    private PasswordField regPasswordField;
    private PasswordField regConfirmField;

    public UserLoginView(AuthService authService,
                         boolean darkTheme,
                         Consumer<User> onAuthenticated,
                         Consumer<Boolean> onThemeChanged) {
        this.authService = authService;
        this.darkTheme = darkTheme;
        this.onAuthenticated = onAuthenticated;
        this.onThemeChanged = onThemeChanged;

        getStyleClass().addAll("root", "auth-screen");
        if (darkTheme) {
            getStyleClass().add("dark-theme");
        }

        setTop(buildTopBar());
        setCenter(buildCenterContent());

        switchMode(true);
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
        HBox tabs = buildModeTabs();

        bannerLabel = new Label();
        bannerLabel.setWrapText(true);
        bannerLabel.setMaxWidth(Double.MAX_VALUE);
        bannerLabel.setVisible(false);
        bannerLabel.setManaged(false);

        signInForm = buildSignInForm();
        registerForm = buildRegisterForm();

        card.getChildren().addAll(header, tabs, bannerLabel, signInForm, registerForm);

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

        Label badge = new Label("USER PORTAL");
        badge.getStyleClass().addAll("role-badge", "role-badge-user");

        brandRow.getChildren().addAll(title, badge);

        Label subtitle = new Label("Sign in to volunteer, make a donation, or manage your account.");
        subtitle.getStyleClass().add("auth-brand-subtitle");
        subtitle.setWrapText(true);

        return new VBox(6, brandRow, subtitle);
    }

    private HBox buildModeTabs() {
        signInTabBtn = new Button("Sign In");
        signInTabBtn.getStyleClass().add("auth-tab");
        signInTabBtn.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(signInTabBtn, Priority.ALWAYS);
        signInTabBtn.setOnAction(e -> switchMode(true));

        registerTabBtn = new Button("Create Account");
        registerTabBtn.getStyleClass().add("auth-tab");
        registerTabBtn.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(registerTabBtn, Priority.ALWAYS);
        registerTabBtn.setOnAction(e -> switchMode(false));

        HBox tabs = new HBox(signInTabBtn, registerTabBtn);
        tabs.getStyleClass().add("auth-tabs");
        return tabs;
    }

    private VBox buildSignInForm() {
        loginUsernameField = new TextField();
        loginUsernameField.getStyleClass().add("input");
        loginUsernameField.setPromptText("Enter username");

        loginPasswordField = new PasswordField();
        loginPasswordField.getStyleClass().add("input");
        loginPasswordField.setPromptText("Enter password");

        loginUsernameField.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ENTER) handleSignIn();
        });
        loginPasswordField.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ENTER) handleSignIn();
        });

        Button submitBtn = new Button("Sign In");
        submitBtn.getStyleClass().addAll("btn", "btn-primary", "auth-submit-btn");
        submitBtn.setMaxWidth(Double.MAX_VALUE);
        submitBtn.setOnAction(e -> handleSignIn());

        VBox hintBox = new VBox(2);
        hintBox.getStyleClass().add("auth-hint-box");
        Label hintText = new Label("New to Resala? Switch to Create Account to register as a member.");
        hintText.getStyleClass().add("auth-hint-text");
        hintText.setWrapText(true);
        hintBox.getChildren().add(hintText);

        return new VBox(14,
            fieldBlock("Username", loginUsernameField),
            fieldBlock("Password", loginPasswordField),
            submitBtn,
            hintBox
        );
    }

    private VBox buildRegisterForm() {
        regUsernameField = new TextField();
        regUsernameField.getStyleClass().add("input");
        regUsernameField.setPromptText("Choose a username");

        regEmailField = new TextField();
        regEmailField.getStyleClass().add("input");
        regEmailField.setPromptText("you@example.com");

        regPasswordField = new PasswordField();
        regPasswordField.getStyleClass().add("input");
        regPasswordField.setPromptText("Create a password");

        regConfirmField = new PasswordField();
        regConfirmField.getStyleClass().add("input");
        regConfirmField.setPromptText("Confirm password");

        regConfirmField.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ENTER) handleRegister();
        });

        Button createBtn = new Button("Create Member Account");
        createBtn.getStyleClass().addAll("btn", "btn-primary", "auth-submit-btn");
        createBtn.setMaxWidth(Double.MAX_VALUE);
        createBtn.setOnAction(e -> handleRegister());

        return new VBox(12,
            fieldBlock("Username", regUsernameField),
            fieldBlock("Email", regEmailField),
            fieldBlock("Password", regPasswordField),
            fieldBlock("Confirm Password", regConfirmField),
            createBtn
        );
    }

    private static VBox fieldBlock(String labelText, Node control) {
        Label label = new Label(labelText);
        label.getStyleClass().add("form-label");
        return new VBox(5, label, control);
    }

    private void switchMode(boolean signInMode) {
        clearBanner();

        signInForm.setVisible(signInMode);
        signInForm.setManaged(signInMode);
        registerForm.setVisible(!signInMode);
        registerForm.setManaged(!signInMode);

        signInTabBtn.getStyleClass().remove("active");
        registerTabBtn.getStyleClass().remove("active");
        if (signInMode) {
            signInTabBtn.getStyleClass().add("active");
            Platform.runLater(() -> loginUsernameField.requestFocus());
        } else {
            registerTabBtn.getStyleClass().add("active");
            Platform.runLater(() -> regUsernameField.requestFocus());
        }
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
            onAuthenticated.accept(user);
        } catch (AuthException ex) {
            showError(ex.getMessage());
            loginPasswordField.clear();
            loginPasswordField.requestFocus();
        } catch (Exception ex) {
            showError("Sign-in failed: " + ex.getMessage());
        }
    }

    private void handleRegister() {
        clearBanner();
        String username = regUsernameField.getText() != null ? regUsernameField.getText().trim() : "";
        String email = regEmailField.getText() != null ? regEmailField.getText().trim() : "";
        String password = regPasswordField.getText() != null ? regPasswordField.getText() : "";
        String confirm = regConfirmField.getText() != null ? regConfirmField.getText() : "";

        if (username.isEmpty() || email.isEmpty() || password.isBlank()) {
            showError("Username, email, and password are required.");
            return;
        }
        if (!email.contains("@")) {
            showError("Please enter a valid email address.");
            return;
        }
        if (!password.equals(confirm)) {
            showError("Passwords do not match.");
            regConfirmField.clear();
            regConfirmField.requestFocus();
            return;
        }

        try {
            authService.register(username, email, password, Role.USER);
            User signedIn = authService.login(username, password);
            onAuthenticated.accept(signedIn);
        } catch (AuthException | IllegalArgumentException ex) {
            showError(ex.getMessage());
        } catch (Exception ex) {
            showError("Registration failed: " + ex.getMessage());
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
