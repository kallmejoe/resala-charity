package com.resala.gui;

import com.resala.auth.User;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.BooleanSupplier;

/** The layout both portals share (helper, not a pattern): sidebar with navigation, header, scrolling content. */
public class Shell {

    private final BorderPane root = new BorderPane();
    private final Label title = new Label();
    private final Label subtitle = new Label();
    private final HBox headerActions = new HBox(8);
    private final VBox content = new VBox(18);
    private final VBox nav = new VBox(2);
    private final Map<String, Button> navButtons = new LinkedHashMap<>();
    private final VBox footer = new VBox(6);
    private final Button themeButton;
    private final BooleanSupplier isDarkTheme;

    public Shell(User user, Runnable onLogout) {
        this(user, onLogout, () -> false, () -> {});
    }

    public Shell(User user, Runnable onLogout, BooleanSupplier isDarkTheme, Runnable onToggleTheme) {
        this.isDarkTheme = isDarkTheme == null ? () -> false : isDarkTheme;
        root.getStyleClass().add("shell-root");

        Label logo = new Label("Resala");
        logo.getStyleClass().add("logo");
        logo.setMaxWidth(Double.MAX_VALUE);
        nav.setPadding(new Insets(12, 8, 12, 8));
        VBox.setVgrow(nav, Priority.ALWAYS);

        VBox userBox = new VBox(3);
        userBox.getStyleClass().add("sidebar-user-box");
        Label name = new Label(user.getUsername());
        name.getStyleClass().add("sidebar-user-name");
        Label role = new Label(user.getRole().name());
        role.getStyleClass().addAll("role-badge", user.getRole().name().equals("ADMIN") ? "role-badge-admin" : "role-badge-user");
        HBox nameRow = new HBox(6, name, role);
        nameRow.setAlignment(Pos.CENTER_LEFT);
        Label email = new Label(user.getEmail());
        email.getStyleClass().add("sidebar-user-meta");
        userBox.getChildren().addAll(nameRow, email);

        themeButton = Ui.themeToggleButton(this.isDarkTheme, onToggleTheme);
        themeButton.setMaxWidth(Double.MAX_VALUE);
        themeButton.setAlignment(Pos.CENTER_LEFT);

        Button logout = new Button("Log out", Ui.icon(Ui.ICON_LOGOUT, 14));
        logout.getStyleClass().addAll("btn", "btn-ghost");
        logout.setGraphicTextGap(8);
        logout.setMaxWidth(Double.MAX_VALUE);
        logout.setAlignment(Pos.CENTER_LEFT);
        logout.setOnAction(e -> onLogout.run());

        footer.setPadding(new Insets(8, 8, 12, 8));
        footer.getChildren().addAll(userBox, themeButton, logout);

        VBox sidebar = new VBox(logo, nav, footer);
        sidebar.getStyleClass().add("sidebar");
        sidebar.setPrefWidth(220);
        sidebar.setMinWidth(220);
        root.setLeft(sidebar);

        title.getStyleClass().add("header-title");
        subtitle.getStyleClass().add("header-subtitle");
        subtitle.setMinWidth(0);
        VBox titleBlock = new VBox(2, title, subtitle);
        titleBlock.setMinWidth(0);
        HBox.setHgrow(titleBlock, Priority.SOMETIMES);
        Region headerSpacer = new Region();
        HBox.setHgrow(headerSpacer, Priority.ALWAYS);
        headerActions.setAlignment(Pos.CENTER_RIGHT);
        headerActions.setMinWidth(Region.USE_PREF_SIZE);
        headerActions.setVisible(false);
        headerActions.setManaged(false);

        HBox header = new HBox(16, titleBlock, headerSpacer, headerActions);
        header.setAlignment(Pos.CENTER_LEFT);
        header.getStyleClass().add("header-bar");

        content.getStyleClass().add("content-area");
        content.setPadding(new Insets(20, 24, 24, 24));
        ScrollPane scroll = new ScrollPane(content);
        scroll.setFitToWidth(true);
        scroll.getStyleClass().add("content-area");
        VBox.setVgrow(scroll, Priority.ALWAYS);

        VBox main = new VBox(header, scroll);
        main.getStyleClass().add("main-pane");
        root.setCenter(main);
    }

    public void addNav(String label, Runnable action) {
        Button b = new Button(label);
        b.getStyleClass().add("nav-btn");
        b.setMaxWidth(Double.MAX_VALUE);
        b.setOnAction(e -> action.run());
        navButtons.put(label, b);
        nav.getChildren().add(b);
    }

    public void setHeaderActions(Node... actions) {
        headerActions.getChildren().clear();
        if (actions != null && actions.length > 0) {
            for (Node action : actions) {
                if (action instanceof Region r) {
                    r.setMinWidth(Region.USE_PREF_SIZE);
                }
            }
            headerActions.getChildren().addAll(actions);
            headerActions.setVisible(true);
            headerActions.setManaged(true);
        } else {
            headerActions.setVisible(false);
            headerActions.setManaged(false);
        }
    }

    public void syncTheme() {
        Ui.syncThemeButton(themeButton, isDarkTheme.getAsBoolean());
    }

    public void show(String navLabel, String heading, String sub, Node... nodes) {
        navButtons.forEach((k, b) -> b.getStyleClass().remove("active"));
        Button active = navButtons.get(navLabel);
        if (active != null) {
            active.getStyleClass().add("active");
        }
        setHeaderActions();
        title.setText(heading);
        subtitle.setText(sub);
        content.getChildren().setAll(nodes);
    }

    public Region getRoot() {
        return root;
    }
}
