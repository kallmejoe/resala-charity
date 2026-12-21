package com.resala.gui.components;

import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.Consumer;
import java.util.function.Function;

public final class FormDialog {

    private FormDialog() {}

    public record Field(String key, String label, Type type, boolean required, Object... options) {}

    /**
     * WHOLE is a whole number; its options are (initial value, smallest allowed, largest allowed),
     * e.g. field("rating", "Rating", Type.WHOLE, true, "4", 1, 5). The limits may be left out.
     * CHOICES is a set of check boxes (pick any number); its options are (all choices, the ones ticked at first),
     * and its value is the list of ticked choices.
     */
    public enum Type {
        TEXT, PASSWORD, NUMBER, WHOLE, COMBO, DATE, TEXTAREA, CHECKBOX, CHOICES
    }

    public static Optional<Map<String, Object>> show(Window owner, String title, List<Field> fields) {
        return show(owner, title, fields, null);
    }

    /**
     * A form that saves itself: Save calls {@code save} with the typed values. It returns null when it worked
     * (the form closes) or an error message, which is shown inside the form so nothing typed is lost.
     * Returns true when the values were saved.
     */
    public static boolean showAndSave(Window owner, String title, List<Field> fields, Function<Map<String, Object>, String> save) {
        return show(owner, title, fields, save).isPresent();
    }

    private static Optional<Map<String, Object>> show(Window owner, String title, List<Field> fields,
                                                     Function<Map<String, Object>, String> save) {
        Optional<Map<String, Object>> result;
        if (owner instanceof Stage stage && stage.getScene() != null
                && stage.getScene().getProperties().get(ModalOverlay.OVERLAY_PROPERTY) instanceof StackPane overlay) {
            result = showInAppModal(stage, overlay, title, fields, save);
        } else {
            result = showFallbackDialog(owner, title, fields, save);
        }
        // Esc / backdrop dismiss in ModalOverlay yields null; callers expect a non-null Optional.
        return result == null ? Optional.empty() : result;
    }

