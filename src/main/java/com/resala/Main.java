package com.resala;

import com.resala.core.DatabaseManager;
import com.resala.facade.ResalaFacade;
import com.resala.gui.AppController;
import com.resala.gui.MainWindow;
import javafx.application.Application;
import javafx.stage.Stage;

/**
 * Entry point and composition root (not drawn in the diagram): opens the database, builds the facade,
 * the controller and the window, connects them, and shows the login screen.
 */
public class Main extends Application {

    @Override
    public void start(Stage stage) {
        ResalaFacade facade = new ResalaFacade(DatabaseManager.getInstance().getConnection());
        MainWindow window = new MainWindow(stage, new AppController(facade));
        facade.registerObserver(window);
        window.rememberTheme();
        window.showLogin();
        stage.show();
    }

    @Override
    public void stop() {
        DatabaseManager.getInstance().close();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
