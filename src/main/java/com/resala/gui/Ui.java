package com.resala.gui;

import com.resala.auth.AuthException;
import com.resala.gui.components.ConfirmDialog;
import com.resala.gui.components.DataTable;
import com.resala.gui.components.FormDialog;
import com.resala.gui.components.PreviewDialog;
import com.resala.gui.components.StatCard;
import com.resala.gui.components.Toast;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

/**
 * Small helper the views share (not a pattern): sends user actions to the Controller, shows errors as
 * toasts, and builds the common widgets (tables, cards, forms).
 */
public class Ui {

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
            return (T) controller.handle(action, map(keyValues));
        } catch (RuntimeException e) {
            error(e);
            return null;
        }
    }

    /** Runs an action; true if it worked. */
    public boolean run(String action, Object... keyValues) {
        try {
            controller.handle(action, map(keyValues));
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

    public void ok(String message) {
        toast.show(stage, message, Toast.Type.SUCCESS);
    }

    public void info(String message) {
        toast.show(stage, message, Toast.Type.INFO);
    }

    public void error(Throwable e) {
        Throwable t = e;
        while (t.getCause() != null && !(t instanceof AuthException) && (t.getMessage() == null || t.getMessage().startsWith("java."))) {
            t = t.getCause();
        }
        toast.show(stage, t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage(), Toast.Type.ERROR);
    }

    public Optional<Map<String, Object>> form(String title, FormDialog.Field... fields) {
        return FormDialog.show(stage, title, List.of(fields));
    }

    public boolean confirm(String title, String message) {
        return confirmDialog.ask(stage, title, message);
    }

    public void preview(String title, String text) {
        PreviewDialog.show(stage, title, text);
    }

    public static FormDialog.Field field(String key, String label, FormDialog.Type type, boolean required, Object... options) {
        return new FormDialog.Field(key, label, type, required, options);
    }

    /** Finds the item whose text matches what the user picked in a combo box. */
    public static <T> T pick(List<T> items, Object chosen) {
        if (chosen == null) {
            return null;
        }
        return items.stream().filter(i -> i.toString().equals(chosen.toString())).findFirst().orElse(null);
    }

    // ---------------------------------------------------------------- widgets

    public record Column<T>(String name, int width, Function<T, String> text) {}

    public static <T> Column<T> col(String name, int width, Function<T, String> text) {
        return new Column<>(name, width, text);
    }

    @SafeVarargs
    public static <T> TableView<T> table(List<T> items, Column<T>... columns) {
        DataTable.Builder<T> b = DataTable.<T>builder().items(FXCollections.observableArrayList(items));
        for (Column<T> c : columns) {
            b.column(c.name(), c.width(), c.text());
        }
        TableView<T> table = b.build().getTableView();
        table.setPrefHeight(Math.min(420, 60 + 34 * Math.max(3, items.size())));
        VBox.setVgrow(table, Priority.SOMETIMES);
        return table;
    }

    public static VBox card(String title, Node... children) {
        Label heading = new Label(title);
        heading.getStyleClass().add("card-title");
        VBox box = new VBox(10, heading);
        box.getChildren().addAll(children);
        box.getStyleClass().add("section-card");
        box.setPadding(new Insets(16));
        return box;
    }

    public static FlowPane stats(String... labelValuePairs) {
        FlowPane grid = new FlowPane(12, 12);
        grid.getStyleClass().add("stat-grid");
        for (int i = 0; i + 1 < labelValuePairs.length; i += 2) {
            grid.getChildren().add(StatCard.of(labelValuePairs[i], labelValuePairs[i + 1]));
        }
        return grid;
    }

    public static Label hint(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("section-subtitle");
        l.setWrapText(true);
        return l;
    }

    public static String money(double amount) {
        return String.format("%,.2f EGP", amount);
    }
}
