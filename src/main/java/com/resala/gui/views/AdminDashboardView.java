package com.resala.gui.views;

import com.resala.gui.AppShell;
import com.resala.gui.GuiServices;
import javafx.stage.Stage;

import java.util.function.Consumer;

public class AdminDashboardView {

    private final AppShell appShell;

    public AdminDashboardView(Stage stage,
                              GuiServices services,
                              boolean darkTheme,
                              Runnable onLogout,
                              Consumer<Boolean> onThemeChanged) {
        this.appShell = new AppShell(
            stage,
            services.donationController(),
            services.eventController(),
            services.volunteerController(),
            services.paymentController(),
            services.paymentService(),
            services.donationService(),
            services.eventService(),
            services.beneficiaryController(),
            services.notifier(),
            services.authService(),
            onLogout,
            darkTheme,
            onThemeChanged
        );
    }

    public void show() {
        appShell.show();
    }

    public AppShell getAppShell() {
        return appShell;
    }
}
