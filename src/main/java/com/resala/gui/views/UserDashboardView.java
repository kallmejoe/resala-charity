package com.resala.gui.views;

import com.resala.auth.AuthService;
import com.resala.auth.Role;
import com.resala.auth.SecurityContext;
import com.resala.auth.User;
import com.resala.controller.DonationController;
import com.resala.controller.PaymentController;
import com.resala.controller.VolunteerController;
import com.resala.donation.Donation;
import com.resala.donation.DonationRequest;
import com.resala.event.EventRegistration;
import com.resala.gui.GuiServices;
import com.resala.gui.components.ConfirmDialog;
import com.resala.gui.components.DataTable;
import com.resala.gui.components.FormDialog;
import com.resala.gui.components.ModalOverlay;
import com.resala.gui.components.PreviewDialog;
import com.resala.gui.components.Toast;
import com.resala.gui.components.Toolbar;
import com.resala.model.DonationType;
import com.resala.model.Donor;
import com.resala.model.Event;
import com.resala.model.Skill;
import com.resala.model.Volunteer;
import com.resala.model.VolunteerEventAssignment;
import com.resala.payment.CardDetails;
import com.resala.payment.CardPaymentMethod;
import com.resala.payment.PaymentInstrument;
import com.resala.payment.PaymentMethod;
import com.resala.payment.PaymentOutcome;
import com.resala.payment.PaymentStatus;
import com.resala.payment.WalletDetails;
import com.resala.payment.WalletPaymentMethod;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.SVGPath;
import javafx.stage.Stage;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;

public class UserDashboardView {

    private enum Screen {
        HOME,
        VOLUNTEERING,
        DONATION,
        PROFILE
    }

    // Crisp Lucide-style vector icon paths (24x24 viewBox) — no emojis
    private static final String[] ICON_VOLUNTEERING = {
        "M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2",
        "M9 11a4 4 0 1 0 0-8 4 4 0 0 0 0 8Z",
        "M22 21v-2a4 4 0 0 0-3-3.87",
        "M16 3.13a4 4 0 0 1 0 7.75"
    };
    private static final String[] ICON_DONATION = {
        "M 11 14 h 2 a 2 2 0 1 0 0 -4 h -3 c -0.6 0 -1.1 0.2 -1.4 0.6 L 3 16",
        "M 7 20 l 1.6 -1.4 c 0.3 -0.4 0.8 -0.6 1.4 -0.6 h 4 c 1.1 0 2.1 -0.4 2.8 -1.2 l 4.6 -4.4 a 2 2 0 0 0 -2.75 -2.91 l -4.2 3.9",
        "M 2 15 L 8 21",
        "M 19.5 8.5 c 0.7 -0.7 1.5 -1.6 1.5 -2.7 A 2.73 2.73 0 0 0 16 4 a 2.78 2.78 0 0 0 -5 1.8 c 0 1.2 0.8 2 1.5 2.8 L 16 12 Z"
    };
    private static final String[] ICON_PROFILE = {
        "M19 21v-2a4 4 0 0 0-4-4H9a4 4 0 0 0-4 4v2",
        "M12 11a4 4 0 1 0 0-8 4 4 0 0 0 0 8Z"
    };
    private static final String[] ICON_ARROW_LEFT = {
        "M19 12H5",
        "M12 19l-7-7 7-7"
    };
    private static final String[] ICON_ARROW_RIGHT = {
        "M5 12h14",
        "M12 5l7 7-7 7"
    };
    private static final String[] ICON_LOGOUT = {
        "M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4",
        "M16 17l5-5-5-5",
        "M21 12H9"
    };
    private static final String[] ICON_MOON = {
        "M 12 3 a 6 6 0 0 0 9 9 9 9 0 1 1 -9 -9 Z"
    };
    private static final String[] ICON_SUN = {
        "M 12 8 A 4 4 0 1 0 12 16 A 4 4 0 1 0 12 8 Z",
        "M 12 2 v 2",
        "M 12 20 v 2",
        "M 4.93 4.93 l 1.41 1.41",
        "M 17.66 17.66 l 1.41 1.41",
        "M 2 12 h 2",
        "M 20 12 h 2",
        "M 6.34 17.66 l -1.41 1.41",
        "M 19.07 4.93 l -1.41 1.41"
    };

    private final Stage stage;
    private final AuthService authService;
    private final DonationController donationController;
    private final PaymentController paymentController;
    private final VolunteerController volunteerController;
    private final Runnable onLogout;
    private final Consumer<Boolean> onThemeChanged;
    private boolean darkTheme;

    private final Toast toast = new Toast();
    private final ConfirmDialog confirmDialog = new ConfirmDialog();

    private StackPane rootPane;
    private StackPane modalOverlay;
    private StackPane contentHost;
    private Button backBtn;
    private Label topBarTitle;

    // Volunteering form state
    private TextField volNameField;
    private TextField volEmailField;
    private TextField volPhoneField;
    private ComboBox<SkillOption> volSkillCombo;
    private ComboBox<EventOption> volEventCombo;
    private Label volBanner;

    // Donation form state
    private TextField donorNameField;
    private TextField donorEmailField;
    private TextField donorPhoneField;
    private ComboBox<DonationType> donationTypeCombo;
    private TextField amountField;
    private TextField referenceField;
    private TextField itemDescField;
    private TextField quantityField;
    private TextField estValueField;
    private TextArea notesArea;
    private VBox amountBox;
    private VBox referenceBox;
    private VBox inKindFieldsBox;
    private Label donationBanner;

