package com.resala.gui.components;

import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

// shows a popup inside the window
public final class ModalOverlay {

    public static final String OVERLAY_PROPERTY = "resala.modalOverlay";

    private static boolean modalOpen = false;

    private ModalOverlay() {}

    public interface ModalCard<T> {
        Node getNode();
        void setCloseHandler(Consumer<T> closeCallback);
        default void onOpened() {}
    }

    @SuppressWarnings("unchecked")
    public static <T> T show(Stage stage, StackPane overlay, ModalCard<T> card) {
        if (overlay == null) return null;
        // two popups at the same time would freeze the window
        if (modalOpen) {
            throw new IllegalStateException("A modal is already open; modals do not nest.");
        }
        modalOpen = true;

        String loopKey = "MODAL_" + UUID.randomUUID();
        AtomicReference<T> resultRef = new AtomicReference<>(null);
        AtomicBoolean closed = new AtomicBoolean(false);

        Region backdrop = new Region();
        backdrop.getStyleClass().add("modal-backdrop");
        backdrop.prefWidthProperty().bind(overlay.widthProperty());
        backdrop.prefHeightProperty().bind(overlay.heightProperty());

        Node cardNode = card.getNode();

        final javafx.event.EventHandler<KeyEvent>[] escHandlerRef = new javafx.event.EventHandler[1];

        Runnable dismiss = () -> {
            if (closed.getAndSet(true)) return;
            modalOpen = false;
            overlay.setVisible(false);
            overlay.setManaged(false);
            overlay.getChildren().clear();

            if (stage != null && stage.getScene() != null && escHandlerRef[0] != null) {
                stage.getScene().removeEventFilter(KeyEvent.KEY_PRESSED, escHandlerRef[0]);
            }
            Platform.exitNestedEventLoop(loopKey, resultRef.get());
        };

        if (stage != null) {
            // close the popup if the window closes
            stage.showingProperty().addListener((obs, wasShowing, isShowing) -> {
                if (!isShowing) dismiss.run();
            });
        }

        card.setCloseHandler(val -> {
            resultRef.set(val);
            dismiss.run();
        });

        backdrop.setOnMouseClicked(e -> {
            resultRef.set(null);
            dismiss.run();
        });

        escHandlerRef[0] = e -> {
            if (e.getCode() == KeyCode.ESCAPE) {
                e.consume();
                resultRef.set(null);
                dismiss.run();
            }
        };

        overlay.getChildren().setAll(backdrop, cardNode);
        StackPane.setAlignment(cardNode, Pos.CENTER);
        overlay.setVisible(true);
        overlay.setManaged(true);
        overlay.toFront();

        if (stage != null && stage.getScene() != null) {
            stage.getScene().addEventFilter(KeyEvent.KEY_PRESSED, escHandlerRef[0]);
        }

        Platform.runLater(card::onOpened);

        Object res = Platform.enterNestedEventLoop(loopKey);
        return (T) res;
    }
}
