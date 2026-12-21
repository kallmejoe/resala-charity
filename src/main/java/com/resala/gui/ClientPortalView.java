package com.resala.gui;

import com.resala.admin.EventType;
import com.resala.admin.Skill;
import com.resala.auth.User;
import com.resala.donation.Donation;
import com.resala.donation.DonationStatus;
import com.resala.donation.Donor;
import com.resala.event.Event;
import com.resala.event.EventRegistration;
import com.resala.gui.components.FormDialog.Type;
import com.resala.gui.components.ModalOverlay;
import com.resala.gui.components.Toolbar;
import com.resala.notification.Message;
import com.resala.payment.Payment;
import com.resala.payment.PaymentMethod;
import com.resala.volunteer.Certificate;
import com.resala.volunteer.Volunteer;
import com.resala.volunteer.VolunteerAssignment;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.geometry.Bounds;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.OverrunStyle;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TableView;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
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
import javafx.util.Duration;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import static com.resala.gui.Ui.col;
import static com.resala.gui.Ui.field;

/**
 * The member portal: clean top navbar + Home (3 kiosk action cards + flat inbox) + Profile.
 * Every user action goes through Ui -> Controller.
 */
public class ClientPortalView {

    private static final double CONTENT_MAX_WIDTH = 1040;

    private final Ui ui;
    private final User user;
    private final Runnable onLogout;
    private final BooleanSupplier isDarkTheme;
    private final Runnable onToggleTheme;

    private final BorderPane root = new BorderPane();
    private final ScrollPane scroll = new ScrollPane();
    private final StackPane scrollViewportWrap = new StackPane();

    private Button backBtn;
    private Button notifBtn;
    private Label notifBadge;
    private Button themeBtn;
    private Button profileBtn;

    private VBox inboxSection;
    private TableView<Donation> donationTable;
    private boolean viewingProfile;
    private Runnable current;

    public ClientPortalView(Ui ui, User user, Runnable onLogout) {
        this(ui, user, onLogout, () -> false, () -> {});
    }

    public ClientPortalView(Ui ui, User user, Runnable onLogout, BooleanSupplier isDarkTheme, Runnable onToggleTheme) {
        this.ui = ui;
        this.user = user;
        this.onLogout = onLogout;
        this.isDarkTheme = isDarkTheme == null ? () -> false : isDarkTheme;
        this.onToggleTheme = onToggleTheme == null ? () -> {} : onToggleTheme;

        root.getStyleClass().add("portal-canvas");
        root.setTop(buildTopBar());

        scroll.getStyleClass().add("portal-scroll");
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        scrollViewportWrap.getStyleClass().add("portal-viewport");
        scrollViewportWrap.setAlignment(Pos.TOP_CENTER);
        scroll.setContent(scrollViewportWrap);
        root.setCenter(scroll);

        syncTheme();
        showHome();
    }

    public Region getRoot() {
        return root;
    }

    public void syncTheme() {
        Ui.syncIconThemeButton(themeBtn, isDarkTheme.getAsBoolean());
    }

    /** Called when the model changes: rebuild the screen that is showing. */
    public void refresh() {
        updateInboxBadge(ui.list("inbox"));
        if (current != null) {
            // after an action, stay where the user was instead of jumping back to the top
            double scrollPosition = scroll.getVvalue();
            Donation picked = donationTable == null ? null : donationTable.getSelectionModel().getSelectedItem();
            current.run();
            if (picked != null && donationTable != null) {
                for (Donation d : donationTable.getItems()) {
                    if (d.getId() == picked.getId()) {
                        donationTable.getSelectionModel().select(d);
                        break;
                    }
                }
            }
            Platform.runLater(() -> scroll.setVvalue(scrollPosition));
        }
    }

    // ---------------------------------------------------------------- top navbar

    private HBox buildTopBar() {
        backBtn = new Button();
        backBtn.getStyleClass().add("btn-icon-quiet");
        backBtn.setGraphic(Ui.icon(Ui.ICON_ARROW_LEFT, 16));
        backBtn.setTooltip(new Tooltip("Back to Home"));
        backBtn.setOnAction(e -> showHome());

        Label brand = new Label("Resala");
        brand.getStyleClass().add("portal-brand");
        brand.setCursor(Cursor.HAND);
        brand.setOnMouseClicked(e -> showHome());

        HBox left = new HBox(10, backBtn, brand);
        left.setAlignment(Pos.CENTER_LEFT);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        notifBtn = new Button();
        notifBtn.getStyleClass().add("btn-icon-quiet");
        notifBtn.setGraphic(Ui.icon(Ui.ICON_BELL, 16));
        notifBtn.setTooltip(new Tooltip("Inbox"));
        notifBtn.setOnAction(e -> handleNotificationsClick());

        notifBadge = new Label();
        notifBadge.getStyleClass().add("nav-badge");
        notifBadge.setMouseTransparent(true);
        notifBadge.setVisible(false);
        notifBadge.setManaged(false);
        StackPane.setAlignment(notifBadge, Pos.TOP_RIGHT);
        StackPane.setMargin(notifBadge, new Insets(-2, -2, 0, 0));

        StackPane notifWrap = new StackPane(notifBtn, notifBadge);
        notifWrap.setPickOnBounds(false);

        themeBtn = Ui.iconThemeToggleButton(this.isDarkTheme, () -> {
            onToggleTheme.run();
            syncTheme();
        });

        profileBtn = new Button();
        profileBtn.getStyleClass().add("btn-icon-quiet");
        profileBtn.setGraphic(Ui.icon(Ui.ICON_USER, 16));
        profileBtn.setTooltip(new Tooltip("Profile"));
        profileBtn.setOnAction(e -> showProfile());

        Button logoutBtn = new Button();
        logoutBtn.getStyleClass().add("btn-icon-quiet");
        logoutBtn.setGraphic(Ui.icon(Ui.ICON_LOGOUT, 16));
        logoutBtn.setTooltip(new Tooltip("Log out"));
        logoutBtn.setOnAction(e -> onLogout.run());

        HBox right = new HBox(6, notifWrap, themeBtn, profileBtn, logoutBtn);
        right.setAlignment(Pos.CENTER_RIGHT);

        HBox bar = new HBox(16, left, spacer, right);
        bar.getStyleClass().add("portal-topbar");
        bar.setAlignment(Pos.CENTER_LEFT);
        return bar;
    }

