package com.resala.gui.components;

import javafx.beans.binding.Bindings;
import javafx.beans.binding.BooleanBinding;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Pos;
import javafx.scene.Group;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.SVGPath;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

public final class DataTable<T> {

    private static final String CHECK_SVG = "M20 6L9 17l-5-5";

    private final TableView<T> tableView;

    private DataTable(TableView<T> tableView) {
        this.tableView = tableView;
    }

    public static <T> Builder<T> builder() {
        return new Builder<>();
    }

    public TableView<T> getTableView() {
        return tableView;
    }

    /** A normal text cell, except that a status such as PENDING is drawn as a coloured "Pending" pill. */
    private static class StatusAwareCell<T> extends TableCell<T, String> {
        @Override
        protected void updateItem(String item, boolean empty) {
            super.updateItem(item, empty);
            String tone = empty ? null : toneOf(item);
            setTooltip(null);
            if (empty || item == null) {
                setText(null);
                setGraphic(null);
            } else if (tone == null) {
                setText(item);
                setGraphic(null);
                // a long text may be cut off with "...", so hovering shows all of it
                if (item.length() > 15) {
                    setTooltip(new Tooltip(item));
                }
            } else {
                Label pill = new Label(niceWord(item));
                pill.getStyleClass().addAll("table-pill", tone);
                setText(null);
                setGraphic(pill);
            }
        }
    }

    /** The colour of a status word, or null when the cell is not a status. */
    static String toneOf(String cell) {
        if (cell == null) {
            return null;
        }
        switch (cell) {
            case "PAID":
            case "COMPLETED":
                return "pill-green";
            case "PENDING":
            case "PLANNED":
                return "pill-amber";
            case "OPEN":
            case "ONGOING":
                return "pill-blue";
            case "CANCELLED":
            case "FAILED":
                return "pill-red";
            default:
                return null;
        }
    }

    /** PENDING -> Pending, IN_KIND -> In kind. */
    public static String niceWord(String word) {
        if (word == null || word.isEmpty()) {
            return "";
        }
        String lower = word.replace('_', ' ').toLowerCase();
        return Character.toUpperCase(lower.charAt(0)) + lower.substring(1);
    }

    /**
     * Sorting a column: "1,000.00 EGP" comes after "200.00 EGP", and "#10" after "#9".
     * Two cells that both look like a number are compared as numbers; anything else as text.
     */
    static int compareCells(String a, String b) {
        Double x = numberIn(a);
        Double y = numberIn(b);
        if (x != null && y != null) {
            return Double.compare(x, y);
        }
        String left = a == null ? "" : a;
        String right = b == null ? "" : b;
        return left.compareToIgnoreCase(right);
    }

    /** The number in "1,250.50 EGP", "#12" or "7", or null when the cell is not just a number (e.g. a date). */
    private static Double numberIn(String cell) {
        if (cell == null) {
            return null;
        }
        String text = cell.trim();
        if (text.startsWith("#")) {
            text = text.substring(1);
        }
        int space = text.indexOf(' ');
        if (space > 0) {
            text = text.substring(0, space); // drop a unit such as "EGP" or "h"
        }
        text = text.replace(",", "");
        if (!text.matches("-?\\d+(\\.\\d+)?")) {
            return null;
        }
        return Double.parseDouble(text);
    }

    public static class Builder<T> {
        private final List<ColumnSpec<T>> columns = new ArrayList<>();
        private ObservableList<T> items = FXCollections.observableArrayList();
        private boolean selectable = true;
        private String emptyText = "No records found";

        public Builder<T> column(String name, int width, Function<T, String> mapper) {
            columns.add(new ColumnSpec<>(name, width, mapper));
            return this;
        }

        public Builder<T> items(ObservableList<T> items) {
            this.items = items;
            return this;
        }

        public Builder<T> selectable(boolean selectable) {
            this.selectable = selectable;
            return this;
        }

        public Builder<T> emptyText(String emptyText) {
            if (emptyText != null && !emptyText.isBlank()) {
                this.emptyText = emptyText;
            }
            return this;
        }

        public DataTable<T> build() {
            TableView<T> table = new TableView<>(items);
            table.getStyleClass().add("table-view");
            if (!selectable) {
                table.getStyleClass().add("read-only-table");
            }
            table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);

            Label emptyLabel = new Label(emptyText);
            emptyLabel.getStyleClass().add("empty-hint");
            table.setPlaceholder(emptyLabel);

