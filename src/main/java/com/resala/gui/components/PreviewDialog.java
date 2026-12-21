package com.resala.gui.components;

import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.util.function.Consumer;

// Small read-only text popup used by receipts, statements and reports.
public final class PreviewDialog {

    private PreviewDialog() {}

    /** Shows the preview in the window's in-app overlay (the scene property set by MainWindow). */
    public static void show(Stage stage, String title, String text) {
        Object overlay = stage == null || stage.getScene() == null ? null
            : stage.getScene().getProperties().get(ModalOverlay.OVERLAY_PROPERTY);
        show(stage, overlay instanceof StackPane p ? p : null, title, text);
    }

    public static void show(Stage stage, StackPane overlay, String title, String text) {
        if (overlay != null) {
            ModalOverlay.show(stage, overlay, new ModalOverlay.ModalCard<Void>() {
                private Consumer<Void> closeCallback;

                @Override
                public Node getNode() {
                    VBox card = new VBox();
                    card.getStyleClass().add("modal-card");
                    card.setMaxWidth(700);
                    card.setMinWidth(560);
                    card.setMaxHeight(Region.USE_PREF_SIZE);   // as tall as the text needs, no empty space below

                    HBox header = new HBox();
                    header.getStyleClass().add("modal-header");
                    header.setAlignment(Pos.CENTER_LEFT);

                    Label titleLabel = new Label(title);
                    titleLabel.getStyleClass().add("modal-title");

                    Region spacer = new Region();
                    HBox.setHgrow(spacer, Priority.ALWAYS);

                    Button closeBtn = new Button("✕");
                    closeBtn.getStyleClass().add("modal-close-btn");
                    closeBtn.setOnAction(e -> {
                        if (closeCallback != null) closeCallback.accept(null);
                    });
                    header.getChildren().addAll(titleLabel, spacer, closeBtn);

                    VBox body = new VBox(10);
                    body.getStyleClass().add("modal-body");

                    TextArea area = new TextArea(text);
                    area.setEditable(false);
                    area.setWrapText(true);
                    area.getStyleClass().add("preview-area");
                    // a certificate needs a few lines, a report many: the box fits the text and long ones scroll
                    area.setPrefRowCount(Math.min(20, Math.max(4, text.split("\n").length + 1)));
                    VBox.setVgrow(area, Priority.ALWAYS);

                    body.getChildren().add(area);

                    HBox footer = new HBox(8);
                    footer.getStyleClass().add("modal-footer");
                    footer.setAlignment(Pos.CENTER_RIGHT);

                    Button doneBtn = new Button("Close");
                    doneBtn.getStyleClass().addAll("btn", "btn-ghost");
                    doneBtn.setOnAction(e -> {
                        if (closeCallback != null) closeCallback.accept(null);
                    });
                    footer.getChildren().add(doneBtn);

                    card.getChildren().addAll(header, body, footer);
                    return card;
                }

                @Override
                public void setCloseHandler(Consumer<Void> closeCallback) {
                    this.closeCallback = closeCallback;
                }
            });
            return;
        }

        Dialog<Void> dialog = new Dialog<>();
        if (stage != null) {
            dialog.initOwner(stage);
        }
        dialog.setTitle(title);
        dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        TextArea area = new TextArea(text);
        area.setEditable(false);
        area.setWrapText(true);
        area.setPrefRowCount(16);
        dialog.getDialogPane().setContent(area);
        dialog.showAndWait();
    }
}
