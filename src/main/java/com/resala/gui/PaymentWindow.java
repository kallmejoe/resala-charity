package com.resala.gui;

import com.resala.donation.Donation;
import com.resala.gui.components.ModalOverlay;
import com.resala.payment.Payment;
import com.resala.payment.PaymentMethod;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.function.Consumer;

/**
 * Pay window that shows the Strategy pattern live: picking cash, card or wallet swaps the PaymentMethod,
 * and its own fee() and validate() update the total and the check of the typed details.
 */
public class PaymentWindow implements ModalOverlay.ModalCard<Payment> {

    private final Ui ui;
    private final Donation donation;
    private final List<PaymentMethod> methods;
    private final ToggleGroup choice = new ToggleGroup();
    private final Label detailsLabel = new Label();
    private final TextField details = new TextField();
    private final Label detailsCheck = new Label();
    private final Label total = new Label();
    private final Label error = new Label();
    private Consumer<Payment> closeCallback;

    public PaymentWindow(Ui ui, Donation donation, List<PaymentMethod> methods) {
        this.ui = ui;
        this.donation = donation;
        this.methods = methods;
    }

    /** Opens the window; returns the payment, or null if the user closed it. */
    public static Payment open(Ui ui, Donation donation, List<PaymentMethod> methods) {
        return ui.showModal(new PaymentWindow(ui, donation, methods));
    }

    @Override
    public Node getNode() {
        VBox card = new VBox();
        card.getStyleClass().add("modal-card");
        card.setMaxWidth(520);
        card.setMinWidth(460);
        card.setMaxHeight(Region.USE_PREF_SIZE);

        Label title = new Label("Pay " + Ui.money(donation.getAmount()));
        title.getStyleClass().add("modal-title");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        Button closeX = new Button("✕");
        closeX.getStyleClass().add("modal-close-btn");
        closeX.setOnAction(e -> close(null));
        HBox header = new HBox(title, spacer, closeX);
        header.getStyleClass().add("modal-header");
        header.setAlignment(Pos.CENTER_LEFT);

        HBox options = new HBox(16);
        for (PaymentMethod method : methods) {
            RadioButton option = new RadioButton(niceName(method));
            option.setUserData(method);
            option.setToggleGroup(choice);
            options.getChildren().add(option);
        }
        if (!options.getChildren().isEmpty()) {
            ((RadioButton) options.getChildren().get(0)).setSelected(true);
        }
        choice.selectedToggleProperty().addListener((obs, old, now) -> update());

        details.getStyleClass().add("input");
        details.textProperty().addListener((obs, old, now) -> {
            groupCardDigits();
            update();
        });
        detailsLabel.getStyleClass().add("dialog-field-label");
        detailsCheck.getStyleClass().add("payment-check");
        total.getStyleClass().add("payment-total");
        total.setWrapText(true);
        total.setMaxWidth(Double.MAX_VALUE);
        error.getStyleClass().addAll("auth-banner", "auth-banner-error");
        error.setWrapText(true);
        error.setMaxWidth(Double.MAX_VALUE);
        error.setVisible(false);
        error.setManaged(false);

        Label methodLabel = new Label("Pay with");
        methodLabel.getStyleClass().add("dialog-field-label");
        VBox body = new VBox(12, error, new VBox(6, methodLabel, options),
            new VBox(6, detailsLabel, details, detailsCheck), total);
        body.getStyleClass().add("modal-body");

        Button cancel = new Button("Cancel");
        cancel.getStyleClass().addAll("btn", "btn-ghost");
        cancel.setOnAction(e -> close(null));
        Button pay = new Button("Pay now");
        pay.getStyleClass().addAll("btn", "btn-primary");
        pay.setOnAction(e -> pay());
        HBox footer = new HBox(8, cancel, pay);
        footer.getStyleClass().add("modal-footer");
        footer.setAlignment(Pos.CENTER_RIGHT);

        card.getChildren().addAll(header, body, footer);
        update();
        return card;
    }

    private PaymentMethod chosen() {
        return choice.getSelectedToggle() == null ? null : (PaymentMethod) choice.getSelectedToggle().getUserData();
    }

    /** Shows the chosen strategy's fee and total, and whether the typed details pass its validate(). */
    private void update() {
        PaymentMethod method = chosen();
        if (method == null) {
            return;
        }
        String name = method.getName();
        boolean cash = name.equalsIgnoreCase("CASH");
        detailsLabel.setText(name.equalsIgnoreCase("CARD") ? "Card number (16 digits)" : "Wallet phone (01xxxxxxxxx)");
        details.setPromptText(name.equalsIgnoreCase("CARD") ? "1234 5678 9012 3456" : "01012345678");
        detailsLabel.setVisible(!cash);
        detailsLabel.setManaged(!cash);
        details.setVisible(!cash);
        details.setManaged(!cash);
        detailsCheck.setVisible(!cash && !details.getText().isBlank());
        detailsCheck.setManaged(!cash && !details.getText().isBlank());
        boolean ok = method.validate(details.getText());
        detailsCheck.setText(ok ? "✓ Looks right" : "✗ Not valid yet");
        detailsCheck.getStyleClass().removeAll("payment-check-ok", "payment-check-bad");
        detailsCheck.getStyleClass().add(ok ? "payment-check-ok" : "payment-check-bad");

        double fee = method.fee(donation.getAmount());
        total.setText(niceName(method) + " fee: " + Ui.money(fee)
            + "\nTotal charged: " + Ui.money(donation.getAmount() + fee));
    }

    /** "1234567812345678" becomes "1234 5678 1234 5678" while typing a card number. */
    private void groupCardDigits() {
        PaymentMethod method = chosen();
        if (method == null || !method.getName().equalsIgnoreCase("CARD")) {
            return;
        }
        String current = details.getText();
        String digits = current.replaceAll("[^0-9]", "");
        StringBuilder grouped = new StringBuilder();
        for (int i = 0; i < digits.length() && i < 16; i++) {
            if (i > 0 && i % 4 == 0) {
                grouped.append(' ');
            }
            grouped.append(digits.charAt(i));
        }
        if (grouped.toString().equals(current)) {
            return;
        }
        // Keep the caret where the user was typing: count the digits before it and map
        // that count into the grouped text, instead of always jumping to the end.
        int caret = details.getCaretPosition();
        int digitsBefore = 0;
        for (int i = 0; i < caret && i < current.length(); i++) {
            if (Character.isDigit(current.charAt(i))) {
                digitsBefore++;
            }
        }
        String text = grouped.toString();
        details.setText(text);
        int newCaret = 0;
        int seen = 0;
        while (newCaret < text.length() && seen < digitsBefore) {
            if (Character.isDigit(text.charAt(newCaret))) {
                seen++;
            }
            newCaret++;
        }
        details.positionCaret(newCaret);
    }

    private void pay() {
        PaymentMethod method = chosen();
        if (method == null) {
            return;
        }
        Payment payment = ui.askQuietly("pay", "donationId", donation.getId(), "method", method.getName(), "details", details.getText());
        if (payment == null) {
            error.setText(ui.lastError());
            error.setVisible(true);
            error.setManaged(true);
            return;
        }
        close(payment);
    }

    private void close(Payment payment) {
        if (closeCallback != null) {
            closeCallback.accept(payment);
        }
    }

    private static String niceName(PaymentMethod method) {
        String name = method.getName().toLowerCase();
        return Character.toUpperCase(name.charAt(0)) + name.substring(1);
    }

    @Override
    public void setCloseHandler(Consumer<Payment> closeCallback) {
        this.closeCallback = closeCallback;
    }
}
