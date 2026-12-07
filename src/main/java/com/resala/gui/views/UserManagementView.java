package com.resala.gui.views;

import com.resala.auth.AuthService;
import com.resala.auth.Role;
import com.resala.auth.SecurityContext;
import com.resala.auth.User;
import com.resala.gui.AppShell;
import com.resala.gui.BaseView;
import com.resala.gui.components.DataTable;
import com.resala.gui.components.FormDialog;
import com.resala.gui.components.Toast;
import com.resala.gui.components.Toolbar;
import javafx.collections.FXCollections;
import javafx.scene.control.Button;
import javafx.scene.layout.HBox;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

public class UserManagementView extends BaseView {

    private final AppShell appShell;
    private final AuthService authService;
    private final DataTable<User> usersTable;
    private final Button primaryActionButton;

    @SuppressWarnings("unchecked")
    public UserManagementView(AppShell appShell, AuthService authService) {
        super(createToolbar(), createUsersTable());

        this.appShell = appShell;
        this.authService = authService;
        this.usersTable = (DataTable<User>) this.table;

        Button toggleActiveBtn = Toolbar.ghost("Enable / Disable", e -> toggleSelectedActive());
        Button switchRoleBtn = Toolbar.ghost("Switch Role", e -> switchSelectedRole());
        Button changeMyPassBtn = Toolbar.ghost("Change My Password", e -> showChangePasswordDialog());
        toolbar.getChildren().addAll(toggleActiveBtn, switchRoleBtn, changeMyPassBtn);

        this.primaryActionButton = Toolbar.primary("Add User", e -> showAddUserDialog());
    }

    @Override
    public Button getPrimaryAction() {
        return primaryActionButton;
    }

    private static HBox createToolbar() {
        return Toolbar.of();
    }

    private static DataTable<User> createUsersTable() {
        return DataTable.<User>builder()
            .column("ID", 60, (Function<User, String>) u -> String.valueOf(u.getId()))
            .column("Username", 160, User::getUsername)
            .column("Email", 220, User::getEmail)
            .column("Role", 90, (Function<User, String>) u -> u.getRole().name())
            .column("Status", 90, (Function<User, String>) u -> u.isActive() ? "Active" : "Disabled")
            .column("Created", 170, (Function<User, String>) u -> u.getCreatedAt() != null ? u.getCreatedAt() : "")
            .items(FXCollections.observableArrayList())
            .build();
    }

    private void showAddUserDialog() {
        var fields = List.of(
            new FormDialog.Field("username", "Username", FormDialog.Type.TEXT, true),
            new FormDialog.Field("email", "Email", FormDialog.Type.TEXT, true),
            new FormDialog.Field("password", "Password", FormDialog.Type.PASSWORD, true, "Enter password"),
            new FormDialog.Field("role", "Role", FormDialog.Type.COMBO, true, Role.USER.name(), Role.ADMIN.name())
        );

        Optional<Map<String, Object>> result = FormDialog.show(appShell.getStage(), "Add User", fields);
        result.ifPresent(map -> {
            try {
                String username = (String) map.get("username");
                String email = (String) map.get("email");
                String password = (String) map.get("password");
                Role role = Role.valueOf((String) map.get("role"));

                User created = authService.register(username, email, password, role);
                refresh();
                appShell.getToast().show(appShell.getStage(),
                    "User '" + created.getUsername() + "' (" + created.getRole() + ") created.",
                    Toast.Type.SUCCESS);
            } catch (Exception ex) {
                appShell.getToast().show(appShell.getStage(), "Error: " + ex.getMessage(), Toast.Type.ERROR);
            }
        });
    }

