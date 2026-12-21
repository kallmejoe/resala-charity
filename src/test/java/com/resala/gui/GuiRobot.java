package com.resala.gui;

import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.io.File;
import java.io.PrintWriter;
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

/**
 * Drives the real window like a person: runs on its own thread, and everything that touches JavaFX
 * goes through fx(...). Clicks are fired without waiting, because a click that opens a dialog only
 * returns when the dialog closes (the dialog runs a nested event loop).
 */
public class GuiRobot {

    final Stage stage;
    final File shots;
    final List<String> results = new ArrayList<>();
    final List<String> failures = new ArrayList<>();
    final Set<String> seenToasts = new LinkedHashSet<>();
    int shotNo = 0;
    String section = "";

    GuiRobot(Stage stage, File shots) {
        this.stage = stage;
        this.shots = shots;
        shots.mkdirs();
    }

    // ---------------------------------------------------------------- threads

    static <T> T fx(Callable<T> c) {
        FutureTask<T> task = new FutureTask<>(c);
        Platform.runLater(task);
        try {
            return task.get(15, TimeUnit.SECONDS);
        } catch (Exception e) {
            throw new RuntimeException("fx call failed: " + e, e);
        }
    }

    static void fxDo(Runnable r) {
        fx(() -> { r.run(); return null; });
    }

    static void pause(long ms) {
        try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }

    // ---------------------------------------------------------------- finding things

    static List<Node> all(Node n, List<Node> acc) {
        acc.add(n);
        if (n instanceof ScrollPane s && s.getContent() != null) all(s.getContent(), acc);
        if (n instanceof Parent p) for (Node c : p.getChildrenUnmodifiable()) all(c, acc);
        return acc;
    }

    static boolean shown(Node n) {
        for (Node x = n; x != null; x = x.getParent()) {
            if (!x.isVisible()) return false;
        }
        return n.getScene() != null;
    }

    List<Node> page() {
        return fx(() -> { stage.getScene().getRoot().applyCss(); stage.getScene().getRoot().layout(); return all(stage.getScene().getRoot(), new ArrayList<>()); });
    }

    /** The open dialog card on top, or null. */
    Node modal() {
        return fx(() -> {
            Node top = null;
            for (Node n : all(stage.getScene().getRoot(), new ArrayList<>())) {
                if (n.getStyleClass().contains("modal-card") && shown(n)) top = n;
            }
            return top;
        });
    }

    List<Node> scope() {
        Node m = modal();
        return m == null ? page() : fx(() -> all(m, new ArrayList<>()));
    }

    String modalTitle() {
        Node m = modal();
        if (m == null) return null;
        return fx(() -> {
            for (Node n : all(m, new ArrayList<>())) if (n instanceof Label l && l.getStyleClass().contains("modal-title")) return l.getText();
            return "";
        });
    }

    Button button(String text) {
        for (Node n : scope()) {
            if (n instanceof Button b && text.equals(b.getText()) && fx(() -> shown(b) && !b.isDisabled())) return b;
        }
        return null;
    }

    Button buttonByTooltip(String tip) {
        for (Node n : page()) {
            if (n instanceof Button b && b.getTooltip() != null && tip.equals(b.getTooltip().getText()) && fx(() -> shown(b))) return b;
        }
        return null;
    }

    boolean hasButton(String text) {
        return button(text) != null;
    }

    // ---------------------------------------------------------------- doing things

    /** Presses a button (in the open dialog if there is one) and waits a moment. */
    boolean click(String text) {
        Button b = button(text);
        if (b == null) {
            fail("button \"" + text + "\" not found" + (modal() != null ? " in dialog \"" + modalTitle() + "\"" : ""));
            return false;
        }
        Platform.runLater(b::fire);
        pause(650);
        return true;
    }

    boolean clickTooltip(String tip) {
        Button b = buttonByTooltip(tip);
        if (b == null) { fail("button with tooltip \"" + tip + "\" not found"); return false; }
        Platform.runLater(b::fire);
        pause(650);
        return true;
    }

    void clickNode(Node n) {
        Platform.runLater(() -> n.fireEvent(new MouseEvent(MouseEvent.MOUSE_CLICKED, 5, 5, 5, 5, MouseButton.PRIMARY, 1,
            false, false, false, false, true, false, false, true, false, false, null)));
        pause(650);
    }

    void nav(String page) {
        for (Node n : page()) {
            if (n instanceof Button b && b.getStyleClass().contains("nav-btn") && page.equals(b.getText())) {
                Platform.runLater(b::fire);
                pause(600);
                return;
            }
        }
        fail("menu entry " + page + " not found");
    }