    private static Optional<Map<String, Object>> showInAppModal(Stage stage, StackPane overlay, String title, List<Field> fields,
                                                                Function<Map<String, Object>, String> save) {
        return ModalOverlay.show(stage, overlay, new ModalOverlay.ModalCard<>() {
            private Consumer<Optional<Map<String, Object>>> closeCallback;
            private Node firstControl;
            private final Map<String, Node> controls = new LinkedHashMap<>();
            private final Label saveError = new Label();

            @Override
            public Node getNode() {
                VBox card = new VBox();
                card.getStyleClass().add("modal-card");
                card.setMaxWidth(520);
                card.setMinWidth(460);

                double maxH = 580;
                if (stage != null && stage.getHeight() > 200) {
                    maxH = Math.min(620, stage.getHeight() * 0.85);
                }
                card.setMaxHeight(Region.USE_PREF_SIZE);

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
                    if (closeCallback != null) closeCallback.accept(Optional.empty());
                });

                header.getChildren().addAll(titleLabel, spacer, closeBtn);

                VBox formBox = new VBox(14);
                formBox.getStyleClass().add("modal-body");

                // Filled when saving fails, e.g. "already received Food in the last 30 days".
                saveError.getStyleClass().addAll("auth-banner", "auth-banner-error");
                saveError.setWrapText(true);
                saveError.setMaxWidth(Double.MAX_VALUE);
                saveError.setVisible(false);
                saveError.setManaged(false);
                formBox.getChildren().add(saveError);

                for (Field field : fields) {
                    Node control = createControl(field);
                    if (firstControl == null && !(control instanceof CheckBox)) {
                        firstControl = control;
                    }

                    if (control instanceof Region r) {
                        r.setMaxWidth(Double.MAX_VALUE);
                    }
                    if (control instanceof TextField tf) {
                        tf.getStyleClass().add("input");

                        tf.setOnKeyPressed(ke -> {
                            if (ke.getCode() == KeyCode.ENTER) {
                                submit();
                            }
                        });
                    }

                    VBox fieldBox = new VBox(5);
                    fieldBox.getStyleClass().add("dialog-form-field");

                    if (field.type() == Type.CHECKBOX) {
                        fieldBox.getChildren().add(control);
                    } else {
                        HBox labelBox = new HBox(4);
                        labelBox.setAlignment(Pos.CENTER_LEFT);

                        Label label = new Label(field.label());
                        label.getStyleClass().add("dialog-field-label");
                        labelBox.getChildren().add(label);

                        if (field.required()) {
                            Label req = new Label("*");
                            req.getStyleClass().add("dialog-required-mark");
                            labelBox.getChildren().add(req);
                        }
                        fieldBox.getChildren().addAll(labelBox, control);
                    }

                    formBox.getChildren().add(fieldBox);
                    controls.put(field.key(), control);
                }

                ScrollPane scroll = new ScrollPane(formBox);
                scroll.getStyleClass().add("modal-scroll");
                scroll.setFitToWidth(true);
                scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
                scroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
                scroll.setMaxHeight(Math.max(220, maxH - 120));

                HBox footer = new HBox(8);
                footer.getStyleClass().add("modal-footer");
                footer.setAlignment(Pos.CENTER_RIGHT);

                Region footerSpacer = new Region();
                HBox.setHgrow(footerSpacer, Priority.ALWAYS);

                Button cancelBtn = new Button("Cancel");
                cancelBtn.getStyleClass().addAll("btn", "btn-ghost");
                cancelBtn.setOnAction(e -> {
                    if (closeCallback != null) closeCallback.accept(Optional.empty());
                });

                Button submitBtn = new Button(submitButtonLabel(title));
                submitBtn.getStyleClass().addAll("btn", "btn-primary");
                submitBtn.setOnAction(e -> submit());

                footer.getChildren().addAll(footerSpacer, cancelBtn, submitBtn);
                card.getChildren().addAll(header, scroll, footer);
                return card;
            }

            private void submit() {
                if (!validate(fields, controls)) {
                    return;
                }
                Map<String, Object> data = new LinkedHashMap<>();
                for (Field f : fields) {
                    data.put(f.key(), extractValue(f, controls.get(f.key())));
                }
                if (save != null) {
                    String error = save.apply(data);
                    if (error != null) {
                        saveError.setText(error);   // stay open: the user fixes the value and tries again
                        saveError.setVisible(true);
                        saveError.setManaged(true);
                        return;
                    }
                }
                if (closeCallback != null) {
                    closeCallback.accept(Optional.of(data));
                }
            }

            @Override
            public void setCloseHandler(Consumer<Optional<Map<String, Object>>> closeCallback) {
                this.closeCallback = closeCallback;
            }

            @Override
            public void onOpened() {
                if (firstControl != null) {
                    firstControl.requestFocus();
                }
            }
        });
    }

    private static Optional<Map<String, Object>> showFallbackDialog(Window owner, String title, List<Field> fields,
                                                                    Function<Map<String, Object>, String> save) {
        Dialog<Map<String, Object>> dialog = new Dialog<>();
        dialog.initOwner(owner);
        dialog.setTitle(title);
        dialog.setHeaderText(null);
        dialog.setGraphic(null);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        dialog.getDialogPane().getStylesheets().add(FormDialog.class.getResource("/styles.css").toExternalForm());

        VBox formBox = new VBox(14);
        Map<String, Node> controls = new LinkedHashMap<>();
        for (Field f : fields) {
            Node c = createControl(f);
            formBox.getChildren().addAll(new Label(f.label()), c);
            controls.put(f.key(), c);
        }
        dialog.getDialogPane().setContent(formBox);
        dialog.setResultConverter(btn -> {
            if (btn == ButtonType.OK) {
                Map<String, Object> data = new LinkedHashMap<>();
                for (Field f : fields) data.put(f.key(), extractValue(f, controls.get(f.key())));
                return data;
            }
            return null;
        });
        Optional<Map<String, Object>> result = dialog.showAndWait();
        if (result.isPresent() && save != null) {
            String error = save.apply(result.get());
            if (error != null) {
                Alert alert = new Alert(Alert.AlertType.ERROR, error, ButtonType.OK);
                alert.initOwner(owner);
                alert.showAndWait();
                return Optional.empty();
            }
        }
        return result;
    }

    private static Node createControl(Field field) {
        return switch (field.type()) {
            case TEXT -> {
                TextField tf = new TextField();
                if (field.options().length > 0 && field.options()[0] instanceof String init) {
                    tf.setText(init);
                }
                yield tf;
            }
            case PASSWORD -> {
                PasswordField pf = new PasswordField();
                if (field.options().length > 0 && field.options()[0] instanceof String prompt) {
                    pf.setPromptText(prompt);
                }
                yield pf;
            }
            case NUMBER, WHOLE -> {
                TextField tf = new TextField();
                tf.setPromptText("0");
                if (field.options().length > 0 && field.options()[0] != null) {
                    tf.setText(field.options()[0].toString());
                }
                yield tf;
            }
            case COMBO -> {
                ComboBox<String> cb = new ComboBox<>();
                com.resala.gui.Ui.attachDarkPopupSync(cb);
                Object[] opts = field.options();
                String initialSelection = null;

                if (opts.length > 0 && (opts[0] instanceof Collection<?> || opts[0] instanceof Object[])) {
                    addComboItems(cb, opts[0]);
                    if (opts.length >= 2 && opts[1] instanceof String init && !init.isBlank()) {
                        initialSelection = init;
                    }
                } else {
                    for (Object opt : opts) {
                        addComboItems(cb, opt);
                    }
                }

                if (!field.required()) {
                    cb.getItems().add(0, "");
                    cb.setPromptText("None (optional)");
                    cb.setCellFactory(lv -> new ListCell<>() {
                        @Override
                        protected void updateItem(String item, boolean empty) {
                            super.updateItem(item, empty);
                            setText(empty ? null : (item == null || item.isEmpty() ? "None (optional)" : item));
                        }
                    });
                    cb.setButtonCell(new ListCell<>() {
                        @Override
                        protected void updateItem(String item, boolean empty) {
                            super.updateItem(item, empty);
                            setText((empty || item == null || item.isEmpty()) ? "None (optional)" : item);
                        }
                    });
                }

                if (initialSelection != null && cb.getItems().contains(initialSelection)) {
                    cb.getSelectionModel().select(initialSelection);
                } else if (field.required() && !cb.getItems().isEmpty()) {
                    cb.getSelectionModel().selectFirst();
                }
                yield cb;
            }
            case DATE -> {
                DatePicker dp = new DatePicker();
                com.resala.gui.Ui.attachDarkPopupSync(dp);
                dp.setPromptText("YYYY-MM-DD");
                if (field.options().length > 0 && field.options()[0] != null) {
                    if (field.options()[0] instanceof LocalDate ld) {
                        dp.setValue(ld);
                    } else {
                        try {
                            dp.setValue(LocalDate.parse(field.options()[0].toString()));
                        } catch (Exception ignored) {}
                    }
                }
                yield dp;
            }
            case TEXTAREA -> {
                TextArea ta = new TextArea();
                ta.setPrefRowCount(3);
                ta.setWrapText(true);
                if (field.options().length > 0 && field.options()[0] != null) {
                    ta.setText(field.options()[0].toString());
                }
                yield ta;
            }
            case CHOICES -> {
                FlowPane boxes = new FlowPane(14, 8);
                Object[] opts = field.options();
                Collection<?> all = opts.length > 0 && opts[0] instanceof Collection<?> c ? c : List.of();
                Collection<?> ticked = opts.length > 1 && opts[1] instanceof Collection<?> c ? c : List.of();
                for (Object choice : all) {
                    CheckBox box = new CheckBox(choice.toString());
                    box.setSelected(ticked.contains(choice.toString()));
                    boxes.getChildren().add(box);
                }
                yield boxes;
            }
            case CHECKBOX -> {
                CheckBox cb = new CheckBox();
                if (field.options().length > 0 && field.options()[0] instanceof String label) {
                    cb.setText(label);
                }
                if (field.options().length >= 2 && field.options()[1] instanceof Boolean checked) {
                    cb.setSelected(checked);
                }
                yield cb;
            }
        };
    }

    private static boolean validate(List<Field> fields, Map<String, Node> controls) {
        for (Field field : fields) {
            Node control = controls.get(field.key());
            if (field.required() && field.type() == Type.CHOICES) {
                if (((List<?>) extractValue(field, control)).isEmpty()) {
                    showValidationError(control, "Tick at least one: " + field.label());
                    return false;
                }
                continue;
            }
            if (field.required()) {
                Object val = extractValue(field, control);
                String value = val != null ? val.toString().trim() : "";
                if (value.isEmpty()) {
                    showValidationError(control, field.label() + " is required");
                    return false;
                }
            }
            if (field.type() == Type.NUMBER) {
                TextField tf = (TextField) control;
                if (!tf.getText().isBlank()) {
                    try {
                        Double.parseDouble(tf.getText().trim());
                    } catch (NumberFormatException ex) {
                        showValidationError(control, field.label() + " must be a number");
                        return false;
                    }
                }
            }
            if (field.type() == Type.WHOLE) {
                String problem = wholeNumberProblem(field, ((TextField) control).getText().trim());
                if (problem != null) {
                    showValidationError(control, problem);
                    return false;
                }
            }
        }
        return true;
    }

    /** Null when the text is fine for a WHOLE field, otherwise what is wrong with it. */
    static String wholeNumberProblem(Field field, String text) {
        if (text.isEmpty()) {
            return null; // an empty optional field; "required" is checked before
        }
        int value;
        try {
            value = Integer.parseInt(text);
        } catch (NumberFormatException ex) {
            return field.label() + " must be a whole number";
        }
        Object[] options = field.options();
        Integer min = options.length > 1 && options[1] instanceof Integer m ? m : null;
        Integer max = options.length > 2 && options[2] instanceof Integer m ? m : null;
        if (min != null && max != null && (value < min || value > max)) {
            return field.label() + " must be between " + min + " and " + max;
        }
        if (min != null && value < min) {
            return field.label() + " must be at least " + min;
        }
        return null;
    }

    private static void showValidationError(Node control, String message) {
        if (control instanceof Control c) {
            c.getStyleClass().add("input-error");
        }
        Tooltip tooltip = new Tooltip(message);
        Tooltip.install(control, tooltip);
        try {
            tooltip.show(control, control.localToScreen(0, 0).getX(), control.localToScreen(0, 0).getY());
        } catch (Exception ignored) {}
        control.focusedProperty().addListener((obs, old, focused) -> {
            if (focused) {
                if (control instanceof Control c) {
                    c.getStyleClass().remove("input-error");
                }
                Tooltip.uninstall(control, tooltip);
            }
        });
    }

    private static Object extractValue(Field field, Node control) {
        if (control == null) return null;
        return switch (field.type()) {
            case TEXT, PASSWORD, NUMBER, WHOLE -> ((TextField) control).getText().trim();
            case COMBO -> {
                @SuppressWarnings("unchecked")
                ComboBox<String> cb = (ComboBox<String>) control;
                String val = cb.getValue();
                yield (val == null || val.isBlank()) ? null : val;
            }
            case DATE -> {
                DatePicker dp = (DatePicker) control;
                LocalDate date = dp.getValue();
                yield date != null ? date.format(DateTimeFormatter.ISO_LOCAL_DATE) : "";
            }
            case TEXTAREA -> ((TextArea) control).getText().trim();
            case CHECKBOX -> ((CheckBox) control).isSelected();
            case CHOICES -> {
                List<String> ticked = new ArrayList<>();
                for (Node child : ((FlowPane) control).getChildren()) {
                    if (child instanceof CheckBox box && box.isSelected()) {
                        ticked.add(box.getText());
                    }
                }
                yield ticked;
            }
        };
    }

    private static void addComboItems(ComboBox<String> cb, Object opt) {
        if (opt instanceof Object[] arr) {
            for (Object item : arr) {
                if (item != null) cb.getItems().add(item.toString());
            }
        } else if (opt instanceof Collection<?> col) {
            for (Object item : col) {
                if (item != null) cb.getItems().add(item.toString());
            }
        } else if (opt != null) {
            cb.getItems().add(opt.toString());
        }
    }

    private static String submitButtonLabel(String title) {
        if (title == null || title.isBlank()) {
            return "Confirm";
        }
        if (title.contains("Card Details") || title.contains("Wallet Details")) {
            return "Continue";
        }
        if (title.startsWith("Add ") || title.startsWith("Create ")) {
            return title;
        }
        if (title.startsWith("Edit ") || title.startsWith("Update ")) {
            return "Save";
        }
        if (title.startsWith("Register")) {
            return "Register";
        }
        if (title.startsWith("Reschedule")) {
            return "Reschedule";
        }
        if (title.startsWith("Donate")) {
            return "Donate";
        }
        if (title.startsWith("Pay ")) {
            return "Pay";
        }
        if (title.startsWith("Send ")) {
            return "Send";
        }
        if (title.startsWith("Become ")) {
            return "Join as Volunteer";
        }
        return "Confirm";
    }
}
