package com.resala.gui;

import com.resala.auth.User;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.OverrunStyle;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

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
    private ScrollPane scroll;
    /** Filters the searchable tables of the current page (Ui.searchable); Ctrl+F jumps here. */
    private final TextField search = new TextField();
    private String currentPage = "";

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

        Label name = new Label(user.getUsername());
        name.getStyleClass().add("sidebar-user-name");
        name.setTextOverrun(OverrunStyle.ELLIPSIS);
        name.setMinWidth(0);
        Label role = new Label(user.getRole().name());
        role.getStyleClass().addAll("role-badge", user.getRole().name().equals("ADMIN") ? "role-badge-admin" : "role-badge-user");
        role.setMinWidth(Region.USE_PREF_SIZE);
        HBox nameRow = new HBox(6, name, role);
        nameRow.setAlignment(Pos.CENTER_LEFT);
        nameRow.setMinWidth(0);
        Label email = new Label(user.getEmail());
        email.getStyleClass().add("sidebar-user-meta");
        email.setTextOverrun(OverrunStyle.ELLIPSIS);
        email.setMinWidth(0);
        VBox userInfo = new VBox(2, nameRow, email);
        userInfo.setMinWidth(0);
        HBox.setHgrow(userInfo, Priority.ALWAYS);

        themeButton = Ui.iconThemeToggleButton(this.isDarkTheme, onToggleTheme);
        themeButton.getStyleClass().add("sidebar-icon-btn");

        Button logout = new Button();
        logout.getStyleClass().addAll("btn-icon-quiet", "sidebar-icon-btn");
        logout.setGraphic(Ui.icon(Ui.ICON_LOGOUT, 15));
        logout.setTooltip(new Tooltip("Log out"));
        logout.setOnAction(e -> onLogout.run());

        HBox iconActions = new HBox(2, themeButton, logout);
        iconActions.setAlignment(Pos.CENTER_RIGHT);
        iconActions.setMinWidth(Region.USE_PREF_SIZE);

        HBox userBox = new HBox(8, userInfo, iconActions);
        userBox.getStyleClass().add("sidebar-user-box");
        userBox.setAlignment(Pos.CENTER_LEFT);

        footer.setPadding(new Insets(8, 8, 12, 8));
        footer.getChildren().add(userBox);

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

        search.setPromptText("Search this page  (Ctrl+F)");
        search.getStyleClass().addAll("input", "header-search");
        search.setPrefWidth(230);
        search.setMinWidth(160);
        search.textProperty().addListener((obs, old, text) -> applySearch());

        HBox header = new HBox(16, titleBlock, headerSpacer, search, headerActions);
        header.setAlignment(Pos.CENTER_LEFT);
        header.getStyleClass().add("header-bar");

        content.getStyleClass().add("content-area");
        content.setPadding(new Insets(20, 24, 24, 24));
        scroll = new ScrollPane(content);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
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
        Ui.syncIconThemeButton(themeButton, isDarkTheme.getAsBoolean());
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
        if (!navLabel.equals(currentPage)) {
            currentPage = navLabel;
            search.clear();           // a new page starts unfiltered
        }
        content.getChildren().setAll(nodes);
        boolean canSearch = false;
        for (TableView<?> table : tablesIn(content)) {
            if (table.getProperties().containsKey(Ui.SEARCH_KEY)) {
                canSearch = true;
            }
        }
        search.setVisible(canSearch);
        search.setManaged(canSearch);
        applySearch();
    }

    /** Ctrl+N: presses the page's main button (e.g. "New event"), if the page has one. */
    public void pressMainButton() {
        for (Node action : headerActions.getChildren()) {
            if (action instanceof Button button && button.getStyleClass().contains("btn-primary")) {
                button.fire();
                return;
            }
        }
    }

    /** Puts the cursor in the search box (Ctrl+F). */
    public void focusSearch() {
        if (search.isVisible()) {
            search.requestFocus();
            search.selectAll();
        }
    }

    @SuppressWarnings("unchecked")
    private void applySearch() {
        for (TableView<?> table : tablesIn(content)) {
            Object filter = table.getProperties().get(Ui.SEARCH_KEY);
            if (filter instanceof Consumer<?> consumer) {
                ((Consumer<String>) consumer).accept(search.getText());
            }
        }
    }

    /**
     * Draws the same page again after a change, but keeps what the user was looking at:
     * the selected row of every table (found again by its id) and the scroll position.
     */
    public void redraw(Runnable page) {
        String pageBefore = title.getText();
        List<Object> selectedKeys = new ArrayList<>();
        for (TableView<?> table : tablesIn(content)) {
            selectedKeys.add(rowKey(table.getSelectionModel().getSelectedItem()));
        }
        double scrollPosition = scroll.getVvalue();

        page.run();

        if (!pageBefore.equals(title.getText())) {
            return; // the action opened another page: start that one fresh
        }
        List<TableView<?>> tables = tablesIn(content);
        for (int i = 0; i < tables.size() && i < selectedKeys.size(); i++) {
            selectRowWithKey(tables.get(i), selectedKeys.get(i));
        }
        content.applyCss();
        content.layout();
        Platform.runLater(() -> scroll.setVvalue(scrollPosition));
    }

    /** Every table on the page, top to bottom (a detail table comes after the table it belongs to). */
    private static List<TableView<?>> tablesIn(Parent parent) {
        List<TableView<?>> found = new ArrayList<>();
        for (Node child : parent.getChildrenUnmodifiable()) {
            if (child instanceof TableView<?> table) {
                found.add(table);
            } else if (child instanceof Parent inner) {
                found.addAll(tablesIn(inner));
            }
        }
        return found;
    }

    private static <T> void selectRowWithKey(TableView<T> table, Object key) {
        if (key == null) {
            return;
        }
        for (int i = 0; i < table.getItems().size(); i++) {
            if (key.equals(rowKey(table.getItems().get(i)))) {
                table.getSelectionModel().select(i);
                table.scrollTo(i);
                return;
            }
        }
    }

    /** What makes a row the same row after a reload: its getId() / id(), or its text. */
    private static Object rowKey(Object row) {
        if (row == null) {
            return null;
        }
        String[] idMethods = {"getId", "id"};
        for (String name : idMethods) {
            try {
                return row.getClass().getName() + "#" + row.getClass().getMethod(name).invoke(row);
            } catch (ReflectiveOperationException ignored) {
                // this row type has no method with that name; try the next one
            }
        }
        return row.toString();
    }

    public Region getRoot() {
        return root;
    }
}