    /** The control that belongs to the form label (a dialog-form-field box: label, then control). */
    Node field(String label) {
        Node m = modal();
        if (m == null) { fail("no dialog open to fill \"" + label + "\""); return null; }
        return fx(() -> {
            for (Node n : all(m, new ArrayList<>())) {
                if (n instanceof VBox box && box.getStyleClass().contains("dialog-form-field")) {
                    Node first = box.getChildren().get(0);
                    String text = null;
                    if (first instanceof Parent p) {
                        for (Node c : all(p, new ArrayList<>())) if (c instanceof Label l && l.getStyleClass().contains("dialog-field-label")) text = l.getText();
                    }
                    if (first instanceof CheckBox cb && label.equals(cb.getText())) return cb;
                    if (label.equals(text)) return box.getChildren().get(box.getChildren().size() - 1);
                }
            }
            return null;
        });
    }

    void type(String label, String value) {
        Node c = field(label);
        if (c == null) { fail("field \"" + label + "\" not found in \"" + modalTitle() + "\""); return; }
        fxDo(() -> {
            if (c instanceof TextInputControl t) t.setText(value);
            else if (c instanceof DatePicker d) d.setValue(LocalDate.parse(value));
        });
    }

    /** Picks the first choice of a drop-down that contains the text ("" = the empty "None" choice). */
    void choose(String label, String contains) {
        Node c = field(label);
        if (!(c instanceof ComboBox<?> cb)) { fail("drop-down \"" + label + "\" not found"); return; }
        boolean ok = fx(() -> {
            for (Object item : cb.getItems()) {
                if (contains.isEmpty() ? item.toString().isEmpty() : item.toString().contains(contains)) {
                    @SuppressWarnings("unchecked") ComboBox<Object> any = (ComboBox<Object>) cb;
                    any.setValue(item);
                    return true;
                }
            }
            return false;
        });
        if (!ok) fail("\"" + contains + "\" is not a choice of \"" + label + "\": " + choices(label));
    }

    List<String> choices(String label) {
        Node c = field(label);
        if (!(c instanceof ComboBox<?> cb)) return List.of();
        return fx(() -> { List<String> l = new ArrayList<>(); for (Object o : cb.getItems()) l.add(o.toString()); return l; });
    }

    void tick(String label, String... options) {
        Node c = field(label);
        if (!(c instanceof FlowPane fp)) { fail("tick boxes \"" + label + "\" not found"); return; }
        fxDo(() -> {
            for (Node n : fp.getChildren()) if (n instanceof CheckBox box) box.setSelected(Arrays.asList(options).contains(box.getText()));
        });
    }

    void check(String label, boolean on) {
        Node c = field(label);
        if (!(c instanceof CheckBox cb)) { fail("check box \"" + label + "\" not found"); return; }
        fxDo(() -> cb.setSelected(on));
    }

    /** The red message inside an open form after a refused save, or null. */
    String formError() {
        Node m = modal();
        if (m == null) return null;
        return fx(() -> {
            for (Node n : all(m, new ArrayList<>())) if (n instanceof Label l && l.getStyleClass().contains("auth-banner-error") && shown(l)) return l.getText();
            return null;
        });
    }

    /** A field marked red by the form's own check (before saving). */
    boolean fieldMarkedRed() {
        Node m = modal();
        if (m == null) return false;
        return fx(() -> {
            for (Node n : all(m, new ArrayList<>())) if (n.getStyleClass().contains("input-error")) return true;
            return false;
        });
    }

    void closeDialog() {
        int guard = 0;
        while (modal() != null && guard++ < 4) {
            Button b = null;
            for (String t : List.of("Cancel", "Close", "Go back", "✕")) { b = button(t); if (b != null) break; }
            if (b == null) break;
            Button press = b;
            Platform.runLater(press::fire);
            pause(500);
        }
    }

    // ---------------------------------------------------------------- tables

    List<TableView<?>> tables() {
        List<TableView<?>> t = new ArrayList<>();
        for (Node n : scope()) if (n instanceof TableView<?> tv && fx(() -> shown(tv))) t.add(tv);
        return t;
    }

    /** The text of every cell of a row, joined. */
    static String rowText(TableView<?> t, Object item) {
        StringBuilder sb = new StringBuilder();
        for (TableColumn<?, ?> c : t.getColumns()) {
            @SuppressWarnings("unchecked") TableColumn<Object, ?> col = (TableColumn<Object, ?>) c;
            Object v = col.getCellData(item);
            if (v != null) sb.append(v).append(" | ");
        }
        return sb.toString();
    }