    // Profile history state
    private DataTable<Donation> donationHistoryTable;
    private DataTable<VolunteerEventAssignment> volunteerHistoryTable;
    private Label volunteerProfileStatusLabel;
    private FlowPane volunteerSkillsBox;

    private record SkillOption(int id, String name) {
        @Override
        public String toString() {
            return name;
        }
    }

    private record EventOption(Integer id, String label) {
        @Override
        public String toString() {
            return label;
        }
    }

    public UserDashboardView(Stage stage,
                             GuiServices services,
                             boolean darkTheme,
                             Runnable onLogout,
                             Consumer<Boolean> onThemeChanged) {
        this.stage = stage;
        this.authService = services.authService();
        this.donationController = services.donationController();
        this.paymentController = services.paymentController();
        this.volunteerController = services.volunteerController();
        this.darkTheme = darkTheme;
        this.onLogout = onLogout;
        this.onThemeChanged = onThemeChanged;
    }

    public void show() {
        double width = stage.isShowing() && stage.getWidth() > 200 ? stage.getWidth() : 1280;
        double height = stage.isShowing() && stage.getHeight() > 200 ? stage.getHeight() : 800;

        StackPane root = buildRoot();
        if (darkTheme) {
            root.getStyleClass().add("dark-theme");
        }

        Scene scene = new Scene(root, width, height);
        scene.getProperties().put(ModalOverlay.OVERLAY_PROPERTY, modalOverlay);
        scene.getStylesheets().add(getClass().getResource("/styles.css").toExternalForm());

        stage.setTitle("Resala Charity System");
        GuiServices.applyAppIcons(stage);
        stage.setScene(scene);
        if (!stage.isShowing()) {
            stage.show();
        }

        navigateTo(Screen.HOME);
    }

    private StackPane buildRoot() {
        BorderPane layout = new BorderPane();
        layout.getStyleClass().addAll("root", "portal-canvas");
        layout.setTop(buildTopBar());

        contentHost = new StackPane();
        contentHost.getStyleClass().add("portal-canvas");
        layout.setCenter(contentHost);

        modalOverlay = new StackPane();
        modalOverlay.getStyleClass().add("modal-overlay");
        modalOverlay.setVisible(false);
        modalOverlay.setManaged(false);

        rootPane = new StackPane(layout, modalOverlay);
        rootPane.getStyleClass().add("root");
        return rootPane;
    }

    private HBox buildTopBar() {
        HBox topBar = new HBox(14);
        topBar.getStyleClass().add("portal-topbar");
        topBar.setAlignment(Pos.CENTER_LEFT);

        backBtn = new Button("Back", vectorIcon(ICON_ARROW_LEFT, 15, "inline-icon"));
        backBtn.getStyleClass().addAll("btn", "btn-ghost");
        backBtn.setGraphicTextGap(8);
        backBtn.setOnAction(e -> navigateTo(Screen.HOME));
        setVisibleManaged(backBtn, false);

        topBarTitle = new Label("Resala Charity");
        topBarTitle.getStyleClass().add("portal-brand");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Button themeBtn = new Button();
        themeBtn.getStyleClass().addAll("btn", "btn-ghost", "icon-btn");
        updateThemeButton(themeBtn);
        themeBtn.setOnAction(e -> {
            darkTheme = !darkTheme;
            if (darkTheme) {
                if (!rootPane.getStyleClass().contains("dark-theme")) {
                    rootPane.getStyleClass().add("dark-theme");
                }
            } else {
                rootPane.getStyleClass().remove("dark-theme");
            }
            updateThemeButton(themeBtn);
            if (onThemeChanged != null) {
                onThemeChanged.accept(darkTheme);
            }
        });

        topBar.getChildren().addAll(backBtn, topBarTitle, spacer, themeBtn);
        return topBar;
    }

    private void updateThemeButton(Button themeBtn) {
        themeBtn.setGraphic(vectorIcon(darkTheme ? ICON_SUN : ICON_MOON, 18, "inline-icon"));
        themeBtn.setTooltip(new Tooltip(darkTheme ? "Switch to Light Theme" : "Switch to Dark Theme"));
    }

    private void navigateTo(Screen screen) {
        boolean isHome = screen == Screen.HOME;
        setVisibleManaged(backBtn, !isHome);

        switch (screen) {
            case HOME -> {
                topBarTitle.setText("Resala Charity");
                contentHost.getChildren().setAll(buildHomePillars());
            }
            case VOLUNTEERING -> {
                topBarTitle.setText("Volunteering");
                contentHost.getChildren().setAll(buildVolunteeringView());
                loadVolunteeringOptions();
            }
            case DONATION -> {
                topBarTitle.setText("Donation");
                contentHost.getChildren().setAll(buildDonationView());
            }
            case PROFILE -> {
                topBarTitle.setText("Account / Profile");
                contentHost.getChildren().setAll(buildProfileView());
                refreshProfileHistory();
            }
        }
    }

    // -------------------------------------------------------------------------
    // Home: 3-Column Vertical Pillars Layout
    // -------------------------------------------------------------------------

