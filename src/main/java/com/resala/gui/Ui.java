package com.resala.gui;

import com.resala.auth.AuthException;
import com.resala.gui.components.ConfirmDialog;
import com.resala.gui.components.DataTable;
import com.resala.gui.components.FormDialog;
import com.resala.gui.components.ModalOverlay;
import com.resala.gui.components.PreviewDialog;
import com.resala.gui.components.StatCard;
import com.resala.gui.components.Toast;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBoxBase;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.TilePane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.SVGPath;
import javafx.stage.PopupWindow;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Small helper the views share (not a pattern): sends user actions to the Controller, shows errors as
 * toasts, and builds the common widgets (tables, sections, icons, forms).
 */
public class Ui {

    /** While a saving form is open, errors go into the form instead of a toast. */
    private boolean showErrorsInForm;
    private String lastError;
    /** Told about every action that worked (the Pattern X-ray panel listens). */
    private BiConsumer<String, Map<String, Object>> actionListener;
    private Runnable xrayToggle;
    private String formError;


    // Lucide-style 24x24 SVG path data (crisp vector icons, zero emojis)
    public static final String ICON_MOON = "M12 3a6 6 0 0 0 9 9 9 9 0 1 1-9-9Z";
    public static final String ICON_SUN = "M12 2v2 M12 20v2 M4.93 4.93l1.41 1.41 M17.66 17.66l1.41 1.41 M2 12h2 M20 12h2 M6.34 17.66l-1.41 1.41 M19.07 4.93l-1.41 1.41 M12 7a5 5 0 1 0 0 10 5 5 0 1 0 0-10z";
    public static final String ICON_UNDO = "M3 7v6h6 M21 17a9 9 0 0 0-9-9 9 9 0 0 0-6 2.3L3 13";
    public static final String ICON_LOGOUT = "M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4 M16 17l5-5-5-5 M21 12H9";
    public static final String ICON_CHECK = "M20 6L9 17l-5-5";
    public static final String ICON_LAYERS = "M12 2 2 7l10 5 10-5-10-5Z M2 17l10 5 10-5 M2 12l10 5 10-5";
    public static final String ICON_BELL = "M18 8A6 6 0 0 0 6 8c0 7-3 9-3 9h18s-3-2-3-9 M13.73 21a2 2 0 0 1-3.46 0";
    public static final String ICON_USER = "M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2 M12 3a4 4 0 1 0 0 8 4 4 0 0 0 0-8z";
    public static final String ICON_DONATE = "M19 14c1.49-1.46 3-3.21 3-5.5A5.5 5.5 0 0 0 16.5 3c-1.76 0-3 .5-4.5 2-1.5-1.5-2.74-2-4.5-2A5.5 5.5 0 0 0 2 8.5c0 2.3 1.5 4.05 3 5.5l7 7Z";
    public static final String ICON_CALENDAR = "M8 2v4 M16 2v4 M3 10h18 M5 4h14a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2z";
    public static final String ICON_VOLUNTEERS = "M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2 M9 3a4 4 0 1 0 0 8 4 4 0 0 0 0-8z M22 21v-2a4 4 0 0 0-3-3.87 M16 3.13a4 4 0 0 1 0 7.75";
    public static final String ICON_ARROW_LEFT = "M19 12H5 M12 19l-7-7 7-7";
    public static final String ICON_EDIT = "M17 3a2.85 2.83 0 1 1 4 4L7.5 20.5 2 22l1.5-5.5Z M15 5l4 4";
    public static final String ICON_TRASH = "M3 6h18 M19 6v14c0 1-1 2-2 2H7c-1 0-2-1-2-2V6 M8 6V4c0-1 1-2 2-2h4c1 0 2 1 2 2v2 M10 11v6 M14 11v6";
    public static final String ICON_RECEIPT = "M15 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V7Z M14 2v4a2 2 0 0 0 2 2h4 M10 9H8 M16 13H8 M16 17H8";
    public static final String ICON_SEND = "M22 2L11 13 M22 2l-7 20-4-9-9-4 20-7z";
    public static final String ICON_PLUS = "M5 12h14 M12 5v14";
    public static final String ICON_CHEVRON_RIGHT = "M9 18l6-6-6-6";