    /** Selects the first row (in any table on screen) whose text contains all the words. */
    boolean selectRow(String... words) {
        for (TableView<?> t : tables()) {
            Integer index = fx(() -> {
                for (int i = 0; i < t.getItems().size(); i++) {
                    String row = rowText(t, t.getItems().get(i));
                    boolean all = true;
                    for (String w : words) if (!row.contains(w)) all = false;
                    if (all) return i;
                }
                return -1;
            });
            if (index >= 0) {
                fxDo(() -> { t.getSelectionModel().select(index); t.scrollTo(index); });
                pause(450);
                return true;
            }
        }
        fail("no row with " + Arrays.toString(words));
        return false;
    }

    int rowCount(int tableIndex) {
        List<TableView<?>> t = tables();
        return tableIndex < t.size() ? fx(() -> t.get(tableIndex).getItems().size()) : -1;
    }

    List<String> rows(int tableIndex) {
        List<TableView<?>> t = tables();
        if (tableIndex >= t.size()) return List.of();
        TableView<?> tv = t.get(tableIndex);
        return fx(() -> { List<String> r = new ArrayList<>(); for (Object o : tv.getItems()) r.add(rowText(tv, o)); return r; });
    }

    String text(String styleClass) {
        for (Node n : scope()) if (n instanceof Labeled l && n.getStyleClass().contains(styleClass) && fx(() -> shown(n))) return l.getText();
        for (Node n : scope()) if (n instanceof TextInputControl t && n.getStyleClass().contains(styleClass)) return t.getText();
        return null;
    }

    /** The text of the read-only text area in an open preview or receipt. */
    String previewText() {
        Node m = modal();
        if (m == null) return null;
        return fx(() -> {
            for (Node n : all(m, new ArrayList<>())) if (n instanceof TextArea a) return a.getText();
            return null;
        });
    }

    boolean pageContainsText(String text) {
        return fx(() -> {
            for (Node n : all(stage.getScene().getRoot(), new ArrayList<>())) {
                if (n instanceof Labeled l && l.getText() != null && l.getText().contains(text) && shown(n)) return true;
            }
            return false;
        });
    }

    // ---------------------------------------------------------------- toasts

    /** Toast texts that appeared since the last call. */
    List<String> newToasts() {
        List<String> fresh = new ArrayList<>();
        fxDo(() -> {
            for (Window w : Window.getWindows()) {
                if (w == stage || !w.isShowing() || w.getScene() == null) continue;
                for (Node n : all(w.getScene().getRoot(), new ArrayList<>())) {
                    if (n instanceof Label l && l.getStyleClass().contains("toast")) {
                        String key = l.getText() + "@" + System.identityHashCode(l);
                        if (seenToasts.add(key)) fresh.add((l.getStyleClass().contains("toast-error") ? "ERROR: " : "") + l.getText());
                    }
                }
            }
        });
        return fresh;
    }

    /** Waits for a toast containing the text. */
    String expectToast(String contains, String what) {
        long end = System.currentTimeMillis() + 3000;
        List<String> got = new ArrayList<>();
        while (System.currentTimeMillis() < end) {
            got.addAll(newToasts());
            for (String t : got) if (t.contains(contains)) { pass(what + " → \"" + t + "\""); return t; }
            pause(150);
        }
        fail(what + ": expected a message with \"" + contains + "\", got " + got);
        return null;
    }

    // ---------------------------------------------------------------- results

    void section(String name) {
        section = name;
        results.add("");
        results.add("## " + name);
        System.out.println("\n## " + name);
    }

    void pass(String what) {
        results.add("PASS  " + what);
        System.out.println("PASS  " + what);
    }

    void fail(String what) {
        String line = "FAIL  [" + section + "] " + what;
        results.add(line);
        failures.add(line);
        System.out.println(line);
    }

    void expect(boolean ok, String what) {
        if (ok) pass(what); else fail(what);
    }

    void snap(String name) {
        String file = String.format("%03d-%s", ++shotNo, name);
        fxDo(() -> {
            try {
                stage.getScene().getRoot().applyCss();
                stage.getScene().getRoot().layout();
                var img = stage.getScene().snapshot(null);
                int w = (int) img.getWidth(), h = (int) img.getHeight();
                var png = new java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                var px = img.getPixelReader();
                for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) png.setRGB(x, y, px.getArgb(x, y));
                javax.imageio.ImageIO.write(png, "png", new File(shots, file + ".png"));
            } catch (Exception e) { throw new RuntimeException(e); }
        });
    }

    void writeReport(File f) throws Exception {
        try (PrintWriter out = new PrintWriter(f)) {
            long passes = results.stream().filter(r -> r.startsWith("PASS")).count();
            out.println("# GUI test: " + passes + " passed, " + failures.size() + " failed");
            for (String r : results) out.println(r);
            if (!failures.isEmpty()) {
                out.println();
                out.println("## Failures");
                for (String r : failures) out.println(r);
            }
        }
    }
}