    private Node buildHomePillars() {
        GridPane grid = new GridPane();
        grid.setHgap(24);
        grid.setVgap(24);
        grid.setPadding(new Insets(32, 44, 48, 44));
        grid.setAlignment(Pos.CENTER);
        grid.setMaxWidth(1060);
        grid.setMaxHeight(Region.USE_PREF_SIZE);

        for (int i = 0; i < 3; i++) {
            ColumnConstraints col = new ColumnConstraints();
            col.setPercentWidth(100.0 / 3.0);
            col.setHgrow(Priority.ALWAYS);
            grid.getColumnConstraints().add(col);
        }

        VBox volunteeringPillar = buildPillarCard(
            ICON_VOLUNTEERING,
            "Volunteering",
            () -> navigateTo(Screen.VOLUNTEERING)
        );

        VBox donationPillar = buildPillarCard(
            ICON_DONATION,
            "Donation",
            () -> navigateTo(Screen.DONATION)
        );

        VBox profilePillar = buildPillarCard(
            ICON_PROFILE,
            "Account / Profile",
            () -> navigateTo(Screen.PROFILE)
        );

        grid.add(volunteeringPillar, 0, 0);
        grid.add(donationPillar, 1, 0);
        grid.add(profilePillar, 2, 0);

        StackPane container = new StackPane(grid);
        container.setAlignment(Pos.CENTER);
        return container;
    }

    private VBox buildPillarCard(String[] iconPaths,
                                 String actionText,
                                 Runnable onSelect) {
        VBox card = new VBox(20);
        card.getStyleClass().add("pillar-card");
        card.setAlignment(Pos.CENTER);
        card.setMinHeight(320);
        card.setPrefHeight(360);
        card.setMaxHeight(380);
        card.setMaxWidth(Double.MAX_VALUE);

        StackPane iconWrap = new StackPane(vectorIcon(iconPaths, 96, "pillar-icon"));
        iconWrap.getStyleClass().add("pillar-icon-wrap");

        Region spacer = new Region();
        VBox.setVgrow(spacer, Priority.ALWAYS);

        HBox actionRow = new HBox(8,
            new Label(actionText) {{ getStyleClass().add("pillar-action"); }},
            vectorIcon(ICON_ARROW_RIGHT, 16, "inline-icon")
        );
        actionRow.setAlignment(Pos.CENTER);

        Region topSpacer = new Region();
        VBox.setVgrow(topSpacer, Priority.ALWAYS);

        card.getChildren().addAll(topSpacer, iconWrap, spacer, actionRow);
        card.setOnMouseClicked(e -> onSelect.run());
        return card;
    }

    // -------------------------------------------------------------------------
    // View 1: Volunteering Form
    // -------------------------------------------------------------------------

    private Node buildVolunteeringView() {
        User current = SecurityContext.getInstance().getCurrentUser();
        Optional<Volunteer> existingProfile = volunteerController.getMyVolunteerProfile();

        VBox card = new VBox(16);
        card.getStyleClass().add("section-card");
        card.setMaxWidth(600);
        card.setMinWidth(440);

        Label title = new Label("Volunteering Form");
        title.getStyleClass().add("card-title");
        Label subtitle = new Label("Choose a skill and optionally pick an open activity to volunteer for.");
        subtitle.getStyleClass().add("section-subtitle");
        subtitle.setWrapText(true);

        volBanner = new Label();
        volBanner.setWrapText(true);
        volBanner.setMaxWidth(Double.MAX_VALUE);
        setVisibleManaged(volBanner, false);

        String defaultName = existingProfile.map(Volunteer::getName)
            .orElse(current != null ? current.getUsername() : "");
        String defaultEmail = current != null && current.getEmail() != null ? current.getEmail() : "";
        String defaultPhone = existingProfile.map(Volunteer::getPhone).orElse("");

        volNameField = new TextField(defaultName);
        volNameField.getStyleClass().add("input");
        volNameField.setPromptText("Your full name");

        volEmailField = new TextField(defaultEmail);
        volEmailField.getStyleClass().add("input");
        volEmailField.setEditable(false);
        volEmailField.setDisable(true);

        volPhoneField = new TextField(defaultPhone != null ? defaultPhone : "");
        volPhoneField.getStyleClass().add("input");
        volPhoneField.setPromptText("Optional phone number");

        HBox contactRow = new HBox(12,
            growField("Account Email", volEmailField),
            growField("Phone (optional)", volPhoneField)
        );

        volSkillCombo = new ComboBox<>();
        volSkillCombo.setMaxWidth(Double.MAX_VALUE);

        volEventCombo = new ComboBox<>();
        volEventCombo.setMaxWidth(Double.MAX_VALUE);

        Button submitBtn = new Button("Submit Volunteering Form");
        submitBtn.getStyleClass().addAll("btn", "btn-primary", "auth-submit-btn");
        submitBtn.setOnAction(e -> handleVolunteeringSubmit());

        HBox actions = new HBox(submitBtn);
        actions.setAlignment(Pos.CENTER_RIGHT);

        card.getChildren().addAll(
            title, subtitle, volBanner,
            fieldBlock("Full Name", volNameField),
            contactRow,
            fieldBlock("Skill / Area of Help", volSkillCombo),
            fieldBlock("Activity / Open Event", volEventCombo),
            actions
        );

        return centeredScroll(card);
    }

