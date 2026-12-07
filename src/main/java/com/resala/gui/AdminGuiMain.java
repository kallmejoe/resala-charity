package com.resala.gui;

import com.resala.auth.User;
import com.resala.core.DatabaseManager;
import com.resala.gui.views.AdminDashboardView;
import com.resala.gui.views.AdminLoginView;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.Stage;

public class AdminGuiMain extends Application {

    private GuiServices services;
    private Stage primaryStage;
    private boolean darkTheme = false;

    @Override
    public void start(Stage stage) {
        this.primaryStage = stage;
        this.services = GuiServices.initialize();
        GuiServices.applyAppIcons(stage);
        showLoginView();
    }

    private void showLoginView() {
        AdminLoginView loginView = new AdminLoginView(
            services.authService(),
            darkTheme,
            this::showDashboard,
            isDark -> this.darkTheme = isDark
        );

        double width = primaryStage.isShowing() && primaryStage.getWidth() > 200 ? primaryStage.getWidth() : 1280;
        double height = primaryStage.isShowing() && primaryStage.getHeight() > 200 ? primaryStage.getHeight() : 800;

        Scene scene = new Scene(loginView, width, height);
        scene.getStylesheets().add(getClass().getResource("/styles.css").toExternalForm());

        primaryStage.setTitle("Resala Charity System — Admin Sign In");
        primaryStage.setScene(scene);
        if (!primaryStage.isShowing()) {
            primaryStage.show();
        }
    }

    private void showDashboard(User admin) {
        AdminDashboardView dashboard = new AdminDashboardView(
            primaryStage,
            services,
            darkTheme,
            this::showLoginView,
            isDark -> this.darkTheme = isDark
        );
        dashboard.show();
    }

    @Override
    public void stop() {
        if (services != null) {
            services.authService().logout();
        }
        DatabaseManager.getInstance().close();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
