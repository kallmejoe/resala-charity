package com.resala.gui;

import com.resala.TestDb;
import com.resala.facade.ResalaFacade;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/** Safety net: every action a screen sends ("donate", "openEvent", ...) is known to the AppController. */
class ControllerActionsTest {

    @Test
    void everyActionUsedByTheViewsIsHandled() throws Exception {
        Set<String> actions = new TreeSet<>();
        Pattern call = Pattern.compile("ui\\.(?:<[^>]+>)?(?:ask|run|list)\\(\"(\\w+)\"");
        try (Stream<Path> files = Files.list(Path.of("src/main/java/com/resala/gui"))) {
            for (Path f : files.filter(p -> p.toString().endsWith("View.java") || p.toString().endsWith("MainWindow.java")).toList()) {
                Matcher m = call.matcher(Files.readString(f));
                while (m.find()) {
                    actions.add(m.group(1));
                }
            }
        }
        assertTrue(actions.size() > 50, "found " + actions);

        ResalaFacade facade = new ResalaFacade(TestDb.fresh());
        facade.login("admin", "admin");
        Controller controller = new AppController(facade);
        for (String action : actions) {
            if (action.equals("logout")) {
                continue;
            }
            try {
                controller.handle(action, Map.of());
            } catch (RuntimeException e) {
                assertFalse(String.valueOf(e.getMessage()).startsWith("Unknown action"), action + " is not handled");
            }
        }
    }
}