    private void loadVolunteeringOptions() {
        List<Skill> skills = volunteerController.listSkills();
        volSkillCombo.getItems().setAll(skills.stream().map(s -> new SkillOption(s.getId(), s.getName())).toList());
        if (!volSkillCombo.getItems().isEmpty()) {
            volSkillCombo.getSelectionModel().selectFirst();
        }

        List<Event> openEvents = volunteerController.listOpenEvents();
        volEventCombo.getItems().clear();
        volEventCombo.getItems().add(new EventOption(null, "General Volunteer Application (Any upcoming event)"));
        for (Event ev : openEvents) {
            volEventCombo.getItems().add(new EventOption(
                (int) ev.getId(),
                ev.getTitle() + "  (" + ev.getDate() + " · " + ev.getHours() + " hrs)"
            ));
        }
        volEventCombo.getSelectionModel().selectFirst();
    }

    private void handleVolunteeringSubmit() {
        setVisibleManaged(volBanner, false);

        String name = volNameField.getText() != null ? volNameField.getText().trim() : "";
        String phone = volPhoneField.getText() != null ? volPhoneField.getText().trim() : "";
        SkillOption skill = volSkillCombo.getValue();
        EventOption event = volEventCombo.getValue();

        if (name.isEmpty()) {
            showBanner(volBanner, "Please enter your full name.", true);
            return;
        }
        if (skill == null) {
            showBanner(volBanner, "Please select a volunteering skill.", true);
            return;
        }

        try {
            Integer eventId = event != null ? event.id() : null;
            volunteerController.submitMyVolunteerApplication(
                name,
                phone.isEmpty() ? null : phone,
                skill.id(),
                eventId
            );

            if (eventId != null) {
                Optional<EventRegistration> reg = volunteerController.getMyEventRegistration(eventId);
                String ticketMsg = reg.map(r -> " Ticket: " + r.getTicketRef()).orElse("");
                showBanner(volBanner, "Volunteering application submitted for " + event.label() + "." + ticketMsg, false);
                toast.show(stage, "Volunteering registration confirmed!" + ticketMsg, Toast.Type.SUCCESS);
            } else {
                showBanner(volBanner, "Volunteer profile saved with skill '" + skill.name() + "'.", false);
                toast.show(stage, "Volunteering application submitted.", Toast.Type.SUCCESS);
            }
            loadVolunteeringOptions();
        } catch (Exception ex) {
            showBanner(volBanner, ex.getMessage(), true);
            toast.show(stage, "Error: " + ex.getMessage(), Toast.Type.ERROR);
        }
    }

    // -------------------------------------------------------------------------
    // View 2: Donation Form
    // -------------------------------------------------------------------------

    private Node buildDonationView() {
        User current = SecurityContext.getInstance().getCurrentUser();

        VBox card = new VBox(15);
        card.getStyleClass().add("section-card");
        card.setMaxWidth(600);
        card.setMinWidth(440);

        Label title = new Label("Donation Form");
        title.getStyleClass().add("card-title");
        Label subtitle = new Label("Submit an online, check, or in-kind donation to Resala.");
        subtitle.getStyleClass().add("section-subtitle");

        donationBanner = new Label();
        donationBanner.setWrapText(true);
        donationBanner.setMaxWidth(Double.MAX_VALUE);
        setVisibleManaged(donationBanner, false);

        donorNameField = new TextField(current != null ? current.getUsername() : "");
        donorNameField.getStyleClass().add("input");
        donorNameField.setPromptText("Your full name");

        donorEmailField = new TextField(current != null && current.getEmail() != null ? current.getEmail() : "");
        donorEmailField.getStyleClass().add("input");
        donorEmailField.setEditable(false);
        donorEmailField.setDisable(true);

        donorPhoneField = new TextField();
        donorPhoneField.getStyleClass().add("input");
        donorPhoneField.setPromptText("Optional phone number");

        HBox contactRow = new HBox(12,
            growField("Account Email", donorEmailField),
            growField("Phone (optional)", donorPhoneField)
        );

        donationTypeCombo = new ComboBox<>();
        donationTypeCombo.getItems().addAll(DonationType.ONLINE, DonationType.CHECK, DonationType.IN_KIND);
        donationTypeCombo.setValue(DonationType.ONLINE);
        donationTypeCombo.setMaxWidth(Double.MAX_VALUE);

        amountField = new TextField();
        amountField.getStyleClass().add("input");
        amountField.setPromptText("e.g. 250.00");
        amountBox = fieldBlock("Amount (EGP)", amountField);

        referenceField = new TextField();
        referenceField.getStyleClass().add("input");
        referenceField.setPromptText("Check / transfer reference (optional)");
        referenceBox = fieldBlock("Check Reference", referenceField);

        itemDescField = new TextField();
        itemDescField.getStyleClass().add("input");
        itemDescField.setPromptText("e.g. Winter blankets, food boxes");

        quantityField = new TextField();
        quantityField.getStyleClass().add("input");
        quantityField.setPromptText("e.g. 5");

        estValueField = new TextField();
        estValueField.getStyleClass().add("input");
        estValueField.setPromptText("Optional estimated value in EGP");

        inKindFieldsBox = new VBox(12,
            fieldBlock("Item Description", itemDescField),
            new HBox(12, growField("Quantity", quantityField), growField("Estimated Value (EGP)", estValueField))
        );

        notesArea = new TextArea();
        notesArea.setPrefRowCount(2);
        notesArea.setWrapText(true);
        notesArea.setPromptText("Optional note or dedication");

        donationTypeCombo.valueProperty().addListener((obs, oldVal, newVal) -> updateDonationFormFields(newVal));
        updateDonationFormFields(DonationType.ONLINE);

        Button submitBtn = new Button("Submit Donation");
        submitBtn.getStyleClass().addAll("btn", "btn-primary", "auth-submit-btn");
        submitBtn.setOnAction(e -> handleDonateSubmit());

        HBox actions = new HBox(submitBtn);
        actions.setAlignment(Pos.CENTER_RIGHT);

        card.getChildren().addAll(
            title, subtitle, donationBanner,
            fieldBlock("Donor Name", donorNameField),
            contactRow,
            fieldBlock("Donation Type", donationTypeCombo),
            amountBox,
            referenceBox,
            inKindFieldsBox,
            fieldBlock("Notes (optional)", notesArea),
            actions
        );

        return centeredScroll(card);
    }

