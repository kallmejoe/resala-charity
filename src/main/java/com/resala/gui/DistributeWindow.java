package com.resala.gui;

import com.resala.admin.NeedType;
import com.resala.beneficiary.Beneficiary;
import com.resala.beneficiary.Distribution;
import com.resala.beneficiary.DistributionPolicy;
import com.resala.gui.components.ModalOverlay;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import static com.resala.gui.Ui.col;

/**
 * Distribute window that shows the Strategy pattern live: switching between the distribution policies
 * re-runs that policy's allocate() and shows who would get how many, before anything is saved.
 */
public class DistributeWindow implements ModalOverlay.ModalCard<Integer> {

    /** One row of the preview table. */
    public record Share(String name, int familySize, int needLevel, int gets) {}

    private final Ui ui;
    private final List<NeedType> needs;
    private final List<DistributionPolicy> policies;
    private final String currentPolicy;
    private final ComboBox<String> item = new ComboBox<>();
    private final TextField quantity = new TextField("10");
    private final ToggleGroup policy = new ToggleGroup();
    private final TableView<Share> preview;
    private final Label summary = new Label();
    private final Label error = new Label();
    private Consumer<Integer> closeCallback;

    public DistributeWindow(Ui ui, List<NeedType> needs, List<DistributionPolicy> policies, String currentPolicy) {
        this.ui = ui;
        this.needs = needs;
        this.policies = policies;
        this.currentPolicy = currentPolicy;
        this.preview = Ui.readOnlyTable(new ArrayList<Share>(), "Nobody to give to yet",
            col("Beneficiary", 170, Share::name),
            col("Family", 70, s -> String.valueOf(s.familySize())),
            col("Need", 60, s -> s.needLevel() + "/5"),
            col("Gets", 70, s -> String.valueOf(s.gets())));
    }

    /** Opens the window; returns how many beneficiaries got aid, or null if it was closed. */
    public static Integer open(Ui ui, List<NeedType> needs, List<DistributionPolicy> policies, String currentPolicy) {
        return ui.showModal(new DistributeWindow(ui, needs, policies, currentPolicy));
    }

    @Override
    public Node getNode() {
        VBox card = new VBox();
        card.getStyleClass().add("modal-card");
        card.setMaxWidth(560);
        card.setMinWidth(500);
        card.setMaxHeight(Region.USE_PREF_SIZE);

        Label title = new Label("Distribute aid");
        title.getStyleClass().add("modal-title");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        Button closeX = new Button("✕");
        closeX.getStyleClass().add("modal-close-btn");
        closeX.setOnAction(e -> close(null));
        HBox header = new HBox(title, spacer, closeX);
        header.getStyleClass().add("modal-header");
        header.setAlignment(Pos.CENTER_LEFT);

        Ui.attachDarkPopupSync(item);
        for (NeedType need : needs) {
            item.getItems().add(need.name());
        }
        item.getSelectionModel().select(firstItemSomeoneNeeds());
        item.setMaxWidth(Double.MAX_VALUE);
        quantity.getStyleClass().add("input");
        item.setOnAction(e -> update());
        quantity.textProperty().addListener((obs, old, now) -> update());

        HBox policyOptions = new HBox(16);
        for (DistributionPolicy p : policies) {
            RadioButton option = new RadioButton(p.getName());
            option.setToggleGroup(policy);
            option.setSelected(p.getName().equalsIgnoreCase(currentPolicy));
            policyOptions.getChildren().add(option);
        }
        if (policy.getSelectedToggle() == null && !policyOptions.getChildren().isEmpty()) {
            ((RadioButton) policyOptions.getChildren().get(0)).setSelected(true);
        }
        policy.selectedToggleProperty().addListener((obs, old, now) -> update());

        error.getStyleClass().addAll("auth-banner", "auth-banner-error");
        error.setWrapText(true);
        error.setMaxWidth(Double.MAX_VALUE);
        error.setVisible(false);
        error.setManaged(false);
        summary.getStyleClass().add("section-subtitle");
        summary.setWrapText(true);
        preview.setPrefHeight(220);

        VBox itemBox = new VBox(6, label("Kind of aid"), item);
        VBox quantityBox = new VBox(6, label("Total units"), quantity);
        HBox.setHgrow(itemBox, Priority.ALWAYS);
        VBox body = new VBox(12, error, new HBox(12, itemBox, quantityBox),
            new VBox(6, label("Split with (Strategy: DistributionPolicy)"), policyOptions), summary, preview);
        body.getStyleClass().add("modal-body");

        Button cancel = new Button("Cancel");
        cancel.getStyleClass().addAll("btn", "btn-ghost");
        cancel.setOnAction(e -> close(null));
        Button give = new Button("Distribute");
        give.getStyleClass().addAll("btn", "btn-primary");
        give.setOnAction(e -> distribute());
        HBox footer = new HBox(8, cancel, give);
        footer.getStyleClass().add("modal-footer");
        footer.setAlignment(Pos.CENTER_RIGHT);

        card.getChildren().addAll(header, body, footer);
        update();
        return card;
    }

    /** Starts on a kind of aid that someone can receive now, so the preview is not empty. */
    private String firstItemSomeoneNeeds() {
        for (String need : item.getItems()) {
            Map<Beneficiary, Integer> split = ui.askQuietly("previewDistribution", "item", need, "quantity", 1, "policy", currentPolicy);
            if (split != null && !split.isEmpty()) {
                return need;
            }
        }
        return item.getItems().isEmpty() ? null : item.getItems().get(0);
    }

    private String chosenPolicy() {
        return policy.getSelectedToggle() == null ? null : ((RadioButton) policy.getSelectedToggle()).getText();
    }

    private int typedQuantity() {
        try {
            return Integer.parseInt(quantity.getText().trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** Runs the chosen policy's allocate() on the people who may receive this aid now; nothing is saved. */
    private void update() {
        int units = typedQuantity();
        if (item.getValue() == null || chosenPolicy() == null || units <= 0) {
            preview.getItems().clear();
            summary.setText("Type how many units there are (a whole number above 0).");
            return;
        }
        Map<Beneficiary, Integer> split = ui.askQuietly("previewDistribution",
            "item", item.getValue(), "quantity", units, "policy", chosenPolicy());
        List<Share> rows = new ArrayList<>();
        int given = 0;
        if (split != null) {
            for (Map.Entry<Beneficiary, Integer> share : split.entrySet()) {
                Beneficiary b = share.getKey();
                rows.add(new Share(b.getName(), b.getFamilySize(), b.getNeedLevel(), share.getValue()));
                given += share.getValue();
            }
        }
        preview.getItems().setAll(rows);
        if (rows.isEmpty()) {
            summary.setText("Nobody needing " + item.getValue() + " can receive it now (each item at most once per 30 days).");
        } else {
            summary.setText(chosenPolicy() + " gives " + given + " of " + units + " units to " + rows.size() + " beneficiaries:");
        }
    }

    private void distribute() {
        if (!ui.run("setPolicy", "policy", chosenPolicy())) {
            return;
        }
        List<Distribution> given = ui.askQuietly("distribute", "item", item.getValue(), "quantity", quantity.getText());
        if (given == null) {
            error.setText(ui.lastError());
            error.setVisible(true);
            error.setManaged(true);
            return;
        }
        close(given.size());
    }

    private static Label label(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("dialog-field-label");
        return label;
    }

    private void close(Integer count) {
        if (closeCallback != null) {
            closeCallback.accept(count);
        }
    }

    @Override
    public void setCloseHandler(Consumer<Integer> closeCallback) {
        this.closeCallback = closeCallback;
    }
}