    private void toggleSelectedActive() {
        User selected = usersTable.getTableView().getSelectionModel().getSelectedItem();
        if (selected == null) {
            appShell.getToast().show(appShell.getStage(), "Select a user first.", Toast.Type.WARNING);
            return;
        }

        User current = SecurityContext.getInstance().getCurrentUser();
        if (current != null && current.getId() == selected.getId()) {
            appShell.getToast().show(appShell.getStage(),
                "You cannot disable your own currently signed-in account.", Toast.Type.WARNING);
            return;
        }

        boolean nextActive = !selected.isActive();
        String action = nextActive ? "Enable" : "Disable";
        if (!appShell.getConfirmDialog().ask(appShell.getStage(),
                action + " Account",
                action + " account '" + selected.getUsername() + "'?")) {
            return;
        }

        try {
            authService.setUserActive(selected.getId(), nextActive);
            refresh();
            appShell.getToast().show(appShell.getStage(),
                "Account '" + selected.getUsername() + "' is now " + (nextActive ? "Active." : "Disabled."),
                Toast.Type.SUCCESS);
        } catch (Exception ex) {
            appShell.getToast().show(appShell.getStage(), "Error: " + ex.getMessage(), Toast.Type.ERROR);
        }
    }

    private void switchSelectedRole() {
        User selected = usersTable.getTableView().getSelectionModel().getSelectedItem();
        if (selected == null) {
            appShell.getToast().show(appShell.getStage(), "Select a user first.", Toast.Type.WARNING);
            return;
        }

        User current = SecurityContext.getInstance().getCurrentUser();
        if (current != null && current.getId() == selected.getId()) {
            appShell.getToast().show(appShell.getStage(),
                "You cannot change your own role while signed in.", Toast.Type.WARNING);
            return;
        }

        Role targetRole = selected.getRole() == Role.ADMIN ? Role.USER : Role.ADMIN;
        if (!appShell.getConfirmDialog().ask(appShell.getStage(),
                "Change Role",
                "Change '" + selected.getUsername() + "' from " + selected.getRole() + " to " + targetRole + "?")) {
            return;
        }

        try {
            authService.updateUserRole(selected.getId(), targetRole);
            refresh();
            appShell.getToast().show(appShell.getStage(),
                "Updated '" + selected.getUsername() + "' to " + targetRole + ".",
                Toast.Type.SUCCESS);
        } catch (Exception ex) {
            appShell.getToast().show(appShell.getStage(), "Error: " + ex.getMessage(), Toast.Type.ERROR);
        }
    }

    private void showChangePasswordDialog() {
        User current = SecurityContext.getInstance().getCurrentUser();
        if (current == null) {
            appShell.getToast().show(appShell.getStage(), "No user is signed in.", Toast.Type.WARNING);
            return;
        }

        var fields = List.of(
            new FormDialog.Field("oldPassword", "Current Password", FormDialog.Type.PASSWORD, true, "Current password"),
            new FormDialog.Field("newPassword", "New Password", FormDialog.Type.PASSWORD, true, "New password"),
            new FormDialog.Field("confirmPassword", "Confirm New Password", FormDialog.Type.PASSWORD, true, "Confirm new password")
        );

        Optional<Map<String, Object>> result = FormDialog.show(appShell.getStage(), "Change Password", fields);
        result.ifPresent(map -> {
            String oldPass = (String) map.get("oldPassword");
            String newPass = (String) map.get("newPassword");
            String confirmPass = (String) map.get("confirmPassword");

            if (!newPass.equals(confirmPass)) {
                appShell.getToast().show(appShell.getStage(), "New passwords do not match.", Toast.Type.ERROR);
                return;
            }

            try {
                authService.changePassword(current.getId(), oldPass, newPass);
                appShell.getToast().show(appShell.getStage(), "Password updated successfully.", Toast.Type.SUCCESS);
            } catch (Exception ex) {
                appShell.getToast().show(appShell.getStage(), "Error: " + ex.getMessage(), Toast.Type.ERROR);
            }
        });
    }

    @Override
    public void refresh() {
        List<User> users = authService.listUsers();
        usersTable.getTableView().setItems(FXCollections.observableArrayList(users));
        usersTable.getTableView().refresh();
    }
}