    private void updateDonationFormFields(DonationType type) {
        boolean isOnline = type == DonationType.ONLINE;
        boolean isCheck = type == DonationType.CHECK;
        boolean isInKind = type == DonationType.IN_KIND;

        setVisibleManaged(amountBox, isOnline || isCheck);
        setVisibleManaged(referenceBox, isCheck);
        setVisibleManaged(inKindFieldsBox, isInKind);
    }

    private void handleDonateSubmit() {
        setVisibleManaged(donationBanner, false);
        try {
            String donorName = donorNameField.getText() != null ? donorNameField.getText().trim() : "";
            String donorEmail = donorEmailField.getText() != null ? donorEmailField.getText().trim() : "";
            String donorPhone = donorPhoneField.getText() != null ? donorPhoneField.getText().trim() : "";
            if (donorName.isEmpty()) {
                showBanner(donationBanner, "Please enter your name.", true);
                return;
            }

            Donor donor = resolveOrCreateDonor(donorName, donorEmail, donorPhone);
            DonationType type = donationTypeCombo.getValue();
            String notes = blankToNull(notesArea.getText());

            if (type == DonationType.ONLINE) {
                long amountMinor = parseMinorUnits(amountField.getText());
                processOnlineDonation(donor.getId(), amountMinor, notes);
                return;
            }

            DonationRequest request;
            if (type == DonationType.IN_KIND) {
                String itemDesc = blankToNull(itemDescField.getText());
                if (itemDesc == null) {
                    throw new IllegalArgumentException("Item description is required for in-kind donations.");
                }
                int qty;
                try {
                    qty = Integer.parseInt(quantityField.getText().trim());
                } catch (Exception ex) {
                    throw new IllegalArgumentException("Quantity must be a positive whole number.");
                }
                if (qty <= 0) {
                    throw new IllegalArgumentException("Quantity must be positive.");
                }
                Long estMinor = null;
                if (estValueField.getText() != null && !estValueField.getText().isBlank()) {
                    estMinor = parseMinorUnits(estValueField.getText());
                }
                request = new DonationRequest(
                    donor.getId(), DonationType.IN_KIND, 0L, itemDesc, qty, estMinor,
                    null, LocalDate.now(), notes
                );
            } else {
                long amountMinor = parseMinorUnits(amountField.getText());
                String ref = blankToNull(referenceField.getText());
                request = new DonationRequest(
                    donor.getId(), DonationType.CHECK, amountMinor, null, null, null,
                    ref, LocalDate.now(), notes
                );
            }

            Donation saved = donationController.recordDonation(request);
            clearDonationInputs();
            showBanner(donationBanner, "Thank you! Donation #" + saved.getId() + " has been recorded.", false);
            toast.show(stage, "Donation #" + saved.getId() + " recorded.", Toast.Type.SUCCESS);
            PreviewDialog.show(stage, modalOverlay, "Donation Receipt", donationController.receipt(saved.getId()));
        } catch (Exception ex) {
            showBanner(donationBanner, ex.getMessage(), true);
            toast.show(stage, "Error: " + ex.getMessage(), Toast.Type.ERROR);
        }
    }

