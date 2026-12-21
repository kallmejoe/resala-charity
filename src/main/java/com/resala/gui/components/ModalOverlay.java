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
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

public final class ModalOverlay {

    public static final String OVERLAY_PROPERTY = "resala.modalOverlay";

    /** How many modals are open right now. A second modal would evict the first card and its
     *  nested event loop would never exit, freezing the whole window — so nesting is refused. */
    private static final AtomicInteger openModals = new AtomicInteger();

    private ModalOverlay() {}

    public interface ModalCard<T> {
        Node getNode();
        void setCloseHandler(Consumer<T> closeCallback);
        default void onOpened() {}
    }


    @SuppressWarnings("unchecked")
    public static <T> T show(Stage stage, StackPane overlay, ModalCard<T> card) {
        if (overlay == null) return null;
        if (openModals.get() > 0) {
            // A second modal would evict the first card, whose nested event loop could then
            // never exit. Refuse instead of freezing the window.
            throw new IllegalStateException("A modal is already open; modals do not nest.");
        }
        openModals.incrementAndGet();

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
            openModals.decrementAndGet();
            overlay.setVisible(false);
            overlay.setManaged(false);
            overlay.getChildren().clear();

            if (stage != null && stage.getScene() != null && escHandlerRef[0] != null) {
                stage.getScene().removeEventFilter(KeyEvent.KEY_PRESSED, escHandlerRef[0]);
            }
            Platform.exitNestedEventLoop(loopKey, resultRef.get());
        };

        // Closing the window while a modal is open must also leave the nested event loop,
        // otherwise the app hangs with the loop still entered.
        if (stage != null) {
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
