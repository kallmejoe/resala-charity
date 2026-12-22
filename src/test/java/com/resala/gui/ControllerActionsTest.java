package com.resala.gui;

import com.resala.TestApp;
import com.resala.controller.AccountController;
import com.resala.controller.AdminController;
import com.resala.controller.AppController;
import com.resala.controller.BeneficiaryController;
import com.resala.controller.DonationController;
import com.resala.controller.EventController;
import com.resala.controller.ReportController;
import com.resala.controller.VolunteerController;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

// every action the gui sends reaches a controller that handles it
class ControllerActionsTest {

    @Test
    void everyActionUsedByTheViewsIsHandled() throws Exception {
        Set<String> actions = new TreeSet<>();
        Pattern call = Pattern.compile("ui\\.(?:<[^>]+>)?(?:ask|askQuietly|run|list)\\(\"(\\w+)\"");
        try (Stream<Path> files = Files.list(Path.of("src/main/java/com/resala/gui"))) {
            for (Path f : files.filter(p -> p.toString().endsWith("View.java") || p.toString().endsWith("MainWindow.java")).toList()) {
                Matcher m = call.matcher(Files.readString(f));
                while (m.find()) {
                    actions.add(m.group(1));
                }
            }
        }
        assertTrue(actions.size() > 50, "found " + actions);
        AppController app = TestApp.fresh();
        TestApp.login(app, "admin", "admin");
        for (String action : actions) {
            if (action.equals("logout")) {
                continue;
            }
            try {
                app.handle(action, Map.of());
            } catch (RuntimeException e) {
                assertFalse(String.valueOf(e.getMessage()).startsWith("Unknown action"), action + " is not handled");
            }
        }
    }

    // each controller's list of actions matches the cases in its switch
    @Test
    void eachControllerListsExactlyTheActionsItHandles() throws Exception {
        Map<String, List<String>> lists = Map.of(
            "AccountController", AccountController.ACTIONS,
            "AdminController", AdminController.ACTIONS,
            "DonationController", DonationController.ACTIONS,
            "EventController", EventController.ACTIONS,
            "VolunteerController", VolunteerController.ACTIONS,
            "BeneficiaryController", BeneficiaryController.ACTIONS,
            "ReportController", ReportController.ACTIONS);
        Pattern caseLabel = Pattern.compile("case \"(\\w+)\":");
        for (Map.Entry<String, List<String>> entry : lists.entrySet()) {
            String source = Files.readString(Path.of("src/main/java/com/resala/controller/" + entry.getKey() + ".java"));
            Set<String> cases = new TreeSet<>();
            Matcher m = caseLabel.matcher(source);
            while (m.find()) {
                cases.add(m.group(1));
            }
            assertEquals(new TreeSet<>(entry.getValue()), cases, entry.getKey());
        }
    }
}
