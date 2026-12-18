package com.resala.gui;

import com.resala.gui.components.ModalOverlay;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.function.Consumer;

/**
 * Shows the Command pattern's undo stack (newest first) and undoes from the top,
 * like Head First's RemoteControl with an undo button.
 */
public class UndoWindow implements ModalOverlay.ModalCard<Void> {

    private final Ui ui;
    private final VBox stack = new VBox(6);
    private final Button undoLast = new Button("Undo last");
    private Consumer<Void> closeCallback;

    public UndoWindow(Ui ui) {
        this.ui = ui;
    }

    public static void open(Ui ui) {
        ui.showModal(new UndoWindow(ui));
    }

    @Override
    public Node getNode() {
        VBox card = new VBox();
        card.getStyleClass().add("modal-card");
        card.setMaxWidth(500);
        card.setMinWidth(440);
        card.setMaxHeight(Region.USE_PREF_SIZE);

        Label title = new Label("Undo history");
        title.getStyleClass().add("modal-title");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        Button closeX = new Button("✕");
        closeX.getStyleClass().add("modal-close-btn");
        closeX.setOnAction(e -> close());
        HBox header = new HBox(title, spacer, closeX);
        header.getStyleClass().add("modal-header");
        header.setAlignment(Pos.CENTER_LEFT);

        Label hint = new Label("CommandManager keeps each command on a stack. Undo always takes the newest one "
            + "and calls its undo(). Payments and sent messages are not commands, so they never appear here.");
        hint.getStyleClass().add("section-subtitle");
        hint.setWrapText(true);
        VBox body = new VBox(12, hint, stack);
        body.getStyleClass().add("modal-body");

        Button done = new Button("Close");
        done.getStyleClass().addAll("btn", "btn-ghost");
        done.setOnAction(e -> close());
        undoLast.getStyleClass().addAll("btn", "btn-primary");
        undoLast.setOnAction(e -> undo());
        HBox footer = new HBox(8, done, undoLast);
        footer.getStyleClass().add("modal-footer");
        footer.setAlignment(Pos.CENTER_RIGHT);

        card.getChildren().addAll(header, body, footer);
        showStack();
        return card;
    }

    private void showStack() {
        List<String> commands = ui.list("undoHistory");
        stack.getChildren().clear();
        for (int i = 0; i < commands.size(); i++) {
            Label row = new Label((i == 0 ? "Next  ·  " : "") + commands.get(i));
            row.getStyleClass().addAll("undo-row", i == 0 ? "undo-row-next" : "undo-row-later");
            row.setMaxWidth(Double.MAX_VALUE);
            stack.getChildren().add(row);
        }
        if (commands.isEmpty()) {
            stack.getChildren().add(new Label("Nothing to undo."));
        }
        undoLast.setDisable(commands.isEmpty());
    }

    /** Undoes the newest command and stays open, so several can be undone in a row. */
    private void undo() {
        String undone = ui.ask("undo");
        if (undone != null) {
            ui.ok("Undone: " + undone);
        }
        showStack();
    }

    private void close() {
        if (closeCallback != null) {
            closeCallback.accept(null);
        }
    }

    @Override
    public void setCloseHandler(Consumer<Void> closeCallback) {
        this.closeCallback = closeCallback;
    }
}
