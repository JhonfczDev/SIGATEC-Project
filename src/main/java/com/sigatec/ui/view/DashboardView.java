package com.sigatec.ui.view;

import com.sigatec.model.ClaimStatus;
import com.sigatec.model.Warranty;
import com.sigatec.service.ProductService;
import com.sigatec.service.ReportService;
import com.sigatec.ui.Screen;
import com.sigatec.ui.UiSupport;
import javafx.animation.RotateTransition;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.chart.*;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.animation.PauseTransition;
import javafx.geometry.Pos;
import javafx.scene.layout.Region;
import javafx.util.Duration;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** Main dashboard: summary cards and the warranties that expire soon. */
public final class DashboardView implements Screen {

    private static final int EXPIRING_WITHIN_DAYS = 30;
    private static final String OK_SLICE = "Vigentes sin aviso";
    private static final String EXPIRING_SLICE = "Vencen en " + EXPIRING_WITHIN_DAYS + " dias";
    private static final Map<ClaimStatus, String> INITIALS = Map.of(
            ClaimStatus.PENDING, "P",
            ClaimStatus.IN_REPAIR, "E",
            ClaimStatus.RESOLVED, "R",
            ClaimStatus.REJECTED, "Rc"
    );
    private static final Map<ClaimStatus, String> BAR_COLORS = Map.of(
            ClaimStatus.PENDING, "#e3a857",
            ClaimStatus.IN_REPAIR, "#4a7fb5",
            ClaimStatus.RESOLVED, "#4ea38a",
            ClaimStatus.REJECTED, "#d4736f"
    );
    private final VBox claimLegend = new VBox(6);

    private final ReportService reports;
    private final ProductService products;

    private final Label activeValue = new Label();
    private final Label expiringValue = new Label();
    private final Label pendingValue = new Label();
    private final Label productsValue = new Label();
    private final TableView<Warranty> expiringTable = new TableView<>();
    private final PieChart warrantyChart = new PieChart();
    private final BarChart<String, Number> claimsChart = new BarChart<>(new CategoryAxis(), new NumberAxis());
    private final Label claimInfo = new Label("Pasa el cursor sobre una barra para ver su detalle.");
    private final Label tableTitle = UiSupport.sectionTitle("Garantias proximas a vencer");
    private List<Warranty> expiringNow = List.of();
    private List<Warranty> noWarningnNow = List.of();
    private static final int URGENT_EXPIRING_DAYS = 3;
    private static final int TOAST_SECONDS = 5;

    private final Label urgentNotice = new Label();

    private PauseTransition noticeTimer;
    private boolean noticeShownOnce = false;

    public DashboardView(ReportService reports, ProductService products) {
        this.reports = reports;
        this.products = products;
    }

    @Override
    public Parent build() {
        Label title = UiSupport.pageTitle("Panel principal");
        Label subtitle = UiSupport.pageSubtitle("Resumen de garantías y reclamaciones");
        HBox topHeader = buildTopHeader(title, subtitle);

        // Summary cards
        HBox kpis = new HBox(16,
                kpiCard("Garantías vigentes", activeValue),
                kpiCard("Vencen en 30 días", expiringValue),
                kpiCard("Reclamaciones pendientes", pendingValue),
                kpiCard("Productos registrados", productsValue));
        for (Node card : kpis.getChildren()) {
            HBox.setHgrow(card, Priority.ALWAYS);
        }

        configureCharts();

        HBox.setHgrow(claimsChart, Priority.ALWAYS);
        HBox barsRow = new HBox(12, claimsChart, claimLegend);
        barsRow.setAlignment(Pos.CENTER_LEFT);
        VBox claimsBox = new VBox(8, barsRow, claimInfo);
        HBox charts = new HBox(16, chartCard("Garantias por vigencia", warrantyChart), chartCard("Reclamaciones por estado", claimsBox));

        buildExpiringTable();

        // Main container: everything from top to bottom
        VBox root = new VBox(20,
                topHeader,
                kpis,
                charts,
                tableTitle,
                expiringTable);
        root.setPadding(new Insets(28, 32, 28, 32));
        VBox.setVgrow(expiringTable, Priority.ALWAYS);

        refresh();
        return root;
    }

