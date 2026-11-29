package com.sigatec.ui.view;

import com.sigatec.model.ClaimStatus;
import com.sigatec.model.Warranty;
import com.sigatec.service.ProductService;
import com.sigatec.service.ReportService;
import com.sigatec.ui.Screen;
import com.sigatec.ui.UiSupport;
import javafx.animation.RotateTransition;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.chart.*;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** Main dashboard: summary cards and the warranties that expire soon. */
public final class DashboardView implements Screen {

    private static final int EXPIRING_WITHIN_DAYS = 30;

    private final ReportService reports;
    private final ProductService products;

    private final Label activeValue = new Label();
    private final Label expiringValue = new Label();
    private final Label pendingValue = new Label();
    private final Label productsValue = new Label();
    private final TableView<Warranty> expiringTable = new TableView<>();
    private final PieChart warrantyChart = new PieChart();
    private final BarChart<String, Number> claimsChart = new BarChart<>(new CategoryAxis(), new NumberAxis());
    private final RotateTransition spin = new RotateTransition(Duration.millis(900), warrantyChart);

    public DashboardView(ReportService reports, ProductService products) {
        this.reports = reports;
        this.products = products;
    }

    @Override
    public Parent build() {
        Label title = UiSupport.pageTitle("Panel principal");
        Label subtitle = UiSupport.pageSubtitle("Resumen de garantías y reclamaciones");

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
        HBox charts = new HBox(16, chartCard("Garantias por vigencia", warrantyChart), chartCard("Reclamaciones por estado", claimsChart));

        buildExpiringTable();

        // Main container: everything from top to bottom
        VBox root = new VBox(20,
                title,
                subtitle,
                kpis,
                charts,
                UiSupport.sectionTitle("Garantías próximas a vencer"),
                expiringTable);
        root.setPadding(new Insets(28, 32, 28, 32));
        VBox.setVgrow(expiringTable, Priority.ALWAYS);

        refresh();
        return root;
    }

    @Override
    public void refresh() {
        int active = reports.activeWarranties().size();
        activeValue.setText(String.valueOf(active));
        List<Warranty> expiring = reports.warrantiesExpiringWithin(EXPIRING_WITHIN_DAYS);
        expiringValue.setText(String.valueOf(expiring.size()));
        pendingValue.setText(String.valueOf(reports.pendingClaims().size()));
        productsValue.setText(String.valueOf(products.listAll().size()));
        expiringTable.getItems().setAll(expiring);
        refreshCharts(active, expiring.size());
    }

    /** A white card with a caption and a big number. */
    private static VBox kpiCard(String caption, Label value) {
        Label text = new Label(caption);
        text.getStyleClass().add("kpi-caption");
        value.getStyleClass().add("kpi-value");
        return UiSupport.card(text, value);
    }

    private void configureCharts(){
        warrantyChart.setPrefHeight(260);
        warrantyChart.setLegendVisible(true);

        claimsChart.setPrefHeight(260);
        claimsChart.setLegendVisible(false);
        ((NumberAxis) claimsChart.getYAxis()).setTickUnit(1);

        spin.setFromAngle(0);
        spin.setToAngle(360);
    }

    private void refreshCharts(int active, int expiringCount){
        warrantyChart.setData(FXCollections.observableArrayList(
                new PieChart.Data("Vigentes sin aviso", Math.max(0, active - expiringCount)),
                new PieChart.Data("Vencen en " + EXPIRING_WITHIN_DAYS + " días", expiringCount)));

        spin.playFromStart();

        XYChart.Series<String, Number> series = new XYChart.Series<>();
        for (Map.Entry<ClaimStatus, Long> entry : reports.claimsByStatus().entrySet()){

            series.getData().add(new XYChart.Data<>(entry.getKey().getLabel(), entry.getValue()));
        }
        claimsChart.getData().setAll(series);
    }

    private static VBox chartCard(String title, Node chart){
        VBox card = UiSupport.card(UiSupport.sectionTitle(title), chart);
        HBox.setHgrow(card, Priority.ALWAYS);

        return card;
    }

    private void buildExpiringTable() {
        expiringTable.getColumns().add(UiSupport.<Warranty>textColumn("ID garantía", Warranty::getId));
        expiringTable.getColumns().add(UiSupport.<Warranty>textColumn("Producto", w -> w.getProduct().getName()));
        expiringTable.getColumns().add(UiSupport.<Warranty>textColumn("Serie", w -> w.getProduct().getSerialNumber()));
        expiringTable.getColumns().add(UiSupport.<Warranty>textColumn("Cliente", w -> w.getCustomer().getFullName()));
        expiringTable.getColumns().add(UiSupport.<Warranty>textColumn("Vence", w -> w.getExpirationDate().toString()));
        expiringTable.getColumns().add(UiSupport.<Warranty>textColumn("Días",
                w -> String.valueOf(w.remainingDays(LocalDate.now()))));
        expiringTable.setPlaceholder(new Label("No hay garantías por vencer en los próximos 30 días."));
    }
}