    private final Stage stage;
    private final Controller controller;
    private final Toast toast = new Toast();
    private final ConfirmDialog confirmDialog = new ConfirmDialog();

    public Ui(Stage stage, Controller controller) {
        this.stage = stage;
        this.controller = controller;
    }

    // ---------------------------------------------------------------- talking to the controller

    /** Runs an action and returns its result, or null if it failed (the error is shown to the user). */
    @SuppressWarnings("unchecked")
    public <T> T ask(String action, Object... keyValues) {
        try {
            Map<String, Object> input = map(keyValues);
            T result = (T) controller.handle(action, input);
            worked(action, input);
            return result;
        } catch (RuntimeException e) {
            error(e);
            return null;
        }
    }

    /**
     * Like ask, but a failure shows nothing: the screen shows {@link #lastError()} itself
     * (the login screen puts it in its red banner, so it is not shown twice).
     */
    @SuppressWarnings("unchecked")
    public <T> T askQuietly(String action, Object... keyValues) {
        lastError = null;
        try {
            Map<String, Object> input = map(keyValues);
            T result = (T) controller.handle(action, input);
            worked(action, input);
            return result;
        } catch (RuntimeException e) {
            lastError = messageOf(e);
            return null;
        }
    }

    private void worked(String action, Map<String, Object> input) {
        if (actionListener != null) {
            actionListener.accept(action, input);
        }
    }

    public void setActionListener(BiConsumer<String, Map<String, Object>> listener) {
        this.actionListener = listener;
    }

    public void setXrayToggle(Runnable toggle) {
        this.xrayToggle = toggle;
    }

    /** Shows or hides the Pattern X-ray panel. */
    public void toggleXray() {
        if (xrayToggle != null) {
            xrayToggle.run();
        }
    }

    /** A check the screen makes itself failed: shown in the open form (or as a toast). Always returns false. */
    public boolean refuse(String message) {
        if (showErrorsInForm) {
            formError = message;
        } else {
            toast.show(stage, message, Toast.Type.ERROR);
        }
        return false;
    }

    /**
     * Change-password form for whoever is logged in. Used by the admin sidebar and the user's profile.
     */
    public void changePasswordForm() {
        form("Change my password", f -> {
            if (!String.valueOf(f.get("newPassword")).equals(String.valueOf(f.get("confirm")))) {
                return refuse("The new passwords do not match.");
            }
            boolean ok = run("changePassword", "oldPassword", f.get("oldPassword"), "newPassword", f.get("newPassword"));
            if (ok) {
                ok("Password changed.");
            }
            return ok;
        },
            field("oldPassword", "Current password", FormDialog.Type.PASSWORD, true),
            field("newPassword", "New password", FormDialog.Type.PASSWORD, true),
            field("confirm", "New password again", FormDialog.Type.PASSWORD, true));
    }

    /** Asks for a year (this year by default), then shows that donor's yearly statement (CR1). */
    public void yearlyStatementFor(long donorId) {
        form("Yearly statement", field("year", "Year", FormDialog.Type.WHOLE, true,
            String.valueOf(java.time.LocalDate.now().getYear()), 2000)).ifPresent(f -> {
            String text = ask("yearlyStatement", "donorId", donorId, "year", f.get("year"));
            if (text != null) {
                preview("Yearly statement " + f.get("year"), text);
            }
        });
    }

    /** The message of the last askQuietly that failed. */
    public String lastError() {
        return lastError;
    }

    /** Runs an action; true if it worked. */
    public boolean run(String action, Object... keyValues) {
        try {
            Map<String, Object> input = map(keyValues);
            controller.handle(action, input);
            worked(action, input);
            return true;
        } catch (RuntimeException e) {
            error(e);
            return false;
        }
    }

    /** Runs a query that returns a list; an empty list if it failed. */
    public <T> List<T> list(String action, Object... keyValues) {
        List<T> result = ask(action, keyValues);
        return result == null ? List.of() : result;
    }

