package com.resala.gui;

import com.resala.admin.AuditLog;
import com.resala.donation.Donation;
import com.resala.donation.DonationStatus;
import com.resala.gui.components.DataTable;
import javafx.scene.Node;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.PieChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.time.YearMonth;
import java.time.format.TextStyle;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** The dashboard's charts and recent activity (built-in JavaFX charts, no extra library). */
public final class DashboardCharts {

    private static final int MONTHS = 6;

    private DashboardCharts() {}

    /** Money raised per month (paid, not goods) for the last six months: the same rule as the "Raised" card. */
    public static Node perMonth(List<Donation> donations) {
        Map<YearMonth, Double> totals = new LinkedHashMap<>();
        YearMonth now = YearMonth.now();
        for (int i = MONTHS - 1; i >= 0; i--) {
            totals.put(now.minusMonths(i), 0.0);
        }
        for (Donation d : donations) {
            if (d.getStatus() == DonationStatus.PAID && !"IN_KIND".equals(d.getType()) && d.getDate() != null) {
                YearMonth month = YearMonth.from(d.getDate());
                if (totals.containsKey(month)) {
                    totals.put(month, totals.get(month) + d.getAmount());
                }
            }
        }
        double sum = 0;
        for (double value : totals.values()) {
            sum += value;
        }
        if (sum == 0) {
            return card("Money raised per month (EGP)", new Label("No money raised in the last six months yet."));
        }
        XYChart.Series<String, Number> series = new XYChart.Series<>();
        for (Map.Entry<YearMonth, Double> month : totals.entrySet()) {
            String label = month.getKey().getMonth().getDisplayName(TextStyle.SHORT, Locale.ENGLISH);
            series.getData().add(new XYChart.Data<>(label, month.getValue()));
        }
        NumberAxis amounts = new NumberAxis();
        BarChart<String, Number> chart = new BarChart<>(new CategoryAxis(), amounts);
        chart.getData().add(series);
        chart.setLegendVisible(false);
        chart.setAnimated(false);
        chart.setPrefHeight(260);
        return card("Money raised per month (EGP)", chart);
    }

    /** How the paid money splits between online, check and in-kind donations. */
    public static Node byType(List<Donation> donations) {
        Map<String, Double> totals = new LinkedHashMap<>();
        for (Donation d : donations) {
            if (d.getStatus() == DonationStatus.PAID) {
                String type = DataTable.niceWord(d.getType());
                totals.put(type, totals.getOrDefault(type, 0.0) + d.getAmount());
            }
        }
        PieChart chart = new PieChart();
        for (Map.Entry<String, Double> type : totals.entrySet()) {
            chart.getData().add(new PieChart.Data(type.getKey() + " (" + Ui.money(type.getValue()) + ")", type.getValue()));
        }
        chart.setLegendVisible(false);
        chart.setAnimated(false);
        chart.setPrefHeight(260);
        if (totals.isEmpty()) {
            return card("Paid donations by type", new Label("No paid donations yet."));
        }
        return card("Paid donations by type", chart);
    }

    /** The newest few lines of the audit log, with who did them. */
    public static Node recentActivity(List<AuditLog> log, Map<Long, String> names) {
        VBox lines = new VBox(8);
        int shown = 0;
        for (AuditLog entry : log) {
            if (shown == 5) {
                break;
            }
            String who = entry.userId() == 0 ? "System" : names.getOrDefault(entry.userId(), "#" + entry.userId());
            Label when = new Label(Ui.localTime(entry.time()) + "  ·  " + who);
            when.getStyleClass().add("activity-meta");
            Label what = new Label(entry.action());
            what.getStyleClass().add("activity-text");
            what.setWrapText(true);
            lines.getChildren().add(new VBox(2, when, what));
            shown++;
        }
        if (shown == 0) {
            lines.getChildren().add(new Label("Nothing has happened yet."));
        }
        return card("Recent activity", lines);
    }

    /** Two charts side by side, each taking half the width. */
    public static HBox row(Node left, Node right) {
        HBox row = new HBox(12, left, right);
        HBox.setHgrow(left, Priority.ALWAYS);
        HBox.setHgrow(right, Priority.ALWAYS);
        return row;
    }

    private static VBox card(String title, Node body) {
        Label heading = new Label(title);
        heading.getStyleClass().add("section-title");
        VBox card = new VBox(10, heading, body);
        card.getStyleClass().addAll("card", "chart-card");
        card.setMaxWidth(Double.MAX_VALUE);
        card.setMinWidth(0);
        card.setPrefWidth(400);
        return card;
    }
}
