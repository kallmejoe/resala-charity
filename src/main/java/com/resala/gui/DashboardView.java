package com.resala.gui;

import com.resala.controller.AppController;
import com.resala.donation.Donation;
import com.resala.donation.DonationStatus;
import com.resala.donation.InKindDonation;
import com.resala.event.Event;
import com.resala.gui.components.DataTable;
import com.resala.payment.Payment;
import com.resala.payment.PaymentStatus;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

// the parts of the dashboard under the totals: what needs attention, the next events, money per month
public class DashboardView {

    private static final int EVENTS_SHOWN = 5;
    private static final int MONTHS_SHOWN = 12;
    private static final double BAR_WIDTH = 50;
    // these colors are readable in the light and the dark theme
    private static final String BAR_COLOR = "#4F86E0";
    private static final String AXIS_COLOR = "#8A8984";

    private final Ui ui;
    private final AppController app;
    private final Runnable openDonations;
    private final Runnable openPayments;
    private final Runnable openEvents;

    private List<Donation> donations;
    private List<Payment> payments;
    private final List<Event> nextEvents = new ArrayList<>();
    private final Map<Long, Integer> registered = new HashMap<>();

    public DashboardView(Ui ui, AppController app, Runnable openDonations, Runnable openPayments, Runnable openEvents) {
        this.ui = ui;
        this.app = app;
        this.openDonations = openDonations;
        this.openPayments = openPayments;
        this.openEvents = openEvents;
        load();
    }

    private void load() {
        donations = ui.list(() -> app.donations().allDonations());
        payments = ui.list(() -> app.donations().paymentHistory());
        // the list comes sorted by date
        for (Event e : ui.list(() -> app.events().listEvents())) {
            if (!e.getStatus().equals(Event.COMPLETED)) {
                nextEvents.add(e);
                registered.put(e.getId(), ui.list(() -> app.events().registrationsFor(e.getId())).size());
            }
        }
    }

    // needs attention on the left, the next events on the right
    public Node attentionAndEvents() {
        ColumnConstraints half = new ColumnConstraints();
        half.setPercentWidth(50);
        GridPane grid = new GridPane();
        grid.setHgap(18);
        grid.getColumnConstraints().addAll(half, half);
        grid.add(Ui.section("Needs attention", attentionRows()), 0, 0);
        grid.add(Ui.section("Next events", eventRows()), 1, 0);
        return grid;
    }

    // ---- needs attention

    private VBox attentionRows() {
        List<Node> rows = new ArrayList<>();
        int waiting = 0;
        for (Donation d : donations) {
            if (d.getStatus() == DonationStatus.PENDING) {
                waiting++;
            }
        }
        if (waiting > 0) {
            rows.add(row(waiting + (waiting == 1 ? " donation is" : " donations are") + " waiting for payment",
                "Donations", openDonations));
        }
        int failed = failedPayments();
        if (failed > 0) {
            rows.add(row(failed + (failed == 1 ? " payment" : " payments") + " failed", "Payments", openPayments));
        }
        LocalDate today = LocalDate.now();
        for (Event e : nextEvents) {
            boolean running = e.getStatus().equals(Event.ONGOING);
            if (running) {
                rows.add(row(e.getTitle() + " is running now", "Events", openEvents));
            } else if (e.getDate().isBefore(today)) {
                rows.add(row(e.getTitle() + " did not start on " + e.getDate(), "Events", openEvents));
            } else if (e.getDate().equals(today)) {
                rows.add(row(e.getTitle() + " is today", "Events", openEvents));
            }
            if (!running && registered.get(e.getId()) >= e.getCapacity()) {
                rows.add(row(e.getTitle() + " is full", "Events", openEvents));
            }
        }
        return listOf(rows, "Nothing needs you right now.");
    }

    // a failed payment only matters while the donation is still not paid
    private int failedPayments() {
        int failed = 0;
        for (Payment p : payments) {
            if (p.getStatus() == PaymentStatus.FAILED) {
                for (Donation d : donations) {
                    if (d.getId() == p.getDonationId() && d.getStatus() == DonationStatus.PENDING) {
                        failed++;
                    }
                }
            }
        }
        return failed;
    }

    private Node row(String text, String page, Runnable open) {
        Label label = new Label(text);
        label.getStyleClass().add("detail-value");
        label.setMinWidth(0);
        Region space = new Region();
        HBox.setHgrow(space, Priority.ALWAYS);
        Label pageName = new Label(page);
        pageName.getStyleClass().add("section-subtitle");
        pageName.setMinWidth(Region.USE_PREF_SIZE);
        return clickable(new HBox(10, label, space, pageName, Ui.icon(Ui.ICON_CHEVRON_RIGHT, 14)), text, open);
    }

    // ---- next events

    private VBox eventRows() {
        List<Node> rows = new ArrayList<>();
        for (Event e : nextEvents) {
            if (rows.size() < EVENTS_SHOWN) {
                rows.add(eventRow(e));
            }
        }
        return listOf(rows, "No events are planned.");
    }

    private Node eventRow(Event e) {
        Label title = new Label(e.getTitle());
        title.getStyleClass().add("detail-value");
        String place = e.getLocation() == null || e.getLocation().isBlank() ? "" : " · " + e.getLocation();
        Label when = new Label(e.getDate() + place);
        when.getStyleClass().add("section-subtitle");
        VBox text = new VBox(2, title, when);
        text.setMinWidth(0);
        HBox.setHgrow(text, Priority.ALWAYS);

        int people = registered.get(e.getId());
        Node bar = fullnessBar(people, e.getCapacity());
        Label seats = new Label(people + "/" + e.getCapacity());
        seats.getStyleClass().add("section-subtitle");
        seats.setMinWidth(44);

        Label status = new Label(DataTable.niceWord(e.getStatus()));
        status.getStyleClass().addAll("table-pill", e.getStatus().equals(Event.PLANNED) ? "pill-amber" : "pill-blue");
        status.setAlignment(Pos.CENTER);
        status.setMinWidth(70);
        return clickable(new HBox(10, text, bar, seats, status), e.getTitle(), openEvents);
    }

