package com.resala.gui.components;

import com.resala.gui.Ui;
import javafx.beans.binding.Bindings;
import javafx.beans.binding.BooleanBinding;
import javafx.event.ActionEvent;
import javafx.event.EventHandler;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.TableView;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;

import java.util.function.Predicate;

public final class Toolbar {

    private Toolbar() {}

    public static HBox of(Node... nodes) {
        HBox toolbar = new HBox(8);
        toolbar.getStyleClass().add("toolbar");
        toolbar.setAlignment(Pos.CENTER_LEFT);
        toolbar.setPadding(Insets.EMPTY);
        toolbar.getChildren().addAll(nodes);
        return toolbar;
    }

    /** Binds visibility and layout management of contextual controls to table row selection. */
    public static void showWhenSelected(TableView<?> table, Node... nodes) {
        BooleanBinding hasSelection = table.getSelectionModel().selectedItemProperty().isNotNull();
        for (Node node : nodes) {
            node.visibleProperty().bind(hasSelection);
            node.managedProperty().bind(hasSelection);
        }
    }

    /**
     * Shows a button only when the selected row passes the rule, e.g. "Pay" only for a PENDING donation,
     * so the user never sees an action that can only fail.
     */
    public static <T, N extends Node> N onlyWhen(TableView<T> table, Predicate<T> rule, N node) {
        BooleanBinding allowed = Bindings.createBooleanBinding(() -> {
            T row = table.getSelectionModel().getSelectedItem();
            return row != null && rule.test(row);
        }, table.getSelectionModel().selectedItemProperty());
        node.visibleProperty().bind(allowed);
        node.managedProperty().bind(allowed);
        return node;
    }

    /** Convenience HBox of contextual actions shown only when a row is selected in the table. */
    public static HBox whenSelected(TableView<?> table, Node... nodes) {
        HBox box = new HBox(8, nodes);
        box.setAlignment(Pos.CENTER_LEFT);
        showWhenSelected(table, box);
        return box;
    }

    public static Button primary(String text, EventHandler<ActionEvent> onAction) {
        Button btn = new Button(text);
        btn.getStyleClass().addAll("btn", "btn-primary");
        btn.setOnAction(onAction);
        return btn;
    }

    public static Button ghost(String text, EventHandler<ActionEvent> onAction) {
        Button btn = new Button(text);
        btn.getStyleClass().addAll("btn", "btn-ghost");
        btn.setOnAction(onAction);
        return btn;
    }

    public static Button danger(String text, EventHandler<ActionEvent> onAction) {
        Button btn = new Button(text);
        btn.getStyleClass().addAll("btn", "btn-danger");
        btn.setOnAction(onAction);
        return btn;
    }

    public static Button icon(String svgPath, String tooltip, EventHandler<ActionEvent> onAction) {
        Button btn = new Button();
        btn.getStyleClass().addAll("btn-icon-quiet", "toolbar-icon-btn");
        btn.setGraphic(Ui.icon(svgPath, 15));
        if (tooltip != null && !tooltip.isBlank()) {
            btn.setTooltip(new Tooltip(tooltip));
        }
        btn.setOnAction(onAction);
        return btn;
    }

    public static Button iconDanger(String svgPath, String tooltip, EventHandler<ActionEvent> onAction) {
        Button btn = new Button();
        btn.getStyleClass().addAll("btn-icon-quiet", "btn-icon-danger", "toolbar-icon-btn");
        btn.setGraphic(Ui.icon(svgPath, 15));
        if (tooltip != null && !tooltip.isBlank()) {
            btn.setTooltip(new Tooltip(tooltip));
        }
        btn.setOnAction(onAction);
        return btn;
    }
}
