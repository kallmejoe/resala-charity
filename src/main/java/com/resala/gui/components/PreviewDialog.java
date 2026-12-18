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
import javafx.stage.FileChooser;
import javafx.stage.Stage;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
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
                    card.setMaxWidth(560);
                    card.setMinWidth(480);
                    card.setMaxHeight(560);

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
                    VBox.setVgrow(area, Priority.ALWAYS);

                    body.getChildren().add(area);

                    HBox footer = new HBox(8);
                    footer.getStyleClass().add("modal-footer");
                    footer.setAlignment(Pos.CENTER_RIGHT);

                    Button saveBtn = new Button("Save as .txt");
                    saveBtn.getStyleClass().addAll("btn", "btn-ghost");
                    saveBtn.setOnAction(e -> saveAsText(stage, title, text, saveBtn));

                    Button doneBtn = new Button("Close");
                    doneBtn.getStyleClass().addAll("btn", "btn-ghost");
                    doneBtn.setOnAction(e -> {
                        if (closeCallback != null) closeCallback.accept(null);
                    });
                    footer.getChildren().addAll(saveBtn, doneBtn);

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

    /** Lets the user keep a report, statement or certificate as a text file. */
    private static void saveAsText(Stage stage, String title, String text, Button saveBtn) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Save " + title);
        chooser.setInitialFileName(title.toLowerCase().replaceAll("[^a-z0-9]+", "-") + ".txt");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Text file", "*.txt"));
        File file = chooser.showSaveDialog(stage);
        if (file == null) {
            return;
        }
        try {
            Files.writeString(file.toPath(), text);
            saveBtn.setText("Saved ✓");
        } catch (IOException ex) {
            saveBtn.setText("Could not save");
        }
    }
}