    private void updateNavState(boolean onProfile) {
        this.viewingProfile = onProfile;
        backBtn.setVisible(onProfile);
        backBtn.setManaged(onProfile);
        if (onProfile) {
            if (!profileBtn.getStyleClass().contains("active")) {
                profileBtn.getStyleClass().add("active");
            }
        } else {
            profileBtn.getStyleClass().remove("active");
        }
    }

    private void updateInboxBadge(List<Message> inbox) {
        int count = inbox == null ? 0 : inbox.size();
        if (count > 0) {
            notifBadge.setText(count > 99 ? "99+" : String.valueOf(count));
            notifBadge.setVisible(true);
            notifBadge.setManaged(true);
        } else {
            notifBadge.setVisible(false);
            notifBadge.setManaged(false);
        }
    }

    private void handleNotificationsClick() {
        List<Message> inbox = ui.list("inbox");
        updateInboxBadge(inbox);
        if (!viewingProfile && inboxSection != null) {
            scrollSmoothlyTo(inboxSection);
        } else {
            showInboxPopupModal(inbox);
        }
    }

    private void scrollSmoothlyTo(Node target) {
        Platform.runLater(() -> {
            Bounds viewportBounds = scroll.getViewportBounds();
            Bounds contentBounds = scroll.getContent().getBoundsInLocal();
            double scrollableHeight = contentBounds.getHeight() - viewportBounds.getHeight();
            if (scrollableHeight <= 0) {
                return;
            }
            Bounds nodeBounds = scroll.getContent().sceneToLocal(target.localToScene(target.getBoundsInLocal()));
            double targetY = Math.max(0, nodeBounds.getMinY() - 20);
            double endV = Math.min(1.0, Math.max(0.0, targetY / scrollableHeight));
            Timeline timeline = new Timeline(
                new KeyFrame(Duration.ZERO, new KeyValue(scroll.vvalueProperty(), scroll.getVvalue())),
                new KeyFrame(Duration.millis(280), new KeyValue(scroll.vvalueProperty(), endV, Interpolator.EASE_BOTH))
            );
            timeline.play();
        });
    }

    // ---------------------------------------------------------------- home screen

    public void showHome() {
        current = this::showHome;
        updateNavState(false);

        List<Message> inbox = ui.list("inbox");
        updateInboxBadge(inbox);

        GridPane cardsGrid = new GridPane();
        cardsGrid.setHgap(24);
        cardsGrid.setVgap(24);
        for (int i = 0; i < 3; i++) {
            ColumnConstraints cc = new ColumnConstraints();
            cc.setPercentWidth(100.0 / 3.0);
            cc.setHgrow(Priority.ALWAYS);
            cc.setFillWidth(true);
            cardsGrid.getColumnConstraints().add(cc);
        }

        cardsGrid.add(kioskCard("Donations", Ui.ICON_DONATE, this::donateForm), 0, 0);
        cardsGrid.add(kioskCard("Events", Ui.ICON_CALENDAR, this::registerEventForm), 1, 0);
        cardsGrid.add(kioskCard("Volunteering", Ui.ICON_VOLUNTEERS, this::openVolunteering), 2, 0);

        inboxSection = buildInboxSection(inbox);

        VBox container = new VBox(36, cardsGrid, inboxSection);
        container.getStyleClass().add("portal-home-container");
        container.setMaxWidth(CONTENT_MAX_WIDTH);
        container.setPadding(new Insets(32, 36, 44, 36));
        container.setFillWidth(true);

        scrollViewportWrap.getChildren().setAll(container);
        scroll.setVvalue(0);
    }

