package com.resala;

import com.resala.controller.AppController;
import com.resala.core.DatabaseManager;
import com.resala.gui.MainWindow;
import javafx.application.Application;
import javafx.stage.Stage;

// opens the database, builds the app and shows the login screen
public class Main extends Application {

    @Override
    public void start(Stage stage) {
        AppController app = new AppController(DatabaseManager.getInstance().getConnection());
        MainWindow window = new MainWindow(stage, app);
        app.registerObserver(window);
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
