package com.resala;

import com.resala.auth.User;
import com.resala.controller.AppController;

// starts the app on an empty test database
public final class TestApp {

    private TestApp() {}

    public static AppController fresh() {
        return new AppController(TestDb.fresh());
    }

    public static User login(AppController app, String username, String password) {
        return app.account().login(username, password);
    }

    public static void logout(AppController app) {
        app.account().logout();
    }
}
