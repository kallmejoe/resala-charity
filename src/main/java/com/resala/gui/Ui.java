package com.resala.gui;

import com.resala.controller.Controller;
import com.resala.donation.CheckDonation;
import com.resala.donation.Donation;
import com.resala.donation.InKindDonation;
import com.resala.event.Event;
import com.resala.volunteer.Certificate;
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
import javafx.geometry.Pos;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBoxBase;
import javafx.scene.control.Label;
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
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.Predicate;

// helper methods for the gui
public class Ui {

    private boolean showErrorsInForm;
    private String lastError;
    private String formError;

    public static final String ICON_MOON = "M12 3a6 6 0 0 0 9 9 9 9 0 1 1-9-9Z";
    public static final String ICON_SUN = "M12 2v2 M12 20v2 M4.93 4.93l1.41 1.41 M17.66 17.66l1.41 1.41 M2 12h2 M20 12h2 M6.34 17.66l-1.41 1.41 M19.07 4.93l-1.41 1.41 M12 7a5 5 0 1 0 0 10 5 5 0 1 0 0-10z";
    public static final String ICON_UNDO = "M3 7v6h6 M21 17a9 9 0 0 0-9-9 9 9 0 0 0-6 2.3L3 13";
    public static final String ICON_LOGOUT = "M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4 M16 17l5-5-5-5 M21 12H9";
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
    public static final String ICON_CHEVRON_RIGHT = "M9 18l6-6-6-6";

    private final Stage stage;
    private final Controller controller;
    private final Toast toast = new Toast();
    private final ConfirmDialog confirmDialog = new ConfirmDialog();

    public Ui(Stage stage, Controller controller) {
        this.stage = stage;
        this.controller = controller;
    }

    // returns null and shows the error if it fails
    @SuppressWarnings("unchecked")
    public <T> T ask(String action, Object... keyValues) {
        try {
            return (T) controller.handle(action, map(keyValues));
        } catch (RuntimeException e) {
            error(e);
            return null;
        }
    }

    // same, but the login screen shows the error itself
    @SuppressWarnings("unchecked")
    public <T> T askQuietly(String action, Object... keyValues) {
        lastError = null;
        try {
            return (T) controller.handle(action, map(keyValues));
        } catch (RuntimeException e) {
            lastError = messageOf(e);
            return null;
        }
    }

    public String lastError() {
        return lastError;
    }

    // returns true if it worked
    public boolean run(String action, Object... keyValues) {
        try {
            controller.handle(action, map(keyValues));
            return true;
        } catch (RuntimeException e) {
            error(e);
            return false;
        }
    }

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

    // don't show database errors to the user
    private static String messageOf(Throwable e) {
        Throwable t = e;
        while (t.getCause() != null && (t.getMessage() == null || t.getMessage().startsWith("java."))) {
            t = t.getCause();
        }
        String message = t.getMessage();
        if (message == null || message.startsWith("Database error") || message.startsWith("java.")) {
            System.err.println("[UI] " + t);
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
            formError = message;
            return;
        }
        toast.show(stage, message, Toast.Type.ERROR);
    }