    // a grey line, with a blue part for the seats that are taken
    private static Node fullnessBar(int people, int capacity) {
        Region all = new Region();
        all.setMinSize(BAR_WIDTH, 6);
        all.setMaxSize(BAR_WIDTH, 6);
        all.setStyle("-fx-background-color: rgba(138, 137, 132, 0.25); -fx-background-radius: 3;");
        double width = 0;
        if (people > 0) {
            width = Math.max(6, Math.min(BAR_WIDTH, BAR_WIDTH * people / capacity));   // one person can still be seen
        }
        Region taken = new Region();
        taken.setMinSize(width, 6);
        taken.setMaxSize(width, 6);
        taken.setStyle("-fx-background-color: " + BAR_COLOR + "; -fx-background-radius: 3;");
        StackPane bar = new StackPane(all, taken);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.setMinWidth(BAR_WIDTH);
        bar.setMaxWidth(BAR_WIDTH);
        return bar;
    }

    // ---- lists

    private static Button clickable(HBox content, String name, Runnable open) {
        content.setAlignment(Pos.CENTER_LEFT);
        Button button = new Button();
        button.getStyleClass().setAll("inbox-row");
        button.setPadding(new Insets(9, 14, 9, 14));
        button.setMaxWidth(Double.MAX_VALUE);
        button.setMinWidth(0);
        button.setAccessibleText(name);
        button.setGraphic(content);
        // the row uses the full width of the button
        content.prefWidthProperty().bind(button.widthProperty().subtract(28));
        button.setOnAction(e -> open.run());
        return button;
    }

    private static VBox listOf(List<Node> rows, String emptyText) {
        VBox list = new VBox();
        list.getStyleClass().add("inbox-list");
        if (rows.isEmpty()) {
            Label empty = Ui.hint(emptyText);
            empty.setPadding(new Insets(14));
            list.getChildren().add(empty);
        } else {
            list.getChildren().addAll(rows);
            rows.get(rows.size() - 1).getStyleClass().add("inbox-row-last");
        }
        return list;
    }

    // ---- money per month

    // goods are not counted, the same as in "Money raised"
    private double moneyIn(YearMonth month) {
        double total = 0;
        for (Donation d : donations) {
            if (d.getStatus() == DonationStatus.PAID && !(d instanceof InKindDonation)
                    && YearMonth.from(d.getDate()).equals(month)) {
                total += d.getAmount();
            }
        }
        return total;
    }

    public VBox moneyPerMonth() {
        YearMonth thisMonth = YearMonth.now();
        DateTimeFormatter shortName = DateTimeFormatter.ofPattern("MMM", Locale.ENGLISH);
        DateTimeFormatter longName = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH);

        CategoryAxis months = new CategoryAxis();
        months.setStyle("-fx-tick-label-fill: " + AXIS_COLOR + ";");
        months.setTickMarkVisible(false);
        NumberAxis money = new NumberAxis();
        money.setStyle("-fx-tick-label-fill: " + AXIS_COLOR + ";");
        money.setMinorTickVisible(false);
        money.setTickLabelFormatter(new StringConverter<>() {
            @Override
            public String toString(Number n) {
                return String.format(Locale.ENGLISH, "%,d", n.longValue());
            }

            @Override
            public Number fromString(String text) {
                return null;   // the axis never reads text
            }
        });

        XYChart.Series<String, Number> bars = new XYChart.Series<>();
        for (int ago = MONTHS_SHOWN - 1; ago >= 0; ago--) {
            YearMonth month = thisMonth.minusMonths(ago);
            bars.getData().add(new XYChart.Data<>(month.format(shortName), moneyIn(month)));
        }
        BarChart<String, Number> chart = new BarChart<>(months, money);
        chart.setAnimated(false);
        chart.setLegendVisible(false);
        chart.setVerticalGridLinesVisible(false);
        chart.setAlternativeRowFillVisible(false);
        chart.setCategoryGap(18);
        chart.setMinHeight(200);
        chart.setPrefHeight(230);
        chart.getData().add(bars);
        chart.lookup(".chart-plot-background").setStyle("-fx-background-color: transparent;");
        chart.lookup(".chart-horizontal-grid-lines").setStyle("-fx-stroke: rgba(138, 137, 132, 0.25);");

        for (int i = 0; i < bars.getData().size(); i++) {
            Node bar = bars.getData().get(i).getNode();
            YearMonth month = thisMonth.minusMonths(MONTHS_SHOWN - 1 - i);
            bar.setStyle("-fx-background-color: " + BAR_COLOR + "; -fx-background-radius: 4 4 0 0;");
            Tooltip.install(bar, new Tooltip(month.format(longName) + ": " + Ui.money(moneyIn(month))));
        }

        VBox card = new VBox(chart);
        card.getStyleClass().add("card");
        card.setPadding(new Insets(12, 14, 6, 8));
        VBox.setVgrow(chart, Priority.ALWAYS);
        VBox.setVgrow(card, Priority.ALWAYS);
        Label compare = Ui.hint("This month " + Ui.money(moneyIn(thisMonth))
            + " · Last month " + Ui.money(moneyIn(thisMonth.minusMonths(1))));
        return Ui.sectionWithActions("Money per month (EGP)", compare, card);
    }
}