    private void processOnlineDonation(long donorId, long amountMinor, String notes) {
        PaymentMethod method = choosePaymentMethod();
        if (method == null) {
            toast.show(stage, "Payment cancelled.", Toast.Type.INFO);
            return;
        }

        PaymentInstrument instrument = (method instanceof CardPaymentMethod)
            ? promptCardDetails()
            : (method instanceof WalletPaymentMethod)
                ? promptWalletDetails()
                : null;
        if (method.requiresToken() && instrument == null) {
            toast.show(stage, "Payment cancelled.", Toast.Type.INFO);
            return;
        }

        String token = method.tokenize(instrument);
        String reference = UUID.randomUUID().toString();
        PaymentOutcome outcome = paymentController.payDonation(
            donorId, amountMinor, method, token, reference, notes
        );

        while (outcome.status() == PaymentStatus.PENDING && outcome.canRetry()) {
            boolean retry = confirmDialog.ask(stage, "Payment Pending",
                "Payment is pending:\n" + outcome.message() + "\n\nRetry with the same reference?");
            if (!retry) {
                showBanner(donationBanner, "Payment pending. Reference: " + reference, true);
                return;
            }
            outcome = paymentController.payDonation(donorId, amountMinor, method, token, reference, notes);
        }

        if (!outcome.isPaid()) {
            showBanner(donationBanner, "Payment failed: " + outcome.message(), true);
            toast.show(stage, "Payment failed: " + outcome.message(), Toast.Type.ERROR);
            return;
        }

        long donationId = outcome.referenceId();
        long feeMinor = paymentController.getPayment(outcome.paymentId()).getFeeMinor();
        String feeText = feeMinor > 0 ? " (fee " + String.format("%.2f", feeMinor / 100.0) + " EGP)" : "";
        clearDonationInputs();
        showBanner(donationBanner, "Payment approved! Donation #" + donationId + " recorded." + feeText, false);
        toast.show(stage, "Donation #" + donationId + " recorded.", Toast.Type.SUCCESS);

        try {
            PreviewDialog.show(stage, modalOverlay, "Donation Receipt", donationController.receipt(donationId));
        } catch (Exception ignored) {}
    }

    private Donor resolveOrCreateDonor(String name, String email, String phone) {
        if (!email.isBlank()) {
            List<Donor> matches = donationController.findDonors(email);
            for (Donor d : matches) {
                if (d.getEmail() != null && d.getEmail().equalsIgnoreCase(email)) {
                    return d;
                }
            }
        }
        return donationController.saveDonor(new Donor(
            0L, name, Donor.Type.INDIVIDUAL,
            email.isBlank() ? null : email,
            phone.isBlank() ? null : phone
        ));
    }

    private PaymentMethod choosePaymentMethod() {
        List<PaymentMethod> methods = paymentController.availableMethods();
        if (methods.isEmpty()) {
            throw new IllegalStateException("No payment methods are available.");
        }
        var fields = List.of(new FormDialog.Field("method", "Payment Method", FormDialog.Type.COMBO, true,
            methods.stream().map(PaymentMethod::displayName).toArray()));
        Optional<Map<String, Object>> result = FormDialog.show(stage, "Payment Method", fields);
        if (result.isEmpty()) return null;
        String chosen = (String) result.get().get("method");
        return methods.stream().filter(m -> m.displayName().equals(chosen)).findFirst().orElse(null);
    }

    private CardDetails promptCardDetails() {
        var fields = List.of(
            new FormDialog.Field("holder", "Card Holder", FormDialog.Type.TEXT, true, donorNameField.getText().trim()),
            new FormDialog.Field("number", "Card Number", FormDialog.Type.TEXT, true, "4242 4242 4242 4242"),
            new FormDialog.Field("expiry", "Expiry (MM/YY)", FormDialog.Type.TEXT, true, "12/30"),
            new FormDialog.Field("cvv", "CVV", FormDialog.Type.TEXT, true, "123")
        );
        Optional<Map<String, Object>> result = FormDialog.show(
            stage, "Card Details (demo — nothing is charged)", fields);
        if (result.isEmpty()) return null;
        Map<String, Object> values = result.get();
        return new CardDetails(
            (String) values.get("holder"),
            (String) values.get("number"),
            (String) values.get("expiry"),
            (String) values.get("cvv")
        );
    }

    private WalletDetails promptWalletDetails() {
        var fields = List.of(
            new FormDialog.Field("phone", "Wallet Phone", FormDialog.Type.TEXT, true, "01012345678")
        );
        Optional<Map<String, Object>> result = FormDialog.show(
            stage, "Wallet Details (demo)", fields);
        if (result.isEmpty()) return null;
        return new WalletDetails((String) result.get().get("phone"));
    }

    private void clearDonationInputs() {
        amountField.clear();
        referenceField.clear();
        itemDescField.clear();
        quantityField.clear();
        estValueField.clear();
        notesArea.clear();
    }

    // -------------------------------------------------------------------------
    // View 3: Account / Profile (Donation History, Volunteering History, Log Out)
    // -------------------------------------------------------------------------