            if (selectable) {
                table.getColumns().add(createSelectionColumn(table));
            }

            for (ColumnSpec<T> spec : columns) {
                TableColumn<T, String> col = new TableColumn<>(spec.name);
                col.setPrefWidth(spec.width);
                col.setMinWidth(Math.min(spec.width, 60));

                col.setCellValueFactory(cellData ->
                    new SimpleStringProperty(spec.mapper.apply(cellData.getValue())));
                col.setComparator(DataTable::compareCells);
                col.setCellFactory(c -> new StatusAwareCell<>());

                table.getColumns().add(col);
            }

            table.setRowFactory(tv -> {
                TableRow<T> row = new TableRow<>();
                row.addEventFilter(MouseEvent.MOUSE_PRESSED, event -> {
                    if (!selectable) {
                        event.consume();
                        return;
                    }
                    if (event.getButton() != MouseButton.PRIMARY || event.getClickCount() != 1) {
                        return;
                    }
                    if (row.isEmpty()) {
                        table.getSelectionModel().clearSelection();
                        event.consume();
                        return;
                    }
                    int index = row.getIndex();
                    if (table.getSelectionModel().getSelectedIndex() == index) {
                        table.getSelectionModel().clearSelection();
                    } else {
                        table.getSelectionModel().select(index);
                        table.requestFocus();
                    }
                    event.consume();
                });
                return row;
            });

            table.setOnKeyPressed(event -> {
                if (event.getCode() == KeyCode.ESCAPE) {
                    table.getSelectionModel().clearSelection();
                }
            });

            table.setFixedCellSize(34);

            return new DataTable<>(table);
        }

        private TableColumn<T, Boolean> createSelectionColumn(TableView<T> table) {
            TableColumn<T, Boolean> selectCol = new TableColumn<>("");
            selectCol.setPrefWidth(38);
            selectCol.setMinWidth(38);
            selectCol.setMaxWidth(38);
            selectCol.setResizable(false);
            selectCol.setSortable(false);
            selectCol.setReorderable(false);
            selectCol.getStyleClass().add("select-col");
            selectCol.setCellValueFactory(cellData -> new ReadOnlyObjectWrapper<>(Boolean.TRUE));

            selectCol.setCellFactory(col -> new TableCell<>() {
                private final StackPane dot = new StackPane();
                private final SVGPath check = new SVGPath();
                private final BooleanBinding selectedBinding;

                {
                    setAlignment(Pos.CENTER);
                    getStyleClass().add("select-col");

                    dot.getStyleClass().add("row-select-dot");
                    dot.setMinSize(16, 16);
                    dot.setPrefSize(16, 16);
                    dot.setMaxSize(16, 16);
                    dot.setMouseTransparent(true);

                    check.setContent(CHECK_SVG);
                    check.getStyleClass().add("row-select-check");
                    check.setScaleX(10.0 / 24.0);
                    check.setScaleY(10.0 / 24.0);
                    dot.getChildren().add(new Group(check));

                    selectedBinding = Bindings.createBooleanBinding(
                        () -> !isEmpty() && getIndex() >= 0 && table.getSelectionModel().getSelectedIndex() == getIndex(),
                        table.getSelectionModel().selectedIndexProperty(),
                        indexProperty(),
                        emptyProperty()
                    );
                    check.visibleProperty().bind(selectedBinding);
                    selectedBinding.addListener((obs, wasSelected, isSelected) -> updateDotState(isSelected));
                }

                private void updateDotState(boolean selected) {
                    if (selected) {
                        if (!dot.getStyleClass().contains("selected")) {
                            dot.getStyleClass().add("selected");
                        }
                    } else {
                        dot.getStyleClass().remove("selected");
                    }
                }

                @Override
                protected void updateItem(Boolean item, boolean empty) {
                    super.updateItem(item, empty);
                    if (empty || item == null) {
                        setGraphic(null);
                    } else {
                        updateDotState(selectedBinding.get());
                        setGraphic(dot);
                    }
                }
            });
            return selectCol;
        }

        private static class ColumnSpec<T> {
            final String name;
            final int width;
            final Function<T, String> mapper;

            ColumnSpec(String name, int width, Function<T, String> mapper) {
                this.name = name;
                this.width = width;
                this.mapper = mapper;
            }
        }
    }
}