    // stays open if saving fails
    public boolean form(String title, String button, Predicate<Map<String, Object>> save, FormDialog.Field... fields) {
        return FormDialog.showAndSave(stage, title, button, List.of(fields), values -> {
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

    public boolean confirm(String title, String message, String action) {
        return confirmDialog.ask(stage, title, message, action, false);
    }

    public boolean confirmDanger(String title, String message, String action) {
        return confirmDialog.ask(stage, title, message, action, true);
    }

    public void preview(String title, String text) {
        PreviewDialog.show(stage, title, text);
    }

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

    public static <T> List<String> names(List<T> items) {
        List<String> names = new ArrayList<>();
        for (T item : items) {
            names.add(item.toString());
        }
        return names;
    }

    // adds (2), (3) if two items have the same name
    public static <T> Map<String, T> choices(List<T> items, Function<T, String> label) {
        Map<String, T> map = new LinkedHashMap<>();
        for (T item : items) {
            String text = label.apply(item);
            String unique = text;
            int n = 2;
            while (map.containsKey(unique)) {
                unique = text + " (" + n + ")";
                n++;
            }
            map.put(unique, item);
        }
        return map;
    }

    public static String eventLabel(Event e) {
        String place = e.getLocation() == null || e.getLocation().isBlank() ? "" : " · " + e.getLocation();
        return e.getTitle() + " · " + e.getDate() + place;
    }

    // events that are not finished
    public static List<Event> campaigns(List<Event> events) {
        List<Event> open = new ArrayList<>();
        for (Event e : events) {
            if (!e.getStatus().equals("COMPLETED")) {
                open.add(e);
            }
        }
        return open;
    }

    public static <T> T pick(List<T> items, Object chosen) {
        if (chosen == null) {
            return null;
        }
        return items.stream().filter(i -> i.toString().equals(chosen.toString())).findFirst().orElse(null);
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

    // makes drop-down lists dark too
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

    public record Column<T>(String name, int width, Function<T, String> text) {}

    public static <T> Column<T> col(String name, int width, Function<T, String> text) {
        return new Column<>(name, width, text);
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

    // this part of the page takes the free height of the window
    public static <T extends Node> T fill(T node) {
        VBox.setVgrow(node, Priority.ALWAYS);
        return node;
    }

    public static VBox section(String title, Node... children) {
        return sectionWithActions(title, null, children);
    }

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

    public static void setSectionTitle(VBox section, String title) {
        for (Node child : section.getChildren()) {
            if (child instanceof HBox header && header.getStyleClass().contains("section-header")) {
                for (Node n : header.getChildren()) {
                    if (n instanceof Label label && label.getStyleClass().contains("section-title")) {
                        label.setText(title);
                        return;
                    }
                }
            }
        }
    }

    public static HBox inlinePanel(String title, String subtitle, Node... rightControls) {
        Label titleLabel = new Label(title);
        titleLabel.getStyleClass().add("section-title");
        titleLabel.setMinWidth(Region.USE_PREF_SIZE);
        VBox textCol = new VBox(3, titleLabel);
        textCol.setMinWidth(170);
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

    public static Label statusPill(String text, boolean ok) {
        Label pill = new Label(text);
        pill.getStyleClass().addAll("status-pill", ok ? "status-pill-ok" : "status-pill-muted");
        pill.setWrapText(true);
        return pill;
    }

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

    // the database saves utc time
    public static String localTime(String utc) {
        if (utc == null || utc.isBlank()) {
            return "";
        }
        try {
            LocalDateTime time = LocalDateTime.parse(utc.trim(), DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
            return time.atZone(ZoneOffset.UTC).withZoneSameInstant(ZoneId.systemDefault())
                .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
        } catch (DateTimeParseException e) {
            return utc;
        }
    }

    public static String yesNo(boolean value) {
        return value ? "Yes" : "No";
    }

    public static String money(double amount) {
        return String.format("%,.2f EGP", amount);
    }

    public static String certificateText(Certificate c, String name) {
        return "CERTIFICATE OF APPRECIATION\n\n"
            + "Resala Charity thanks " + name + "\n"
            + "for " + c.hours() + " hours of volunteering.\n\n"
            + "Issued " + c.issueDate() + ".";
    }

    public static String describe(Donation d) {
        if (d instanceof CheckDonation c) {
            return "Check #" + c.getCheckNumber() + " from " + c.getBankName() + " for " + money(d.getAmount());
        }
        if (d instanceof InKindDonation k) {
            return k.getQuantity() + " x " + k.getItemDescription() + " (worth " + money(d.getAmount()) + ")";
        }
        return "Online donation of " + money(d.getAmount());
    }
}