    private Node buildProfileView() {
        User current = SecurityContext.getInstance().getCurrentUser();

        // 1. Account Header + Log Out
        HBox accountCard = new HBox(16);
        accountCard.getStyleClass().add("section-card");
        accountCard.setAlignment(Pos.CENTER_LEFT);

        StackPane avatar = new StackPane(vectorIcon(ICON_PROFILE, 24, "inline-icon"));
        avatar.getStyleClass().add("profile-avatar-wrap");

        VBox identityBox = new VBox(4);
        HBox nameRow = new HBox(8);
        nameRow.setAlignment(Pos.CENTER_LEFT);
        Label usernameLabel = new Label(current != null ? current.getUsername() : "Member");
        usernameLabel.getStyleClass().add("card-title");
        Label roleBadge = new Label(current != null ? current.getRole().name() : Role.USER.name());
        roleBadge.getStyleClass().addAll(
            "role-badge",
            current != null && current.getRole() == Role.ADMIN ? "role-badge-admin" : "role-badge-user"
        );
        nameRow.getChildren().addAll(usernameLabel, roleBadge);

        String emailText = current != null && current.getEmail() != null ? current.getEmail() : "";
        String sinceText = current != null && current.getCreatedAt() != null ? "  ·  Member since " + current.getCreatedAt() : "";
        Label metaLabel = new Label(emailText + sinceText);
        metaLabel.getStyleClass().add("section-subtitle");
        identityBox.getChildren().addAll(nameRow, metaLabel);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Button changePassBtn = Toolbar.ghost("Change Password", e -> showChangePasswordDialog());

        Button logoutBtn = new Button("Log Out", vectorIcon(ICON_LOGOUT, 15, "inline-icon-light"));
        logoutBtn.getStyleClass().addAll("btn", "btn-danger");
        logoutBtn.setGraphicTextGap(8);
        logoutBtn.setOnAction(e -> {
            authService.logout();
            if (onLogout != null) {
                onLogout.run();
            }
        });

        accountCard.getChildren().addAll(avatar, identityBox, spacer, changePassBtn, logoutBtn);

        // 2. Donation History
        VBox donationHistoryCard = new VBox(12);
        donationHistoryCard.getStyleClass().add("section-card");

        HBox donationHeader = new HBox(12);
        donationHeader.setAlignment(Pos.CENTER_LEFT);
        VBox donationHeaderText = new VBox(2);
        Label donationTitle = new Label("Donation History");
        donationTitle.getStyleClass().add("card-title");
        Label donationSub = new Label("Your past recorded donations and receipts.");
        donationSub.getStyleClass().add("section-subtitle");
        donationHeaderText.getChildren().addAll(donationTitle, donationSub);

        Region donationSpacer = new Region();
        HBox.setHgrow(donationSpacer, Priority.ALWAYS);

        Button viewReceiptBtn = Toolbar.ghost("View Receipt", e -> showSelectedReceipt());
        donationHeader.getChildren().addAll(donationHeaderText, donationSpacer, viewReceiptBtn);

        donationHistoryTable = DataTable.<Donation>builder()
            .column("ID", 60, (Function<Donation, String>) d -> "#" + d.getId())
            .column("Date", 120, (Function<Donation, String>) d -> d.getDonationDate().toString())
            .column("Type", 100, (Function<Donation, String>) d -> d.getType().name())
            .column("Amount / Item", 220, UserDashboardView::formatDonationValue)
            .column("Status", 110, (Function<Donation, String>) d -> d.getStatus().name())
            .items(FXCollections.observableArrayList())
            .build();
        donationHistoryTable.getTableView().setPrefHeight(210);
        donationHistoryTable.getTableView().setPlaceholder(new Label("No donations recorded yet."));

        donationHistoryCard.getChildren().addAll(donationHeader, donationHistoryTable.getTableView());

        // 3. Volunteering History
        VBox volunteerHistoryCard = new VBox(12);
        volunteerHistoryCard.getStyleClass().add("section-card");

        Label volunteerTitle = new Label("Volunteering History");
        volunteerTitle.getStyleClass().add("card-title");
        volunteerProfileStatusLabel = new Label("No volunteering applications submitted yet.");
        volunteerProfileStatusLabel.getStyleClass().add("section-subtitle");

        volunteerSkillsBox = new FlowPane(8, 8);
        setVisibleManaged(volunteerSkillsBox, false);

        volunteerHistoryTable = DataTable.<VolunteerEventAssignment>builder()
            .column("Event", 240, (Function<VolunteerEventAssignment, String>) a -> a.getEventTitle() != null ? a.getEventTitle() : "Event #" + a.getEventId())
            .column("Skill", 150, (Function<VolunteerEventAssignment, String>) a -> a.getSkillName() != null ? a.getSkillName() : "Skill #" + a.getSkillId())
            .column("Date", 120, (Function<VolunteerEventAssignment, String>) a -> a.getWorkDate() != null ? a.getWorkDate().toString() : "")
            .column("Hours", 90, (Function<VolunteerEventAssignment, String>) a -> a.getHours() + " hrs")
            .items(FXCollections.observableArrayList())
            .build();
        volunteerHistoryTable.getTableView().setPrefHeight(210);
        volunteerHistoryTable.getTableView().setPlaceholder(new Label("No volunteering event activities submitted yet."));

        volunteerHistoryCard.getChildren().addAll(
            volunteerTitle,
            volunteerProfileStatusLabel,
            volunteerSkillsBox,
            volunteerHistoryTable.getTableView()
        );

        VBox stack = new VBox(18, accountCard, donationHistoryCard, volunteerHistoryCard);
        stack.setMaxWidth(920);
        stack.setMinWidth(600);

        return centeredScroll(stack);
    }

    private void refreshProfileHistory() {
        List<Donation> myDonations = donationController.getMyDonations();
        donationHistoryTable.getTableView().setItems(FXCollections.observableArrayList(myDonations));
        donationHistoryTable.getTableView().refresh();

        Optional<Volunteer> volProfile = volunteerController.getMyVolunteerProfile();
        List<Skill> mySkills = volunteerController.getMyVolunteerSkills();
        List<VolunteerEventAssignment> myHistory = volunteerController.getMyVolunteeringHistory();

        if (volProfile.isPresent()) {
            Volunteer v = volProfile.get();
            volunteerProfileStatusLabel.setText(
                "Registered Volunteer (#" + v.getId() + ")  ·  "
                    + (v.isAvailable() ? "Available" : "Unavailable")
                    + "  ·  " + myHistory.size() + " event submission" + (myHistory.size() == 1 ? "" : "s")
            );
            volunteerSkillsBox.getChildren().clear();
            for (Skill s : mySkills) {
                Label chip = new Label(s.getName());
                chip.getStyleClass().add("skill-chip");
                volunteerSkillsBox.getChildren().add(chip);
            }
            setVisibleManaged(volunteerSkillsBox, !mySkills.isEmpty());
        } else {
            volunteerProfileStatusLabel.setText("No volunteering applications submitted yet.");
            volunteerSkillsBox.getChildren().clear();
            setVisibleManaged(volunteerSkillsBox, false);
        }

        volunteerHistoryTable.getTableView().setItems(FXCollections.observableArrayList(myHistory));
        volunteerHistoryTable.getTableView().refresh();
    }

