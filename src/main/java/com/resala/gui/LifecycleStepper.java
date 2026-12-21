package com.resala.gui;

import com.resala.event.Event;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

/**
 * Shows where the selected event is in its life: Planned -> Open -> Ongoing -> Completed.
 * The current step is the Event's current State object (Event.getStatus() asks it for its name).
 */
public class LifecycleStepper extends VBox {

    private static final String[] STATES = {"PLANNED", "OPEN", "ONGOING", "COMPLETED"};
    private static final String[] NEXT_BUTTON = {"Open registration", "Start event", "Complete event", ""};

    private final HBox steps = new HBox(8);
    private final Label caption = new Label();

    public LifecycleStepper() {
        super(10);
        getStyleClass().addAll("card", "lifecycle-card");
        Label title = new Label("Lifecycle (State pattern)");
        title.getStyleClass().add("section-title");
        steps.setAlignment(Pos.CENTER_LEFT);
        caption.getStyleClass().add("section-subtitle");
        caption.setWrapText(true);
        getChildren().addAll(title, steps, caption);
        show(null);
    }

    /** Redraws the steps for this event (or a hint when nothing is selected). */
    public void show(Event event) {
        steps.getChildren().clear();
        int current = -1;
        if (event != null) {
            for (int i = 0; i < STATES.length; i++) {
                if (STATES[i].equals(event.getStatus())) {
                    current = i;
                }
            }
        }
        for (int i = 0; i < STATES.length; i++) {
            if (i > 0) {
                Label arrow = new Label("→");
                arrow.getStyleClass().add("lifecycle-arrow");
                steps.getChildren().add(arrow);
            }
            Label step = new Label(niceName(STATES[i]));
            step.getStyleClass().add("lifecycle-step");
            if (i < current) {
                step.getStyleClass().add("lifecycle-done");
            } else if (i == current) {
                step.getStyleClass().add("lifecycle-current");
            }
            steps.getChildren().add(step);
        }
        if (event == null) {
            caption.setText("Select an event to see where it is in its life.");
        } else if (current == STATES.length - 1) {
            caption.setText(event.getTitle() + " is completed: CompletedState refuses every further step.");
        } else {
            caption.setText(event.getTitle() + " is in " + niceName(STATES[current]) + "State. Next step: \""
                + NEXT_BUTTON[current] + "\". Any other step is refused by the state object.");
        }
    }

    private static String niceName(String state) {
        return state.charAt(0) + state.substring(1).toLowerCase();
    }
}