    public static Map<String, Object> map(Object... keyValues) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i + 1 < keyValues.length; i += 2) {
            m.put(keyValues[i].toString(), keyValues[i + 1]);
        }
        return m;
    }

    // ---------------------------------------------------------------- feedback and dialogs

    /** The message to show the user for an error (never a raw database error or Java class name). */
    private static String messageOf(Throwable e) {
        Throwable t = e;
        while (t.getCause() != null && !(t instanceof AuthException) && (t.getMessage() == null || t.getMessage().startsWith("java."))) {
            t = t.getCause();
        }
        String message = t.getMessage();
        if (message == null || message.startsWith("Database error") || message.startsWith("java.")) {
            System.err.println("[UI] " + t);   // the details are for us, not for the user
            message = "Something went wrong. Please check the values and try again.";
        }
        return message;
    }

    public void ok(String message) {
        toast.show(stage, message, Toast.Type.SUCCESS);
    }

    public void info(String message) {
        toast.show(stage, message, Toast.Type.INFO);
    }

    public void error(Throwable e) {
        String message = messageOf(e);
        if (showErrorsInForm) {
            formError = message;   // an open form shows it (see form(title, save, fields))
            return;
        }
        toast.show(stage, message, Toast.Type.ERROR);
    }

    public Optional<Map<String, Object>> form(String title, FormDialog.Field... fields) {
        return FormDialog.show(stage, title, List.of(fields));
    }

    /**
     * A form that stays open until {@code save} works. Inside {@code save}, use ask/run as usual and
     * return true when it worked: an error does not pop up as a toast, it is shown in the form instead.
     */
    public boolean form(String title, Predicate<Map<String, Object>> save, FormDialog.Field... fields) {
        return FormDialog.showAndSave(stage, title, List.of(fields), values -> {
            formError = null;
            showErrorsInForm = true;
            try {
                if (save.test(values)) {
                    return null;
                }
                return formError == null ? "This could not be saved." : formError;
            } finally {
                showErrorsInForm = false;
            }
        });
    }

    public boolean confirm(String title, String message) {
        return confirmDialog.ask(stage, title, message);
    }

    public void preview(String title, String text) {
        PreviewDialog.show(stage, title, text);
    }

    /** Shows a custom in-app modal card on the window's overlay, or returns null if unavailable. */
    public <T> T showModal(ModalOverlay.ModalCard<T> card) {
        Object overlay = stage == null || stage.getScene() == null ? null
            : stage.getScene().getProperties().get(ModalOverlay.OVERLAY_PROPERTY);
        if (overlay instanceof StackPane pane) {
            return ModalOverlay.show(stage, pane, card);
        }
        return null;
    }

    public static FormDialog.Field field(String key, String label, FormDialog.Type type, boolean required, Object... options) {
        return new FormDialog.Field(key, label, type, required, options);
    }

    /** Finds the item whose text matches what the user picked in a combo box. */
    /** The items whose text is in the ticked list of a CHOICES field. */
    public static <T> List<T> pickAll(List<T> items, Object ticked) {
        List<T> picked = new ArrayList<>();
        if (ticked instanceof List<?> names) {
            for (T item : items) {
                if (names.contains(item.toString())) {
                    picked.add(item);
                }
            }
        }
        return picked;
    }

    /** The text of each item, for a CHOICES field. */
    public static <T> List<String> names(List<T> items) {
        List<String> names = new ArrayList<>();
        for (T item : items) {
            names.add(item.toString());
        }
        return names;
    }

    public static <T> T pick(List<T> items, Object chosen) {
        if (chosen == null) {
            return null;
        }
        return items.stream().filter(i -> i.toString().equals(chosen.toString())).findFirst().orElse(null);
    }

    // ---------------------------------------------------------------- icons & theme toggle

    public static Node icon(String svgPathData) {
        return icon(svgPathData, 15);
    }

    public static Node icon(String svgPathData, double size) {
        SVGPath path = new SVGPath();
        path.setContent(svgPathData);
        path.getStyleClass().add("ui-icon");
        double scale = size / 24.0;
        path.setScaleX(scale);
        path.setScaleY(scale);

        StackPane box = new StackPane(new Group(path));
        box.setMinSize(size, size);
        box.setPrefSize(size, size);
        box.setMaxSize(size, size);
        return box;
    }

    public static Button themeToggleButton(BooleanSupplier isDarkTheme, Runnable onToggle) {
        Button btn = new Button();
        btn.getStyleClass().addAll("btn", "btn-ghost", "theme-toggle-btn");
        btn.setGraphicTextGap(8);
        syncThemeButton(btn, isDarkTheme != null && isDarkTheme.getAsBoolean());
        btn.setOnAction(e -> {
            if (onToggle != null) {
                onToggle.run();
            }
            syncThemeButton(btn, isDarkTheme != null && isDarkTheme.getAsBoolean());
        });
        return btn;
    }

    public static void syncThemeButton(Button btn, boolean dark) {
        if (btn == null) {
            return;
        }
        btn.setText(dark ? "Light mode" : "Dark mode");
        btn.setGraphic(icon(dark ? ICON_SUN : ICON_MOON, 15));
    }

    /** Syncs .dark-theme onto JavaFX ComboBox/DatePicker PopupWindows so dropdown lists stay readable. */
    public static void attachDarkPopupSync(ComboBoxBase<?> control) {
        if (control == null) {
            return;
        }
        control.showingProperty().addListener((obs, wasShowing, isShowing) -> {
            if (!isShowing || control.getScene() == null || control.getScene().getRoot() == null) {
                return;
            }
            boolean dark = control.getScene().getRoot().getStyleClass().contains("dark-theme");
            Window owner = control.getScene().getWindow();
            Platform.runLater(() -> {
                for (Window w : Window.getWindows()) {
                    if (w instanceof PopupWindow pw && pw.isShowing() && pw.getOwnerWindow() == owner
                            && pw.getScene() != null && pw.getScene().getRoot() != null) {
                        var classes = pw.getScene().getRoot().getStyleClass();
                        if (dark) {
                            if (!classes.contains("dark-theme")) {
                                classes.add("dark-theme");
                            }
                        } else {
                            classes.remove("dark-theme");
                        }
                    }
                }
            });
        });
    }

    public static Button iconThemeToggleButton(BooleanSupplier isDarkTheme, Runnable onToggle) {
        Button btn = new Button();
        btn.getStyleClass().addAll("btn-icon-quiet", "theme-toggle-icon-btn");
        syncIconThemeButton(btn, isDarkTheme != null && isDarkTheme.getAsBoolean());
        btn.setOnAction(e -> {
            if (onToggle != null) {
                onToggle.run();
            }
            syncIconThemeButton(btn, isDarkTheme != null && isDarkTheme.getAsBoolean());
        });
        return btn;
    }

    public static void syncIconThemeButton(Button btn, boolean dark) {
        if (btn == null) {
            return;
        }
        btn.setText(null);
        btn.setGraphic(icon(dark ? ICON_SUN : ICON_MOON, 16));
        btn.setTooltip(new Tooltip(dark ? "Switch to light mode" : "Switch to dark mode"));
    }

    // ---------------------------------------------------------------- widgets

    /** Where a searchable table keeps its filter (see searchable and Shell's search box). */
    public static final String SEARCH_KEY = "resala.search";

    /**
     * Lets the page's search box filter this table: a row stays when any of its cells contains the typed text.
     * Sorting by a column still works (the rows are wrapped in a filtered, then a sorted list).
     */
    public static <T> TableView<T> searchable(TableView<T> table) {
        FilteredList<T> filtered = new FilteredList<>(FXCollections.observableArrayList(table.getItems()));
        SortedList<T> sorted = new SortedList<>(filtered);
        sorted.comparatorProperty().bind(table.comparatorProperty());
        table.setItems(sorted);
        Consumer<String> search = text -> filtered.setPredicate(row -> rowContains(table, row, text));
        table.getProperties().put(SEARCH_KEY, search);
        return table;
    }

    private static <T> boolean rowContains(TableView<T> table, T row, String text) {
        if (text == null || text.isBlank()) {
            return true;
        }
        String wanted = text.trim().toLowerCase();
        for (TableColumn<T, ?> column : table.getColumns()) {
            Object cell = column.getCellData(row);
            if (cell instanceof String value && value.toLowerCase().contains(wanted)) {
                return true;
            }
        }
        return false;
    }

    public record Column<T>(String name, int width, Function<T, String> text) {}

    public static <T> Column<T> col(String name, int width, Function<T, String> text) {
        return new Column<>(name, width, text);
    }

    @SafeVarargs
    public static <T> TableView<T> table(List<T> items, Column<T>... columns) {
        return table(items, "No records found", columns);
    }

    @SafeVarargs
    public static <T> TableView<T> table(List<T> items, String emptyText, Column<T>... columns) {
        return buildTable(items, true, emptyText, columns);
    }

    @SafeVarargs
    public static <T> TableView<T> readOnlyTable(List<T> items, String emptyText, Column<T>... columns) {
        return buildTable(items, false, emptyText, columns);
    }

    @SafeVarargs
    private static <T> TableView<T> buildTable(List<T> items, boolean selectable, String emptyText, Column<T>... columns) {
        DataTable.Builder<T> b = DataTable.<T>builder()
            .items(FXCollections.observableArrayList(items))
            .selectable(selectable)
            .emptyText(emptyText);
        for (Column<T> c : columns) {
            b.column(c.name(), c.width(), c.text());
        }
        TableView<T> table = b.build().getTableView();
        table.setPrefHeight(tablePrefHeight(items.size()));
        table.getItems().addListener((ListChangeListener<T>) change ->
            table.setPrefHeight(tablePrefHeight(table.getItems().size())));
        VBox.setVgrow(table, Priority.SOMETIMES);
        return table;
    }

    private static double tablePrefHeight(int itemCount) {
        return itemCount == 0 ? 136 : Math.min(420, 38 + 34 * itemCount + 6);
    }

    /** Flat section without nested box-inside-box borders: section title + content. */
    public static VBox section(String title, Node... children) {
        return sectionWithActions(title, null, children);
    }

    /** Flat section without nested box-inside-box borders: section title + right action bar + content. */
    public static VBox sectionWithActions(String title, Node actionBar, Node... children) {
        VBox box = new VBox(8);
        box.getStyleClass().add("flat-section");
        if ((title != null && !title.isBlank()) || actionBar != null) {
            HBox header = new HBox(12);
            header.getStyleClass().add("section-header");
            header.setAlignment(Pos.CENTER_LEFT);
            header.setMinHeight(32);
            if (title != null && !title.isBlank()) {
                Label heading = new Label(title);
                heading.getStyleClass().add("section-title");
                header.getChildren().add(heading);
            }
            Region spacer = new Region();
            HBox.setHgrow(spacer, Priority.ALWAYS);
            header.getChildren().add(spacer);
            if (actionBar != null) {
                header.getChildren().add(actionBar);
            }
            box.getChildren().add(header);
        }
        box.getChildren().addAll(children);
        return box;
    }

    /** Single-row horizontal action panel with title + subtitle on left and controls on right. */
    public static HBox inlinePanel(String title, String subtitle, Node... rightControls) {
        Label titleLabel = new Label(title);
        titleLabel.getStyleClass().add("section-title");
        VBox textCol = new VBox(3, titleLabel);
        if (subtitle != null && !subtitle.isBlank()) {
            Label subLabel = hint(subtitle);
            textCol.getChildren().add(subLabel);
        }
        HBox.setHgrow(textCol, Priority.ALWAYS);

        HBox controls = new HBox(10, rightControls);
        controls.setAlignment(Pos.CENTER_RIGHT);

        HBox row = new HBox(16, textCol, controls);
        row.getStyleClass().add("inline-panel");
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    /** Equal-peer clickable horizontal card tile (e.g. Dashboard reports). */
    public static HBox actionTile(String svgPathData, String title, String subtitle, Runnable action) {
        StackPane iconWrap = new StackPane(icon(svgPathData, 18));
        iconWrap.getStyleClass().add("action-tile-icon");

        Label titleLabel = new Label(title);
        titleLabel.getStyleClass().add("action-tile-title");
        Label subLabel = new Label(subtitle);
        subLabel.getStyleClass().add("action-tile-subtitle");
        subLabel.setWrapText(true);

        VBox textCol = new VBox(2, titleLabel, subLabel);
        HBox.setHgrow(textCol, Priority.ALWAYS);

        Node chevron = icon(ICON_CHEVRON_RIGHT, 15);
        chevron.getStyleClass().add("action-tile-chevron");

        HBox tile = new HBox(12, iconWrap, textCol, chevron);
        tile.getStyleClass().add("action-tile");
        tile.setAlignment(Pos.CENTER_LEFT);
        tile.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(tile, Priority.ALWAYS);
        tile.setFocusTraversable(true);
        tile.setOnMouseClicked(e -> action.run());
        tile.setOnKeyPressed(e -> {
            if (e.getCode() == javafx.scene.input.KeyCode.ENTER || e.getCode() == javafx.scene.input.KeyCode.SPACE) {
                e.consume();
                action.run();
            }
        });
        return tile;
    }

    /** Kept for backward compatibility with ClientPortalView until its separate redesign. */
    public static VBox card(String title, Node... children) {
        Label heading = new Label(title);
        heading.getStyleClass().add("card-title");
        VBox box = new VBox(10, heading);
        box.getChildren().addAll(children);
        box.getStyleClass().add("section-card");
        box.setPadding(new Insets(16));
        return box;
    }

    public static Label statusPill(String text, boolean ok) {
        Label pill = new Label(text);
        pill.getStyleClass().addAll("status-pill", ok ? "status-pill-ok" : "status-pill-muted");
        pill.setWrapText(true);
        return pill;
    }

    /**
     * A row of stat cards that wraps onto a second line when the window is too narrow,
     * so a value like "20,500.00 EGP" is never cut to "20,500....".
     */
    public static TilePane stats(String... labelValuePairs) {
        TilePane grid = new TilePane(12, 12);
        grid.getStyleClass().add("stat-grid");
        for (int i = 0; i + 1 < labelValuePairs.length; i += 2) {
            VBox card = StatCard.of(labelValuePairs[i], labelValuePairs[i + 1]);
            card.setMinWidth(130);
            card.setMaxWidth(Double.MAX_VALUE);
            grid.getChildren().add(card);
        }
        grid.setPrefColumns(grid.getChildren().size());
        grid.widthProperty().addListener((obs, oldWidth, width) -> fitStatCards(grid, width.doubleValue()));
        return grid;
    }

    /** Uses as many columns as fit (each card as wide as its widest value needs) and shares the width out. */
    private static void fitStatCards(TilePane grid, double width) {
        int count = grid.getChildren().size();
        if (count == 0 || width <= 0) {
            return;
        }
        double widest = 130;
        for (Node card : grid.getChildren()) {
            widest = Math.max(widest, card.prefWidth(-1));
        }
        double gap = grid.getHgap();
        int columns = (int) Math.floor((width + gap) / (widest + gap));
        columns = Math.max(1, Math.min(count, columns));
        grid.setPrefTileWidth(Math.floor((width - gap * (columns - 1)) / columns));
    }

    public static Label hint(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("section-subtitle");
        l.setWrapText(true);
        return l;
    }

    /** The database keeps times in UTC ("2026-12-18 13:05:02"); show them in local time ("2026-12-18 15:05"). */
    public static String localTime(String utc) {
        if (utc == null || utc.isBlank()) {
            return "";
        }
        try {
            LocalDateTime time = LocalDateTime.parse(utc.trim(), DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
            return time.atZone(ZoneOffset.UTC).withZoneSameInstant(ZoneId.systemDefault())
                .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
        } catch (DateTimeParseException e) {
            return utc; // not in the usual form: show it as it is
        }
    }

    public static String yesNo(boolean value) {
        return value ? "Yes" : "No";
    }

    public static String money(double amount) {
        return String.format("%,.2f EGP", amount);
    }
}