    private VBox kioskCard(String titleText, String svgPathData, Runnable action) {
        SVGPath path = new SVGPath();
        path.setContent(svgPathData);
        path.getStyleClass().add("kiosk-icon");
        double size = 88.0;
        double scale = size / 24.0;
        path.setScaleX(scale);
        path.setScaleY(scale);

        StackPane iconWrap = new StackPane(new Group(path));
        iconWrap.getStyleClass().add("kiosk-icon-wrap");

        Label title = new Label(titleText);
        title.getStyleClass().add("kiosk-title");

        VBox card = new VBox(24, iconWrap, title);
        card.getStyleClass().add("kiosk-card");
        card.setAlignment(Pos.CENTER);
        card.setPadding(new Insets(40, 28, 36, 28));
        card.setMinHeight(310);
        card.setPrefHeight(316);
        card.setMaxWidth(Double.MAX_VALUE);
        card.setFocusTraversable(true);
        GridPane.setHgrow(card, Priority.ALWAYS);

        card.setOnMouseClicked(e -> action.run());
        card.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ENTER || e.getCode() == KeyCode.SPACE) {
                e.consume();
                action.run();
            }
        });
        return card;
    }

    private VBox buildInboxSection(List<Message> inbox) {
        Label heading = new Label("Inbox");
        heading.getStyleClass().add("section-title");

        Label countPill = new Label(String.valueOf(inbox.size()));
        countPill.getStyleClass().add("count-pill");

        HBox header = new HBox(10, heading, countPill);
        header.setAlignment(Pos.CENTER_LEFT);

        VBox listBox = buildInboxListBox(inbox, false);

        VBox section = new VBox(12, header, listBox);
        section.getStyleClass().add("flat-section");
        return section;
    }

    private VBox buildInboxListBox(List<Message> inbox, boolean insideModal) {
        VBox listBox = new VBox();
        listBox.getStyleClass().add("inbox-list");

        if (inbox == null || inbox.isEmpty()) {
            Label empty = new Label("No messages yet. Event updates, reminders, and receipts will appear here.");
            empty.getStyleClass().add("inbox-empty-row");
            empty.setWrapText(true);
            listBox.getChildren().add(empty);
            return listBox;
        }

        for (int i = 0; i < inbox.size(); i++) {
            Message m = inbox.get(i);
            HBox row = buildInboxRow(m, i == inbox.size() - 1);
            if (!insideModal) {
                row.setOnMouseClicked(e -> showMessagePopup(m));
            }
            listBox.getChildren().add(row);
        }
        return listBox;
    }

    private HBox buildInboxRow(Message m, boolean last) {
        Label channelPill = buildChannelPill(m.channel());

        String oneLine = m.text() == null ? "" : m.text().replaceAll("\\s+", " ").trim();
        Label preview = new Label(oneLine);
        preview.getStyleClass().add("inbox-preview");
        preview.setTextOverrun(OverrunStyle.ELLIPSIS);
        preview.setMinWidth(0);
        preview.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(preview, Priority.ALWAYS);

        Label time = new Label(Ui.localTime(m.sentAt()));
        time.getStyleClass().add("inbox-time");
        time.setMinWidth(Region.USE_PREF_SIZE);

        HBox row = new HBox(14, channelPill, preview, time);
        row.getStyleClass().add("inbox-row");
        if (last) {
            row.getStyleClass().add("inbox-row-last");
        }
        row.setAlignment(Pos.CENTER_LEFT);
        row.setPadding(new Insets(14, 18, 14, 18));
        row.setCursor(Cursor.HAND);
        return row;
    }

    private static Label buildChannelPill(String channel) {
        String text = (channel == null || channel.isBlank()) ? "INFO" : channel.toUpperCase();
        Label pill = new Label(text);
        pill.getStyleClass().add("inbox-channel-pill");
        pill.setMinWidth(62);   // the same width for EMAIL, SMS and SOCIAL, so the message texts line up
        pill.setAlignment(Pos.CENTER);
        return pill;
    }

    // ---------------------------------------------------------------- inbox popups

    private void showMessagePopup(Message m) {
        ui.showModal(new ModalOverlay.ModalCard<Void>() {
            private Consumer<Void> closeCallback;

            @Override
            public Node getNode() {
                VBox card = new VBox();
                card.getStyleClass().add("modal-card");
                card.setMinWidth(440);
                card.setMaxWidth(540);
                card.setMaxHeight(Region.USE_PREF_SIZE);

                HBox header = buildModalHeader("Message", () -> close(null));

                HBox metaRow = new HBox(10, buildChannelPill(m.channel()), timeLabel(m.sentAt()));
                metaRow.setAlignment(Pos.CENTER_LEFT);

                Label bodyText = new Label(m.text() == null ? "" : m.text());
                bodyText.getStyleClass().add("inbox-modal-body-text");
                bodyText.setWrapText(true);
                bodyText.setMaxWidth(Double.MAX_VALUE);

                VBox bodySurface = new VBox(bodyText);
                bodySurface.getStyleClass().add("inbox-modal-surface");

                ScrollPane bodyScroll = new ScrollPane(bodySurface);
                bodyScroll.getStyleClass().add("modal-scroll");
                bodyScroll.setFitToWidth(true);
                bodyScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
                bodyScroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
                bodyScroll.setMaxHeight(340);

                VBox body = new VBox(14, metaRow, bodyScroll);
                body.getStyleClass().add("modal-body");
                VBox.setVgrow(body, Priority.ALWAYS);

                Button closeBtn = Toolbar.ghost("Close", e -> close(null));
                HBox footer = new HBox(8, closeBtn);
                footer.getStyleClass().add("modal-footer");
                footer.setAlignment(Pos.CENTER_RIGHT);

                card.getChildren().addAll(header, body, footer);
                return card;
            }

            private void close(Void val) {
                if (closeCallback != null) closeCallback.accept(val);
            }

            @Override
            public void setCloseHandler(Consumer<Void> closeCallback) {
                this.closeCallback = closeCallback;
            }
        });
    }

    private void showInboxPopupModal(List<Message> inbox) {
        Message picked = ui.showModal(new ModalOverlay.ModalCard<Message>() {
            private Consumer<Message> closeCallback;

            @Override
            public Node getNode() {
                VBox card = new VBox();
                card.getStyleClass().add("modal-card");
                card.setMinWidth(520);
                card.setMaxWidth(640);
                card.setMaxHeight(Region.USE_PREF_SIZE);

                HBox header = buildModalHeader("Inbox (" + inbox.size() + ")", () -> close(null));

                VBox listBox = new VBox();
                listBox.getStyleClass().add("inbox-list");
                if (inbox.isEmpty()) {
                    Label empty = new Label("No messages yet. Event updates, reminders, and receipts will appear here.");
                    empty.getStyleClass().add("inbox-empty-row");
                    empty.setWrapText(true);
                    listBox.getChildren().add(empty);
                } else {
                    for (int i = 0; i < inbox.size(); i++) {
                        Message m = inbox.get(i);
                        HBox row = buildInboxRow(m, i == inbox.size() - 1);
                        row.setOnMouseClicked(e -> close(m));
                        listBox.getChildren().add(row);
                    }
                }

                ScrollPane bodyScroll = new ScrollPane(listBox);
                bodyScroll.getStyleClass().add("modal-scroll");
                bodyScroll.setFitToWidth(true);
                bodyScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
                bodyScroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
                bodyScroll.setMaxHeight(380);

                VBox body = new VBox(bodyScroll);
                body.getStyleClass().add("modal-body");
                VBox.setVgrow(body, Priority.ALWAYS);

                Button closeBtn = Toolbar.ghost("Close", e -> close(null));
                HBox footer = new HBox(8, closeBtn);
                footer.getStyleClass().add("modal-footer");
                footer.setAlignment(Pos.CENTER_RIGHT);

                card.getChildren().addAll(header, body, footer);
                return card;
            }

            private void close(Message m) {
                if (closeCallback != null) closeCallback.accept(m);
            }

            @Override
            public void setCloseHandler(Consumer<Message> closeCallback) {
                this.closeCallback = closeCallback;
            }
        });
        if (picked != null) {
            showMessagePopup(picked);
        }
    }

    // ---------------------------------------------------------------- kiosk actions

    public void donateForm() {
        Donation[] made = new Donation[1];   // the lambda below fills it; the pay window opens after the form closes
        Map<String, Event> campaignChoices = Ui.choices(Ui.campaigns(ui.list("listEvents")), Ui::eventLabel);
        boolean saved = ui.form("Donate", "Continue to payment", f -> {
            Donor me = ui.ask("myDonor");
            if (me == null) {
                return false;
            }
            made[0] = ui.ask("donate", "type", "ONLINE", "donorId", me.getId(), "amount", f.get("amount"),
                "campaignEventId", AdminView.campaignId(campaignChoices, f.get("campaign")));
            return made[0] != null;
        },
            field("amount", "Amount (EGP)", Type.NUMBER, true),
            field("campaign", "Campaign", Type.COMBO, false, List.copyOf(campaignChoices.keySet())));
        if (saved) {
            payFor(made[0]);
        }
    }

    private void payFor(Donation donation) {
        List<PaymentMethod> methods = ui.list("paymentMethods");
        Payment p = PaymentWindow.open(ui, donation, methods);   // shows each method's fee live (Strategy)
        if (p == null) {
            ui.info("Your donation is saved as pending. You can pay it any time from your profile.");
        } else if (p.isPaid()) {
            ui.ok("Paid " + Ui.money(p.getAmount()) + " (fee " + Ui.money(p.getFee()) + "). Thank you!");
        } else {
            ui.info("The payment provider declined the payment. You can try again from your profile.");
        }
    }

    /**
     * The user's Events screen: every open event with its date, place and type. Events you registered for
     * show your ticket; the others have a Register button. After registering the list opens again,
     * so you see the tick at once.
     */
    private void registerEventForm() {
        while (true) {
            List<Event> open = ui.list("openEvents");
            if (open.isEmpty()) {
                ui.info("No events are open for registration right now.");
                return;
            }
            Map<Long, String> myTickets = new HashMap<>();
            for (EventRegistration r : ui.<EventRegistration>list("myRegistrations")) {
                myTickets.put(r.eventId(), r.ticketCode());
            }
            Event picked = showEventsModal(open, myTickets);
            if (picked == null) {
                return;   // closed
            }
            EventRegistration r = ui.ask("registerForEvent", "eventId", picked.getId());
            if (r != null) {
                ui.ok("Registered for " + picked.getTitle() + ". Your ticket is " + r.ticketCode() + ".");
            }
        }
    }

    /** Shows the open events; returns the one whose Register button was pressed, or null when closed. */
    private Event showEventsModal(List<Event> open, Map<Long, String> myTickets) {
        return ui.showModal(new ModalOverlay.ModalCard<Event>() {
            private Consumer<Event> closeCallback;

            @Override
            public Node getNode() {
                VBox card = new VBox();
                card.getStyleClass().add("modal-card");
                card.setMinWidth(560);
                card.setMaxWidth(660);
                card.setMaxHeight(Region.USE_PREF_SIZE);

                HBox header = buildModalHeader("Open events", () -> close(null));

                VBox listBox = new VBox();
                listBox.getStyleClass().add("inbox-list");
                for (int i = 0; i < open.size(); i++) {
                    Event e = open.get(i);
                    Label title = new Label(e.getTitle());
                    title.getStyleClass().add("detail-value");
                    String place = e.getLocation() == null || e.getLocation().isBlank() ? "" : " · " + e.getLocation();
                    String type = e.getType() == null ? "" : " · " + e.getType().name();
                    Label meta = new Label(e.getDate() + place + type + " · up to " + e.getCapacity() + " people");
                    meta.getStyleClass().add("section-subtitle");
                    VBox text = new VBox(3, title, meta);
                    HBox.setHgrow(text, Priority.ALWAYS);

                    Node right;
                    if (myTickets.containsKey(e.getId())) {
                        right = Ui.statusPill("Registered · " + myTickets.get(e.getId()), true);
                    } else {
                        right = Toolbar.ghost("Register", ev -> close(e));
                    }
                    HBox row = new HBox(14, text, right);
                    row.getStyleClass().add("inbox-row");
                    if (i == open.size() - 1) {
                        row.getStyleClass().add("inbox-row-last");
                    }
                    row.setAlignment(Pos.CENTER_LEFT);
                    row.setPadding(new Insets(12, 18, 12, 18));
                    listBox.getChildren().add(row);
                }

                ScrollPane bodyScroll = new ScrollPane(listBox);
                bodyScroll.getStyleClass().add("modal-scroll");
                bodyScroll.setFitToWidth(true);
                bodyScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
                bodyScroll.setMaxHeight(380);

                VBox body = new VBox(10, Ui.hint("Register to get a ticket. Your tickets are also in your profile."), bodyScroll);
                body.getStyleClass().add("modal-body");

                HBox footer = new HBox(8, Toolbar.ghost("Close", ev -> close(null)));
                footer.getStyleClass().add("modal-footer");
                footer.setAlignment(Pos.CENTER_RIGHT);

                card.getChildren().addAll(header, body, footer);
                return card;
            }

            private void close(Event e) {
                if (closeCallback != null) closeCallback.accept(e);
            }

            @Override
            public void setCloseHandler(Consumer<Event> closeCallback) {
                this.closeCallback = closeCallback;
            }
        });
    }

    private void openVolunteering() {
        Volunteer me = ui.ask("myVolunteer");
        if (me == null) {
            becomeVolunteerForm();
        } else {
            showVolunteerHubModal();
        }
    }

    private void becomeVolunteerForm() {
        List<Skill> skills = ui.list("skills");
        List<EventType> types = ui.list("eventTypes");
        List<Event> open = ui.list("openEvents");
        Map<String, Event> openByLabel = Ui.choices(open, Ui::eventLabel);

        List<com.resala.gui.components.FormDialog.Field> fields = new java.util.ArrayList<>();
        fields.add(field("name", "Name", Type.TEXT, true, user.getUsername()));
        fields.add(field("phone", "Phone", Type.TEXT, false));
        fields.add(field("skills", "Skills", Type.CHOICES, true, Ui.names(skills), List.of()));
        fields.add(field("preferences", "Preferred event types (none = any)", Type.CHOICES, false, Ui.names(types), List.of()));
        if (!openByLabel.isEmpty()) {
            fields.add(field("event", "Also volunteer at an event now", Type.COMBO, false, List.copyOf(openByLabel.keySet())));
        }

        ui.form("Become a volunteer", "Join as volunteer", f -> {
            Volunteer created = ui.ask("becomeVolunteer",
                "name", f.get("name"),
                "phone", f.get("phone"),
                "skills", Ui.pickAll(skills, f.get("skills")),
                "preferences", Ui.pickAll(types, f.get("preferences")));
            if (created != null) {
                Object chosenEvent = f.get("event");
                if (chosenEvent != null) {
                    Event ev = openByLabel.get(chosenEvent.toString());
                    if (ev != null) {
                        ui.ask("volunteerForEvent", "eventId", ev.getId(), "task", "General help");
                    }
                }
                ui.ok("You joined the volunteer team. Your details are in your profile.");
                refresh();
            }
            return created != null;
        }, fields.toArray(com.resala.gui.components.FormDialog.Field[]::new));
    }

    private enum HubAction {
        CLOSE, VOLUNTEER_EVENT, EDIT_PROFILE, CERTIFICATE
    }

    private void showVolunteerHubModal() {
        while (true) {
            Volunteer latest = ui.ask("myVolunteer");
            if (latest == null) {
                return;
            }
            HubAction action = showVolunteerHubOnce(latest);
            if (action == null || action == HubAction.CLOSE) {
                return;
            }
            switch (action) {
                case VOLUNTEER_EVENT -> volunteerForEventForm();
                case EDIT_PROFILE -> editVolunteerForm(latest);
                case CERTIFICATE -> showCertificate(latest);
            }
        }
    }

    private HubAction showVolunteerHubOnce(Volunteer me) {
        return ui.showModal(new ModalOverlay.ModalCard<HubAction>() {
            private Consumer<HubAction> closeCallback;

            @Override
            public Node getNode() {
                VBox card = new VBox();
                card.getStyleClass().add("modal-card");
                card.setMinWidth(480);
                card.setMaxWidth(560);
                card.setMaxHeight(Region.USE_PREF_SIZE);

                HBox header = buildModalHeader("My Volunteering", () -> close(HubAction.CLOSE));

                VBox body = new VBox(16);
                body.getStyleClass().add("modal-body");

                // Top identity + availability
                Label nameLabel = new Label(me.getName());
                nameLabel.getStyleClass().add("vol-hub-name");
                String phoneText = (me.getPhone() == null || me.getPhone().isBlank()) ? "No phone provided" : me.getPhone();
                Label phoneLabel = new Label(phoneText);
                phoneLabel.getStyleClass().add("section-subtitle");
                VBox nameCol = new VBox(2, nameLabel, phoneLabel);
                HBox.setHgrow(nameCol, Priority.ALWAYS);

                Label availPill = Ui.statusPill(me.isAvailable() ? "Available" : "Unavailable", me.isAvailable());
                HBox topRow = new HBox(12, nameCol, availPill);
                topRow.setAlignment(Pos.CENTER_LEFT);

                // Skills & Preferences
                VBox skillsBlock = labeledChipGroup("Skills",
                    me.getSkills().stream().map(Skill::toString).toList(), "None listed");
                VBox prefsBlock = labeledChipGroup("Preferred event types",
                    me.getPreferredTypes().stream().map(EventType::toString).toList(), "Any event type");

                // Hours progress toward certificate
                int hours = me.getTotalHours();
                double ratio = Math.min(1.0, (double) hours / Certificate.REQUIRED_HOURS);

                Label hoursHeading = new Label("Volunteer Hours");
                hoursHeading.getStyleClass().add("detail-key");
                Label hoursCount = new Label(hours + " / " + Certificate.REQUIRED_HOURS + " h");
                hoursCount.getStyleClass().add("detail-value");
                Region hSpacer = new Region();
                HBox.setHgrow(hSpacer, Priority.ALWAYS);
                HBox hoursHeader = new HBox(8, hoursHeading, hSpacer, hoursCount);
                hoursHeader.setAlignment(Pos.CENTER_LEFT);

                Region fillBar = new Region();
                fillBar.getStyleClass().add("vol-progress-fill");
                StackPane track = new StackPane(fillBar);
                track.getStyleClass().add("vol-progress-track");
                StackPane.setAlignment(fillBar, Pos.CENTER_LEFT);
                fillBar.prefWidthProperty().bind(track.widthProperty().multiply(ratio));
                fillBar.maxWidthProperty().bind(track.widthProperty().multiply(ratio));

                String goalHint = hours >= Certificate.REQUIRED_HOURS
                    ? "Certificate unlocked! You can view and download your certificate."
                    : (Certificate.REQUIRED_HOURS - hours) + " more hours needed for your certificate.";
                Label hintLabel = new Label(goalHint);
                hintLabel.getStyleClass().add("section-subtitle");
                hintLabel.setWrapText(true);

                VBox progressCard = new VBox(8, hoursHeader, track, hintLabel);
                progressCard.getStyleClass().add("vol-hub-progress-box");

                body.getChildren().addAll(topRow, skillsBlock, prefsBlock, progressCard);

                // Footer actions
                Button eventBtn = Toolbar.ghost("Volunteer for an event", e -> close(HubAction.VOLUNTEER_EVENT));
                Button editBtn = Toolbar.ghost("Edit profile", e -> close(HubAction.EDIT_PROFILE));
                boolean earned = hours >= Certificate.REQUIRED_HOURS;
                Button certBtn = earned
                    ? Toolbar.primary("Get certificate", e -> close(HubAction.CERTIFICATE))
                    : Toolbar.ghost("Get certificate", e -> close(HubAction.CERTIFICATE));
                certBtn.setDisable(!earned);
                if (!earned) {
                    certBtn.setTooltip(new Tooltip("Earn " + (Certificate.REQUIRED_HOURS - hours) + " more hours to unlock"));
                }

                Region fSpacer = new Region();
                HBox.setHgrow(fSpacer, Priority.ALWAYS);
                HBox footer = new HBox(8, eventBtn, editBtn, fSpacer, certBtn);
                footer.getStyleClass().add("modal-footer");
                footer.setAlignment(Pos.CENTER_LEFT);

                card.getChildren().addAll(header, body, footer);
                return card;
            }

            private void close(HubAction action) {
                if (closeCallback != null) closeCallback.accept(action);
            }

            @Override
            public void setCloseHandler(Consumer<HubAction> closeCallback) {
                this.closeCallback = closeCallback;
            }
        });
    }

    private void volunteerForEventForm() {
        Volunteer me = ui.ask("myVolunteer");
        List<VolunteerAssignment> mine = me == null ? List.of() : ui.list("assignmentsOf", "volunteerId", me.getId());
        List<Event> open = new ArrayList<>();
        for (Event e : ui.<Event>list("openEvents")) {
            boolean already = false;
            for (VolunteerAssignment a : mine) {
                if (a.eventId() == e.getId()) {
                    already = true;
                }
            }
            if (!already) {
                open.add(e);
            }
        }
        if (open.isEmpty()) {
            ui.info("No open event needs you right now: you already help at every open event, or none is open.");
            return;
        }
        Map<String, Event> byLabel = Ui.choices(open, Ui::eventLabel);
        ui.form("Volunteer for an event", "Volunteer", f -> {
            Event selected = byLabel.get(String.valueOf(f.get("event")));
            if (selected == null) {
                return false;
            }
            VolunteerAssignment va = ui.ask("volunteerForEvent", "eventId", selected.getId(), "task", AdminView.taskOrDefault(f.get("task")));
            if (va != null) {
                ui.ok("You are volunteering at " + selected.getTitle() + ".");
                refresh();
            }
            return va != null;
        },
            field("event", "Event", Type.COMBO, true, List.copyOf(byLabel.keySet())),
            field("task", "Task (optional)", Type.TEXT, false));
    }

    private void editVolunteerForm(Volunteer me) {
        List<Skill> skills = ui.list("skills");
        List<EventType> types = ui.list("eventTypes");

        ui.form("Edit volunteer profile", "Save changes", f -> {
            boolean available = Boolean.TRUE.equals(f.get("available"));
            Volunteer updated = ui.ask("updateMyVolunteer",
                "name", f.get("name"),
                "phone", f.get("phone"),
                "skills", Ui.pickAll(skills, f.get("skills")),
                "preferences", Ui.pickAll(types, f.get("preferences")),
                "available", available);
            if (updated != null) {
                ui.ok("Updated your volunteer profile.");
                refresh();
            }
            return updated != null;
        },
            field("name", "Name", Type.TEXT, true, me.getName()),
            field("phone", "Phone", Type.TEXT, false, me.getPhone() == null ? "" : me.getPhone()),
            field("skills", "Skills", Type.CHOICES, true, Ui.names(skills), Ui.names(me.getSkills())),
            field("preferences", "Preferred event types (none = any)", Type.CHOICES, false, Ui.names(types), Ui.names(me.getPreferredTypes())),
            field("available", "Available", Type.CHECKBOX, false, "Available for events", me.isAvailable()));
    }

    private void showCertificate(Volunteer me) {
        Certificate c = ui.ask("certificate", "volunteerId", me.getId());
        if (c != null) {
            ui.preview("Certificate · " + me.getName(), Ui.certificateText(c, me.getName()));
        }
    }

    // ---------------------------------------------------------------- profile screen

    public void showProfile() {
        current = this::showProfile;
        updateNavState(true);

        List<Message> inbox = ui.list("inbox");
        updateInboxBadge(inbox);

        List<Donation> myDonations = ui.list("myDonations");
        List<EventRegistration> myRegs = ui.list("myRegistrations");
        List<Event> allEvents = ui.list("listEvents");
        Volunteer me = ui.ask("myVolunteer");

        double totalGiven = myDonations.stream()
            .filter(d -> d.getStatus() == DonationStatus.PAID)
            .mapToDouble(Donation::getAmount)
            .sum();

        HBox identityCard = buildProfileIdentityCard(totalGiven, myRegs.size(), me == null ? 0 : me.getTotalHours());

        VBox donationsSection = buildDonationsSection(myDonations);
        VBox eventsSection = buildEventsSection(myRegs, allEvents);
        VBox volunteerSection = buildVolunteeringSection(me, allEvents);

        VBox container = new VBox(28, identityCard, donationsSection, eventsSection, volunteerSection);
        container.getStyleClass().add("portal-profile-container");
        container.setMaxWidth(CONTENT_MAX_WIDTH);
        container.setPadding(new Insets(28, 36, 48, 36));
        container.setFillWidth(true);

        scrollViewportWrap.getChildren().setAll(container);
        scroll.setVvalue(0);
    }

    private HBox buildProfileIdentityCard(double totalGiven, int eventsCount, int volHours) {
        StackPane avatar = new StackPane(Ui.icon(Ui.ICON_USER, 22));
        avatar.getStyleClass().add("profile-avatar-wrap");

        Label username = new Label(user.getUsername());
        username.getStyleClass().add("profile-username");

        Label roleBadge = new Label(user.getRole().name());
        roleBadge.getStyleClass().addAll("role-badge",
            user.getRole().name().equals("ADMIN") ? "role-badge-admin" : "role-badge-user");

        HBox nameRow = new HBox(8, username, roleBadge);
        nameRow.setAlignment(Pos.CENTER_LEFT);

        Label email = new Label(user.getEmail() == null ? "" : user.getEmail());
        email.getStyleClass().add("profile-email");

        VBox identityCol = new VBox(3, nameRow, email);
        identityCol.setAlignment(Pos.CENTER_LEFT);

        HBox left = new HBox(16, avatar, identityCol);
        left.setAlignment(Pos.CENTER_LEFT);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        HBox statsRow = new HBox(28,
            profileStatBlock("Total Given", Ui.money(totalGiven)),
            profileStatBlock("Events", String.valueOf(eventsCount)),
            profileStatBlock("Volunteer Hours", String.valueOf(volHours)));
        statsRow.setAlignment(Pos.CENTER_RIGHT);

        HBox card = new HBox(20, left, spacer, statsRow);
        card.getStyleClass().add("profile-header-card");
        card.setAlignment(Pos.CENTER_LEFT);
        return card;
    }

    private static VBox profileStatBlock(String labelText, String valueText) {
        Label value = new Label(valueText);
        value.getStyleClass().add("profile-stat-value");
        Label label = new Label(labelText);
        label.getStyleClass().add("profile-stat-label");
        VBox box = new VBox(2, value, label);
        box.getStyleClass().add("profile-stat-block");
        box.setAlignment(Pos.CENTER_RIGHT);
        return box;
    }

    private VBox buildDonationsSection(List<Donation> myDonations) {
        List<Event> events = ui.list("listEvents");
        donationTable = Ui.table(AdminView.newestFirst(myDonations), "No donations yet. Use \"Donate\" to give online.",
            col("Date", 110, d -> d.getDate().toString()),
            col("Donation", 330, Ui::describe),
            col("Campaign", 170, d -> campaignTitle(events, d.getCampaignEventId())),
            col("Status", 110, d -> d.getStatus().name()));

        // Pay only what is still pending; a receipt only for what is paid.
        Button payBtn = Toolbar.onlyWhen(donationTable, d -> d.getStatus() == DonationStatus.PENDING,
            Toolbar.ghost("Pay", e -> paySelectedDonation()));
        Button receiptBtn = Toolbar.onlyWhen(donationTable, d -> d.getStatus() == DonationStatus.PAID,
            Toolbar.ghost("Receipt", e -> receiptSelectedDonation()));
        Button statementBtn = Toolbar.ghost("Yearly statement", e -> statement());
        Button donateBtn = Toolbar.primary("Donate", e -> donateForm());

        return Ui.sectionWithActions("My Donations",
            Toolbar.of(Toolbar.whenSelected(donationTable, payBtn, receiptBtn), statementBtn, donateBtn),
            donationTable);
    }

    private VBox buildEventsSection(List<EventRegistration> myRegs, List<Event> allEvents) {
        TableView<EventRegistration> ticketTable = Ui.readOnlyTable(myRegs, "No tickets yet. Use \"See open events\" to register.",
            col("Event", 360, r -> eventLabelFor(allEvents, r.eventId())),
            col("State", 100, r -> eventStateFor(allEvents, r.eventId())),
            col("Ticket", 140, EventRegistration::ticketCode),
            col("Attended", 100, r -> Ui.yesNo(r.attended())));

        Button registerBtn = Toolbar.ghost("See open events", e -> registerEventForm());
        return Ui.sectionWithActions("My Event Tickets", Toolbar.of(registerBtn), ticketTable);
    }

    private VBox buildVolunteeringSection(Volunteer me, List<Event> allEvents) {
        if (me == null) {
            Label hint = Ui.hint("You are not registered as a volunteer yet. Share your skills and preferences to join Resala events.");
            Button joinBtn = Toolbar.primary("Become a volunteer", e -> becomeVolunteerForm());
            VBox emptyCard = new VBox(12, hint, joinBtn);
            emptyCard.getStyleClass().add("volunteer-summary-strip");
            return Ui.sectionWithActions("My Volunteering", null, emptyCard);
        }

        int hours = me.getTotalHours();
        boolean earned = hours >= Certificate.REQUIRED_HOURS;

        Button editBtn = Toolbar.ghost("Edit profile", e -> editVolunteerForm(me));
        Button volEventBtn = Toolbar.ghost("Volunteer for an event", e -> volunteerForEventForm());
        Button certBtn = earned
            ? Toolbar.primary("Get certificate", e -> showCertificate(me))
            : Toolbar.ghost("Get certificate", e -> showCertificate(me));
        certBtn.setDisable(!earned);
        if (!earned) {
            certBtn.setTooltip(new Tooltip("Earn " + (Certificate.REQUIRED_HOURS - hours) + " more hours to unlock"));
        }

        // Volunteer Info Strip
        Label statusPill = Ui.statusPill(me.isAvailable() ? "Available" : "Unavailable", me.isAvailable());
        String phoneDisplay = (me.getPhone() == null || me.getPhone().isBlank()) ? "—" : me.getPhone();
        String hoursDisplay = earned ? (hours + " h (Earned)") : (hours + " / " + Certificate.REQUIRED_HOURS + " h");

        HBox factsRow = new HBox(24,
            factItem("Name", me.getName()),
            factItem("Phone", phoneDisplay),
            factItem("Hours", hoursDisplay),
            factNodeItem("Status", statusPill));
        factsRow.setAlignment(Pos.TOP_LEFT);

        HBox chipsRow = new HBox(28,
            labeledChipGroup("Skills", me.getSkills().stream().map(Skill::toString).toList(), "None"),
            labeledChipGroup("Preferred event types", me.getPreferredTypes().stream().map(EventType::toString).toList(), "Any"));
        chipsRow.setAlignment(Pos.TOP_LEFT);

        VBox summaryStrip = new VBox(14, factsRow, chipsRow);
        summaryStrip.getStyleClass().add("volunteer-summary-strip");

        TableView<VolunteerAssignment> assignments = Ui.readOnlyTable(
            ui.list("assignmentsOf", "volunteerId", me.getId()),
            "Not volunteering at any event yet",
            col("Event", 340, a -> eventLabelFor(allEvents, a.eventId())),
            col("State", 100, a -> eventStateFor(allEvents, a.eventId())),
            col("Task", 220, VolunteerAssignment::task),
            col("Hours", 100, a -> String.valueOf(a.hours())));

        return Ui.sectionWithActions("My Volunteering",
            Toolbar.of(editBtn, volEventBtn, certBtn),
            summaryStrip,
            assignments);
    }

    // ---------------------------------------------------------------- profile donation helpers

    private void paySelectedDonation() {
        Donation selected = donationTable == null ? null : donationTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            ui.info("Select a donation that is waiting for payment.");
            return;
        }
        payFor(selected);
    }

    private void receiptSelectedDonation() {
        Donation selected = donationTable == null ? null : donationTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            ui.info("Select a donation first.");
            return;
        }
        ReceiptBuilder.open(ui, selected, true, true);
    }

    private void statement() {
        Donor me = ui.ask("myDonor");
        if (me != null) {
            String text = ui.ask("yearlyStatement", "donorId", me.getId(), "year", LocalDate.now().getYear());
            if (text != null) {
                ui.preview("Yearly statement · " + LocalDate.now().getYear(), text);
            }
        }
    }

    // ---------------------------------------------------------------- shared UI helpers

    /** The campaign a donation was given for, or "" when none. */
    private static String campaignTitle(List<Event> all, long eventId) {
        for (Event e : all) {
            if (e.getId() == eventId) {
                return e.getTitle();
            }
        }
        return "";
    }

    /** The same event name as everywhere else; the state has its own column, drawn as a pill. */
    private static String eventLabelFor(List<Event> all, long eventId) {
        for (Event e : all) {
            if (e.getId() == eventId) {
                return Ui.eventLabel(e);
            }
        }
        return "";
    }

    private static String eventStateFor(List<Event> all, long eventId) {
        for (Event e : all) {
            if (e.getId() == eventId) {
                return e.getStatus();
            }
        }
        return "";
    }

    private static HBox buildModalHeader(String titleText, Runnable onClose) {
        Label titleLabel = new Label(titleText);
        titleLabel.getStyleClass().add("modal-title");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Button closeBtn = new Button("✕");
        closeBtn.getStyleClass().add("modal-close-btn");
        closeBtn.setOnAction(e -> onClose.run());

        HBox header = new HBox(titleLabel, spacer, closeBtn);
        header.getStyleClass().add("modal-header");
        header.setAlignment(Pos.CENTER_LEFT);
        return header;
    }

    private static Label timeLabel(String sentAt) {
        Label lbl = new Label(Ui.localTime(sentAt));
        lbl.getStyleClass().add("inbox-time");
        return lbl;
    }

    private static VBox factItem(String key, String value) {
        Label v = new Label(value);
        v.getStyleClass().add("detail-value");
        return factNodeItem(key, v);
    }

    private static VBox factNodeItem(String key, Node valueNode) {
        Label k = new Label(key);
        k.getStyleClass().add("detail-key");
        VBox box = new VBox(3, k, valueNode);
        box.setAlignment(Pos.TOP_LEFT);
        return box;
    }

    private static VBox labeledChipGroup(String title, List<String> items, String emptyText) {
        Label k = new Label(title);
        k.getStyleClass().add("detail-key");
        FlowPane flow = new FlowPane(6, 6);
        if (items == null || items.isEmpty()) {
            Label chip = new Label(emptyText);
            chip.getStyleClass().addAll("skill-chip", "skill-chip-muted");
            flow.getChildren().add(chip);
        } else {
            for (String item : items) {
                Label chip = new Label(item);
                chip.getStyleClass().add("skill-chip");
                flow.getChildren().add(chip);
            }
        }
        return new VBox(5, k, flow);
    }
}
