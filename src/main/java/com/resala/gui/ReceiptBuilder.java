package com.resala.gui;

import com.resala.controller.DonationActions;
import com.resala.donation.Donation;
import com.resala.gui.components.ModalOverlay;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.function.Consumer;

// shows the receipt, you can add the tax and thank you parts
public class ReceiptBuilder implements ModalOverlay.ModalCard<Void> {

    private final Ui ui;
    private final DonationActions donations;
    private final Donation donation;
    private final CheckBox tax = new CheckBox("Tax section  (TaxReceiptDecorator)");
    private final CheckBox thanks = new CheckBox("Thank-you note  (ThankYouReceiptDecorator)");
    private final Label layers = new Label();
    private final TextArea text = new TextArea();
    private Consumer<Void> closeCallback;

    public ReceiptBuilder(Ui ui, DonationActions donations, Donation donation, boolean withTax, boolean withThanks) {
        this.ui = ui;
        this.donations = donations;
        this.donation = donation;
        tax.setSelected(withTax);
        thanks.setSelected(withThanks);
    }

    public static void open(Ui ui, DonationActions donations, Donation donation, boolean withTax, boolean withThanks) {
        ui.showModal(new ReceiptBuilder(ui, donations, donation, withTax, withThanks));
    }

    @Override
    public Node getNode() {
        VBox card = new VBox();
        card.getStyleClass().add("modal-card");
        card.setMaxWidth(580);
        card.setMinWidth(500);
        card.setMaxHeight(Region.USE_PREF_SIZE);

        Label title = new Label("Receipt for " + Ui.describe(donation));
        title.getStyleClass().add("modal-title");
        title.setWrapText(true);
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        Button closeX = new Button("✕");
        closeX.getStyleClass().add("modal-close-btn");
        closeX.setOnAction(e -> close());
        HBox header = new HBox(title, spacer, closeX);
        header.getStyleClass().add("modal-header");
        header.setAlignment(Pos.CENTER_LEFT);

        tax.setOnAction(e -> rebuild());
        thanks.setOnAction(e -> rebuild());
        layers.getStyleClass().add("receipt-layers");
        layers.setWrapText(true);
        text.setEditable(false);
        text.setWrapText(true);
        text.getStyleClass().add("preview-area");
        text.setPrefRowCount(16);
        VBox.setVgrow(text, Priority.ALWAYS);

        VBox body = new VBox(10, new VBox(6, tax, thanks), layers, text);
        body.getStyleClass().add("modal-body");

        Button done = new Button("Close");
        done.getStyleClass().addAll("btn", "btn-ghost");
        done.setOnAction(e -> close());
        HBox footer = new HBox(8, done);
        footer.getStyleClass().add("modal-footer");
        footer.setAlignment(Pos.CENTER_RIGHT);

        card.getChildren().addAll(header, body, footer);
        rebuild();
        return card;
    }

    private void rebuild() {
        String receipt = ui.ask(() -> donations.receipt(donation.getId(), tax.isSelected(), thanks.isSelected()));
        text.setText(receipt == null ? "" : receipt);
        String chain = "BasicReceipt";
        if (tax.isSelected()) {
            chain = "TaxReceiptDecorator( " + chain + " )";
        }
        if (thanks.isSelected()) {
            chain = "ThankYouReceiptDecorator( " + chain + " )";
        }
        layers.setText("Layers: " + chain);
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