    @Override
    public void refresh() {
        List<Warranty> activeList = reports.activeWarranties();
        int active = activeList.size();
        activeValue.setText(String.valueOf(active));

        List<Warranty> expiring = reports.warrantiesExpiringWithin(EXPIRING_WITHIN_DAYS);
        expiringValue.setText(String.valueOf(expiring.size()));
        pendingValue.setText(String.valueOf(reports.pendingClaims().size()));
        productsValue.setText(String.valueOf(products.listAll().size()));

        expiringNow = expiring;
        noWarningnNow = activeList.stream().filter(w -> !expiring.contains(w)).toList();
        tableTitle.setText("Garantias proximas a vencer");
        expiringTable.getItems().setAll(expiring);
        refreshCharts(active, expiring.size());
        if (!noticeShownOnce) {
            noticeShownOnce = true;
            showUrgentNotice();
        }
    }

    /** A white card with a caption and a big number. */
    private static VBox kpiCard(String caption, Label value) {
        Label text = new Label(caption);
        text.getStyleClass().add("kpi-caption");
        value.getStyleClass().add("kpi-value");
        return UiSupport.card(text, value);
    }

    private void configureCharts(){
        warrantyChart.setPrefHeight(420);
        warrantyChart.setLegendVisible(true);

        claimsChart.setPrefHeight(420);
        claimsChart.setLegendVisible(false);
        ((NumberAxis) claimsChart.getYAxis()).setTickUnit(1);

    }

    private void refreshCharts(int active, int expiringCount) {
        List<PieChart.Data> slices = List.of(
                new PieChart.Data(OK_SLICE, Math.max(0, active - expiringCount)),
                new PieChart.Data(EXPIRING_SLICE, expiringCount));
        for (PieChart.Data slice : slices) {
            slice.nodeProperty().addListener((obs, oldNode, node) -> {
                if (node != null) {
                    styleSlice(node, slice);
                }
            });
        }
        warrantyChart.setData(FXCollections.observableArrayList(slices));
        Platform.runLater(this::spinPie);

        Map<ClaimStatus, Long> claimCounts = reports.claimsByStatus();
        double totalClaims = claimCounts.values().stream().mapToDouble(Long::doubleValue).sum();

        XYChart.Series<String, Number> series = new XYChart.Series<>();
        claimLegend.getChildren().clear();
        for (Map.Entry<ClaimStatus, Long> entry : claimCounts.entrySet()) {
            ClaimStatus status = entry.getKey();
            String initial = INITIALS.get(status);
            String color = BAR_COLORS.get(status);
            long count = entry.getValue();

            XYChart.Data<String, Number> bar = new XYChart.Data<>(initial, count);
            bar.nodeProperty().addListener((obs, oldNode, node) -> {
                if (node != null) {
                    node.setStyle("-fx-bar-fill: " + color + ";");
                    styleBar(node, status.getLabel(), count, totalClaims);
                }
            });
            series.getData().add(bar);

            Label item = new Label(initial + " = " + status.getLabel());
            item.setStyle("-fx-text-fill: " + color + "; -fx-font-weight: bold;");
            claimLegend.getChildren().add(item);
        }
        claimsChart.getData().setAll(series);
    }

    private void spinPie() {
        Node content = warrantyChart.lookup(".chart-content");
        if (content == null) {
            return;
        }
        RotateTransition spin = new RotateTransition(Duration.millis(900), content);
        spin.setFromAngle(0);
        spin.setToAngle(360);
        spin.play();
    }

    private static VBox chartCard(String title, Node chart){
        VBox card = UiSupport.card(UiSupport.sectionTitle(title), chart);
        HBox.setHgrow(card, Priority.ALWAYS);

        return card;
    }

