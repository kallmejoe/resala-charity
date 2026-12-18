package com.resala.gui;

import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.Map;

/** The side card that shows PatternXray's steps for the last action. Open and close it with Ctrl+Shift+X. */
public class PatternXrayPanel extends VBox {

    private final Label heading = new Label("Pattern X-ray");
    private final Label lastAction = new Label("Do something, e.g. record a donation, to see which patterns run.");
    private final VBox steps = new VBox(10);

    public PatternXrayPanel() {
        super(12);
        getStyleClass().add("xray-card");
        setMaxWidth(360);
        setPrefWidth(360);
        setMaxHeight(Region.USE_PREF_SIZE);

        heading.getStyleClass().add("xray-title");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        Button close = new Button("✕");
        close.getStyleClass().add("modal-close-btn");
        close.setOnAction(e -> toggle());
        HBox top = new HBox(heading, spacer, close);
        top.setAlignment(Pos.CENTER_LEFT);

        lastAction.getStyleClass().add("xray-subtitle");
        lastAction.setWrapText(true);

        Label hint = new Label("Ctrl+Shift+X shows or hides this panel");
        hint.getStyleClass().add("xray-hint");

        getChildren().addAll(top, lastAction, steps, hint);
        setVisible(false);
        setManaged(false);
    }

    public void toggle() {
        boolean show = !isVisible();
        setVisible(show);
        setManaged(show);
    }

    /** Called after every action that worked; actions that only load a list are ignored. */
    public void record(String action, Map<String, Object> input) {
        List<String[]> found = PatternXray.stepsFor(action, input);
        if (found == null) {
            return;
        }
        lastAction.setText("Last action: " + PatternXray.titleOf(action));
        steps.getChildren().clear();
        int number = 1;
        for (String[] step : found) {
            Label tag = new Label(number + ". " + step[0]);
            tag.getStyleClass().add("xray-tag");
            tag.setMinWidth(Region.USE_PREF_SIZE);
            Label text = new Label(step[1]);
            text.getStyleClass().add("xray-step");
            text.setWrapText(true);
            VBox row = new VBox(4, tag, text);
            steps.getChildren().add(row);
            number++;
        }
    }
}