    private void showSelectedReceipt() {
        Donation selected = donationHistoryTable.getTableView().getSelectionModel().getSelectedItem();
        if (selected == null) {
            toast.show(stage, "Select a donation from your history first.", Toast.Type.WARNING);
            return;
        }
        try {
            String receipt = donationController.receipt(selected.getId());
            PreviewDialog.show(stage, modalOverlay, "Donation Receipt", receipt);
        } catch (Exception ex) {
            toast.show(stage, "Error: " + ex.getMessage(), Toast.Type.ERROR);
        }
    }

    private void showChangePasswordDialog() {
        User current = SecurityContext.getInstance().getCurrentUser();
        if (current == null) return;

        var fields = List.of(
            new FormDialog.Field("oldPassword", "Current Password", FormDialog.Type.PASSWORD, true, "Enter current password"),
            new FormDialog.Field("newPassword", "New Password", FormDialog.Type.PASSWORD, true, "Enter new password"),
            new FormDialog.Field("confirmPassword", "Confirm New Password", FormDialog.Type.PASSWORD, true, "Confirm new password")
        );

        Optional<Map<String, Object>> result = FormDialog.show(stage, "Change Password", fields);
        result.ifPresent(map -> {
            String oldPass = (String) map.get("oldPassword");
            String newPass = (String) map.get("newPassword");
            String confirm = (String) map.get("confirmPassword");
            if (!newPass.equals(confirm)) {
                toast.show(stage, "New passwords do not match.", Toast.Type.ERROR);
                return;
            }
            try {
                authService.changePassword(current.getId(), oldPass, newPass);
                toast.show(stage, "Password updated successfully.", Toast.Type.SUCCESS);
            } catch (Exception ex) {
                toast.show(stage, "Error: " + ex.getMessage(), Toast.Type.ERROR);
            }
        });
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private static Node vectorIcon(String[] paths, double targetSize, String styleClass) {
        Group group = new Group();
        for (String d : paths) {
            SVGPath path = new SVGPath();
            path.setContent(d);
            path.getStyleClass().add(styleClass);
            group.getChildren().add(path);
        }
        double scale = targetSize / 24.0;
        group.setScaleX(scale);
        group.setScaleY(scale);

        StackPane box = new StackPane(group);
        box.setMinSize(targetSize, targetSize);
        box.setPrefSize(targetSize, targetSize);
        box.setMaxSize(targetSize, targetSize);
        return box;
    }

    private static ScrollPane centeredScroll(Node content) {
        VBox wrapper = new VBox(content);
        wrapper.setAlignment(Pos.TOP_CENTER);
        wrapper.setPadding(new Insets(28, 32, 40, 32));

        ScrollPane scroll = new ScrollPane(wrapper);
        scroll.getStyleClass().add("modal-scroll");
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        return scroll;
    }

    private static VBox fieldBlock(String labelText, Node control) {
        Label label = new Label(labelText);
        label.getStyleClass().add("form-label");
        return new VBox(5, label, control);
    }

    private static VBox growField(String labelText, Node control) {
        VBox box = fieldBlock(labelText, control);
        HBox.setHgrow(box, Priority.ALWAYS);
        return box;
    }

    private static void showBanner(Label banner, String message, boolean error) {
        banner.setText(message);
        banner.getStyleClass().setAll("auth-banner", error ? "auth-banner-error" : "auth-banner-success");
        setVisibleManaged(banner, true);
    }

    private static void setVisibleManaged(Node node, boolean visible) {
        node.setVisible(visible);
        node.setManaged(visible);
    }

    private static String formatDonationValue(Donation d) {
        if (d.getAmountMinor() > 0) {
            return String.format("%,.2f EGP", d.getAmountMinor() / 100.0);
        }
        if (d.getItemDescription() != null && !d.getItemDescription().isBlank()) {
            String qty = d.getQuantity() != null ? " (x" + d.getQuantity() + ")" : "";
            return d.getItemDescription() + qty;
        }
        return "—";
    }

    private static long parseMinorUnits(String text) {
        String clean = text == null ? "" : text.trim();
        if (clean.isEmpty()) {
            throw new IllegalArgumentException("Enter the donation amount.");
        }
        try {
            long value = new BigDecimal(clean).movePointRight(2).longValueExact();
            if (value <= 0) {
                throw new IllegalArgumentException("Amount must be greater than zero.");
            }
            return value;
        } catch (ArithmeticException | NumberFormatException e) {
            throw new IllegalArgumentException("Enter a valid amount, for example 250.00.");
        }
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