    private void styleSlice(Node node, PieChart.Data slice){
        double total = warrantyChart.getData().stream().mapToDouble(PieChart.Data :: getPieValue).sum();
        long percent = total == 0 ? 0 : Math.round(slice.getPieValue() * 100 / total);
        Tooltip.install(node, new Tooltip(slice.getName() + ": " + (int) slice.getPieValue() + " garantias (" + percent + "%)"));

        node.setCursor(Cursor.HAND);
        node.setOnMouseEntered(e -> { node.setScaleX(1.08); node.setScaleY(1.08);});
        node.setOnMouseExited(e -> { node.setScaleX(1); node.setScaleY(1);});
        node.setOnMouseClicked(e -> showSlice(slice.getName()));
    }

    private void styleBar(Node node, String name, long count, double totalClaims) {
        long percent = totalClaims == 0 ? 0 : Math.round(count * 100 / totalClaims);
        String info = name + ": " + count + " reclamaciones (" + percent + "% del total)";
        node.setOnMouseEntered(e -> {
            claimInfo.setText(info);
            node.setScaleX(1.1);
            node.setScaleY(1.1);
        });
        node.setOnMouseExited(e -> {
            claimInfo.setText("Pasa el cursor sobre una barra para ver su detalle.");
            node.setScaleX(1);
            node.setScaleY(1);
        });
    }

    private void showSlice(String name){
        if (EXPIRING_SLICE.equals(name)) {
            tableTitle.setText(EXPIRING_SLICE + " (" + expiringNow.size() + ") ");
            expiringTable.getItems().setAll(expiringNow);

        }else {
            tableTitle.setText(OK_SLICE + " (" + noWarningnNow.size() + ")");
            expiringTable.getItems().setAll(noWarningnNow);
        }
    }

    private void buildExpiringTable() {
        expiringTable.getColumns().add(UiSupport.<Warranty>textColumn("Producto", w -> w.getProduct().getName()));
        expiringTable.getColumns().add(UiSupport.<Warranty>textColumn("Cliente", w -> w.getCustomer().getFullName()));
        expiringTable.getColumns().add(UiSupport.<Warranty>textColumn("Vence el", w -> w.getExpirationDate().toString()));
        expiringTable.getColumns().add(UiSupport.<Warranty>textColumn("Días restantes",
                w -> String.valueOf(w.remainingDays(LocalDate.now()))));
        expiringTable.setPlaceholder(new Label("No hay garantías en esta lista."));

    }
    
    private HBox buildTopHeader(Label title, Label subtitle) {
    VBox headerText = new VBox(4, title, subtitle);

    urgentNotice.setVisible(false);
    urgentNotice.setManaged(false);
    urgentNotice.setStyle(
            "-fx-background-color: #fef3c7;" +
            "-fx-text-fill: #92400e;" +
            "-fx-padding: 8 14;" +
            "-fx-background-radius: 10;" +
            "-fx-font-weight: bold;"
    );

    Region spacer = new Region();
    HBox.setHgrow(spacer, Priority.ALWAYS);

    HBox topHeader = new HBox(12, headerText, spacer, urgentNotice);
    topHeader.setAlignment(Pos.TOP_LEFT);
    return topHeader;
}
    
    private void showUrgentNotice() {
    long countIn3Days = reports.warrantiesExpiringWithin(URGENT_EXPIRING_DAYS).stream()
            .filter(w -> w.remainingDays(LocalDate.now()) <= URGENT_EXPIRING_DAYS)
            .count();

        String text;
        if (countIn3Days == 0) {
            text = "No hay garantías próximas a vencer";
        } else if (countIn3Days == 1) {
            text = "1 garantía vence en 3 días";
        } else {
            text = countIn3Days + " garantías vencen en 3 días";
        }

    urgentNotice.setText(text);
    urgentNotice.setVisible(true);
    urgentNotice.setManaged(true);

    if (noticeTimer != null) {
        noticeTimer.stop();
    }
    noticeTimer = new PauseTransition(Duration.seconds(TOAST_SECONDS));
    noticeTimer.setOnFinished(e -> {
        urgentNotice.setVisible(false);
        urgentNotice.setManaged(false);
    });
    noticeTimer.play();
}
    
}