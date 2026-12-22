package com.resala;

import com.resala.controller.AppController;

import java.util.HashMap;
import java.util.Map;

// sends actions to the app the same way the gui does
public final class TestApp {

    private TestApp() {}

    public static AppController fresh() {
        return new AppController(TestDb.fresh());
    }

    // call(app, "donate", "type", "ONLINE", "amount", 50)
    @SuppressWarnings("unchecked")
    public static <T> T call(AppController app, String action, Object... keyValues) {
        Map<String, Object> in = new HashMap<>();
        for (int i = 0; i + 1 < keyValues.length; i += 2) {
            in.put((String) keyValues[i], keyValues[i + 1]);
        }
        return (T) app.handle(action, in);
    }

    public static void login(AppController app, String username, String password) {
        call(app, "login", "username", username, "password", password);
    }

    public static void logout(AppController app) {
        call(app, "logout");
    }
}
