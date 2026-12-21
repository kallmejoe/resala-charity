package com.resala;

import com.resala.admin.EventType;
import com.resala.admin.NeedType;
import com.resala.admin.Skill;
import com.resala.auth.Role;
import com.resala.auth.User;
import com.resala.beneficiary.Beneficiary;
import com.resala.core.DatabaseManager;
import com.resala.core.Db;
import com.resala.donation.Donation;
import com.resala.donation.DonationRequest;
import com.resala.donation.Donor;
import com.resala.event.Event;
import com.resala.event.EventRegistration;
import com.resala.event.EventRequest;
import com.resala.facade.ResalaFacade;
import com.resala.payment.CardPaymentMethod;
import com.resala.payment.CashPaymentMethod;
import com.resala.payment.WalletPaymentMethod;
import com.resala.volunteer.Volunteer;
import com.resala.volunteer.VolunteerAssignment;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Fills a database with about six months of believable charity life, so the app feels alive in a demo:
 * members, donors, donations and payments, events in every state, volunteers with hours and a
 * certificate, families with aid history, impact notes and messages.
 *
 * Everything goes through ResalaFacade, so every business rule still applies (30-day aid rule,
 * event states, qualified volunteers...). Afterwards each row's date is moved back to the day it
 * "happened", so tables, statements and reports show a real timeline.
 *
 * Run (the file must not exist yet):
 *   mvn -q test-compile dependency:build-classpath -Dmdep.outputFile=cp.txt -Dmdep.includeScope=test
 *   java -cp "target/classes:target/test-classes:$(cat cp.txt)" com.resala.DemoData data/resala-phase2.db
 *
 * Every demo member's password is "demo1234"; admin/admin and user/user still work.
 */
public final class DemoData {

    private static final String PASSWORD = "demo1234";
    private static final DateTimeFormatter SQL_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final Connection conn;
    private final ResalaFacade f;
    private final Random random = new Random(2026);   // the same data every time

    private final List<User> members = new ArrayList<>();
    private final List<Donor> companies = new ArrayList<>();
    private final List<Volunteer> volunteers = new ArrayList<>();

    private DemoData(Connection conn) {
        this.conn = conn;
        this.f = new ResalaFacade(conn);
    }

    public static void main(String[] args) throws Exception {
        String path = args.length > 0 ? args[0] : "data/resala-demo.db";
        File file = new File(path);
        if (file.exists()) {
            throw new IllegalStateException(path + " already exists. Move it away first (the demo data starts from empty).");
        }
        if (file.getParentFile() != null) {
            file.getParentFile().mkdirs();
        }
        try (Connection conn = DriverManager.getConnection("jdbc:sqlite:" + path)) {
            DatabaseManager.createSchema(conn);
            new DemoData(conn).build();
        }
        System.out.println("Demo database written to " + path);
    }

    private void build() {
        asAdmin(this::lookups);
        asAdmin(this::people);
        // the past, oldest first
        for (int month = 6; month >= 1; month--) {
            int daysAgo = month * 30;
            phase(daysAgo, () -> donationsOfAMonth(daysAgo));
        }
        phase(150, () -> aidRound("Food", 60, "Equal"));
        phase(120, () -> aidRound("Clothing", 40, "By need"));
        phase(95, () -> aidRound("Food", 70, "By need"));
        phase(62, () -> pastEvent("Winter blankets drive", "Outreach", "Shubra branch", 80, 60, 8));
        phase(55, () -> aidRound("Medical", 25, "First come, first served"));
        phase(40, () -> pastEvent("Back-to-school fair", "Fundraiser", "Heliopolis club", 150, 35, 7));
        phase(33, () -> aidRound("Education", 30, "Equal"));
        phase(22, () -> pastEvent("Medical convoy to Fayoum", "Medical convoy", "Fayoum villages", 40, 20, 9));
        phase(18, () -> aidRound("Food", 90, "By need"));
        phase(12, this::impactNotes);
        phase(6, () -> aidRound("Clothing", 35, "Equal"));
        // today
        today();
    }

    // ---------------------------------------------------------------- setup

    private void lookups() {
        for (String skill : List.of("Cooking", "Driving", "First aid", "Photography", "Social media")) {
            f.addLookup("skills", skill);
        }
        for (String type : List.of("Medical convoy", "Iftar")) {
            f.addLookup("event_types", type);
        }
        f.addLookup("need_types", "Shelter");
    }

    private void people() {
        String[][] memberNames = {
            {"ahmed.hassan", "Ahmed Hassan", "01001234567"}, {"mona.adel", "Mona Adel", "01112345678"},
            {"omar.farouk", "Omar Farouk", "01223456789"}, {"salma.ibrahim", "Salma Ibrahim", "01034567890"},
            {"youssef.samir", "Youssef Samir", "01145678901"}, {"nour.elsayed", "Nour El-Sayed", "01256789012"},
            {"karim.mostafa", "Karim Mostafa", "01067890123"}, {"hana.mahmoud", "Hana Mahmoud", "01178901234"},
            {"mariam.tarek", "Mariam Tarek", "01289012345"}, {"ali.reda", "Ali Reda", "01090123456"},
            {"laila.fathy", "Laila Fathy", "01101234567"}, {"tamer.nabil", "Tamer Nabil", "01212345678"},
            {"rana.khaled", "Rana Khaled", "01023456789"}, {"mahmoud.saeed", "Mahmoud Saeed", "01134567890"}};
        for (String[] m : memberNames) {
            members.add(f.registerAccount(m[0], m[0] + "@members.local", PASSWORD));
        }
        // a second staff member, and an old account that was closed
        User sara = f.registerAccount("sara.staff", "sara@resala.local", PASSWORD);
        sara.setRole(Role.ADMIN);
        f.manageUser(sara);
        User old = f.registerAccount("old.member", "old.member@members.local", PASSWORD);
        old.setActive(false);
        f.manageUser(old);

        String[][] donorNames = {
            {"Nile Foods Co.", "csr@nilefoods.local", "0223456789"}, {"Delta Textiles", "giving@deltatex.local", "0402345678"},
            {"Al-Amal Pharmacy", "info@alamal.local", "0225551234"}, {"Green Valley Farms", "farm@greenvalley.local", "0453334455"},
            {"Horizon Schools", "office@horizon.local", "0226667788"}, {"Sunrise Bakery", "hello@sunrise.local", "0227778899"},
            {"Dr. Hany Fouad", "hany.fouad@mail.local", "01009988776"}, {"Mrs. Samia Lotfy", "samia.lotfy@mail.local", "01118877665"},
            {"Eng. Waleed Ashraf", "waleed.ashraf@mail.local", "01227766554"}, {"Cairo Tech Club", "club@cairotech.local", "0221112233"}};
        for (String[] d : donorNames) {
            companies.add(f.addDonor(new Donor(0, 0, d[0], d[1], d[2])));
        }

        // families, registered over the last eight months
        String[] families = {"Abdelrahman", "Samir", "El-Masry", "Hamdy", "Shawky", "Ragab", "Fawzy", "Soliman", "Zaki",
            "Gaber", "Nassar", "Barakat", "Hegazy", "Salem", "Kamel", "Ezzat", "Mansour", "Badawy", "Sherif", "Wahba",
            "Darwish", "Hafez", "Lotfy", "Ramadan", "Seif", "Tawfik", "Youssef", "Zidan"};
        List<NeedType> needs = f.needTypes();
        for (int i = 0; i < families.length; i++) {
            NeedType need = needs.get(i % needs.size());
            f.addBeneficiary(new Beneficiary(0, families[i] + " family", 2 + random.nextInt(7), need,
                1 + random.nextInt(5), LocalDate.now().minusDays(240 - i * 8L)));
        }

        // volunteers added by staff (not members)
        String[][] staffVolunteers = {
            {"Mariam Adel", "01012345678"}, {"Ziad Hamdy", "01123456789"}, {"Farida Nour", "01234567890"},
            {"Hassan Gamal", "01045678912"}, {"Dina Wagdy", "01156789123"}, {"Sherif Aly", "01267891234"}};
        List<Skill> skills = f.skills();
        for (int i = 0; i < staffVolunteers.length; i++) {
            Volunteer v = new Volunteer(0, 0, staffVolunteers[i][0], staffVolunteers[i][1], true);
            v.setSkills(List.of(skills.get(i % skills.size()), skills.get((i + 3) % skills.size())));
            volunteers.add(f.addVolunteer(v));
        }
        Volunteer away = new Volunteer(0, 0, "Khaled Omran", "01098765432", false);   // travelling: not available
        away.setSkills(List.of(skills.get(1)));
        volunteers.add(f.addVolunteer(away));

        // six members also volunteer through their own account
        for (int i = 0; i < 6; i++) {
            User m = members.get(i);
            f.logout();
            f.login(m.getUsername(), PASSWORD);
            volunteers.add(f.becomeVolunteer(memberNames[i][1], memberNames[i][2],
                List.of(skills.get((i * 2) % skills.size())), List.of()));
            f.logout();
            f.login("admin", "admin");
        }
    }

    // ---------------------------------------------------------------- the past

    private void donationsOfAMonth(int daysAgo) {
        LocalDate day = LocalDate.now().minusDays(daysAgo);
        asAdmin(() -> {
            String[] banks = {"National Bank of Egypt", "Banque Misr", "CIB", "QNB Alahli", "Bank of Alexandria"};
            for (int i = 0; i < 3; i++) {
                Donor d = companies.get(random.nextInt(companies.size()));
                f.donate("CHECK", new DonationRequest(d.getId(), 5000 + random.nextInt(56) * 1000, day.plusDays(i * 7),
                    0, null, "CHK-" + (10000 + random.nextInt(89999)), banks[random.nextInt(banks.length)], null, 0));
            }
            String[][] goods = {{"Food boxes", "250"}, {"Winter blankets", "180"}, {"School bags", "120"},
                {"Medicine kits", "300"}, {"Clothes bags", "90"}, {"Bread packs", "15"}};
            for (int i = 0; i < 2; i++) {
                String[] g = goods[random.nextInt(goods.length)];
                int quantity = 20 + random.nextInt(80);
                Donor d = companies.get(random.nextInt(companies.size()));
                f.donate("IN_KIND", new DonationRequest(d.getId(), quantity * Integer.parseInt(g[1]), day.plusDays(3 + i * 9),
                    0, null, null, null, g[0], quantity));
            }
        });
        // members give online and pay with a card, a wallet or cash
        for (int i = 0; i < 7; i++) {
            User m = members.get(random.nextInt(members.size()));
            asMember(m, () -> {
                Donation d = f.donate("ONLINE", new DonationRequest(f.myDonor().getId(), 100 + random.nextInt(30) * 50,
                    day.plusDays(random.nextInt(25)), 0, null, null, null, null, 0));
                pay(d);
            });
        }
    }

    private void pay(Donation d) {
        switch (random.nextInt(3)) {
            case 0 -> f.payDonation(d.getId(), new CardPaymentMethod(), "4111 1111 1111 " + (1000 + random.nextInt(8999)));
            case 1 -> f.payDonation(d.getId(), new WalletPaymentMethod(), "010" + (10000000 + random.nextInt(89999999)));
            default -> f.payDonation(d.getId(), new CashPaymentMethod(), "");
        }
    }

    /** Hands out aid to everyone who needs the item and can receive it (30-day rule). */
    private void aidRound(String item, int units, String policy) {
        asAdmin(() -> {
            f.setPolicy(policy);
            try {
                f.distribute(item, units);
            } catch (RuntimeException nobodyCanReceiveIt) {
                // every family that needs it got it in the last 30 days: nothing to hand out this time
            }
        });
    }

    /** An event that already happened: created, opened, people registered and helped, then completed. */
    private void pastEvent(String title, String typeName, String place, int capacity, int daysAgo, int hoursEach) {
        Event e = asAdminGet(() -> {
            Event ev = f.createEvent(new EventRequest(title, LocalDate.now().plusDays(1), place, capacity, typeId(typeName)));
            f.openEvent(ev.getId());
            return ev;
        });
        List<User> coming = pickMembers(6 + random.nextInt(6));
        for (User m : coming) {
            asMember(m, () -> f.registerForEvent(e.getId()));
        }
        // a donation made for this campaign
        asAdmin(() -> {
            Donor d = companies.get(random.nextInt(companies.size()));
            f.donate("CHECK", new DonationRequest(d.getId(), 15000 + random.nextInt(20) * 1000, LocalDate.now().minusDays(daysAgo + 5),
                e.getId(), null, "CHK-" + (10000 + random.nextInt(89999)), "Banque Misr", null, 0));
        });
        asAdmin(() -> {
            List<VolunteerAssignment> crew = assignAvailable(e, 4);
            f.startEvent(e.getId());
            for (EventRegistration r : f.registrationsFor(e.getId())) {
                if (random.nextInt(5) > 0) {   // most people came
                    f.markAttended(r.id());
                }
            }
            for (VolunteerAssignment a : crew) {
                f.logHours(a.id(), hoursEach);
            }
            f.completeEvent(e.getId());
            Db.update(conn, "UPDATE events SET date = ? WHERE id = ?", LocalDate.now().minusDays(daysAgo), e.getId());
        });
    }

    /** Assigns up to n volunteers who are qualified for the event (available, skilled, like its type). */
    private List<VolunteerAssignment> assignAvailable(Event e, int n) {
        List<VolunteerAssignment> crew = new ArrayList<>();
        // the first qualified volunteers in the list help at every event, so a few pass the 20 hours for a certificate
        for (Volunteer v : f.listVolunteers()) {
            if (crew.size() >= n) {
                break;
            }
            try {
                crew.add(f.assignVolunteer(v.getId(), e.getId(), tasks()[random.nextInt(tasks().length)]));
            } catch (RuntimeException notQualifiedOrAlreadyThere) {
                // skip: not available, or the event type is not one they prefer
            }
        }
        return crew;
    }

    private static String[] tasks() {
        return new String[] {"Packing boxes", "Registration desk", "Driving the van", "Serving food", "First-aid station", "Photos for social media"};
    }

    private void impactNotes() {
        asAdmin(() -> {
            f.addImpactNote("Food boxes", "Families say they skip fewer meals at the end of the month.", 4);
            f.addImpactNote("Winter blankets", "Every family visited in Shubra had enough blankets for the children.", 5);
            f.addImpactNote("School bags", "Attendance at the partner school went up after the fair.", 4);
            f.addImpactNote("Medical convoy", "120 check-ups in two days; 14 people referred to hospital.", 5);
            f.addImpactNote("Clothes bags", "Sizes did not always fit; sort by age next time.", 3);
        });
    }

    // ---------------------------------------------------------------- today

    private void today() {
        // an event happening today, with registrations, volunteers and some hours already logged
        Event workshop = asAdminGet(() -> {
            Event ev = f.createEvent(new EventRequest("First-aid workshop", LocalDate.now(), "Maadi branch", 30, typeId("Workshop")));
            f.openEvent(ev.getId());
            return ev;
        });
        for (User m : pickMembers(8)) {
            asMember(m, () -> f.registerForEvent(workshop.getId()));
        }
        asAdmin(() -> {
            List<VolunteerAssignment> crew = assignAvailable(workshop, 3);
            f.startEvent(workshop.getId());
            int marked = 0;
            for (EventRegistration r : f.registrationsFor(workshop.getId())) {
                if (marked++ < 4) {
                    f.markAttended(r.id());
                }
            }
            if (!crew.isEmpty()) {
                f.logHours(crew.get(0).id(), 3);
            }
        });

        // open events people are registering for, and planned ones
        Event ramadan = openEvent("Ramadan food-box drive", "Iftar", "Dokki branch", 120, 12);
        Event iftar = openEvent("Iftar tables in Sayeda Zeinab", "Iftar", "Sayeda Zeinab", 200, 25);
        Event run = openEvent("Charity run for orphans", "Fundraiser", "Zamalek club", 300, 40);
        asAdmin(() -> {
            f.createEvent(new EventRequest("Teaching kids to read", LocalDate.now().plusDays(55), "Maadi branch", 30, typeId("Workshop")));
            f.createEvent(new EventRequest("Clothes sorting day", LocalDate.now().plusDays(18), "Nasr City", 25, typeId("Outreach")));
        });
        for (User m : pickMembers(9)) {
            asMember(m, () -> f.registerForEvent(ramadan.getId()));
        }
        for (User m : pickMembers(5)) {
            asMember(m, () -> f.registerForEvent(iftar.getId()));
        }
        for (User m : pickMembers(11)) {
            asMember(m, () -> f.registerForEvent(run.getId()));
        }
        asAdmin(() -> {
            assignAvailable(ramadan, 4);
            f.sendReminder(ramadan.getId());
            Donor d = companies.get(0);
            f.donate("IN_KIND", new DonationRequest(d.getId(), 30000, LocalDate.now().minusDays(2), ramadan.getId(),
                null, null, null, "Ramadan food boxes", 120));
        });

        // this week's donations: some paid, some still waiting for payment, one cancelled, one declined
        for (int i = 0; i < 6; i++) {
            User m = members.get(i + 3);
            int n = i;
            asMember(m, () -> {
                Donation d = f.donate("ONLINE", new DonationRequest(f.myDonor().getId(), 150 + n * 125,
                    LocalDate.now().minusDays(n), n % 2 == 0 ? run.getId() : 0, null, null, null, null, 0));
                if (n < 3) {
                    pay(d);
                }
            });
        }
        asMember(members.get(0), () -> {
            Donation big = f.donate("ONLINE", new DonationRequest(f.myDonor().getId(), 99500, LocalDate.now(), 0,
                null, null, null, null, 0));
            f.payDonation(big.getId(), new CardPaymentMethod(), "4111 1111 1111 1111");   // over the provider limit: declined
        });
        asAdmin(() -> {
            for (Donation d : f.allDonations()) {
                if (d.getStatus().name().equals("PENDING")) {
                    f.cancelDonation(d.getId());   // a donor changed their mind
                    break;
                }
            }
        });

        // the user/user demo account has a little history too
        User demoUser = asAdminGet(() -> {
            for (User u : f.users()) {
                if (u.getUsername().equals("user")) {
                    return u;
                }
            }
            return null;
        });
        f.logout();
        f.login("user", "user");
        Donation mine = f.donate("ONLINE", new DonationRequest(f.myDonor().getId(), 500, LocalDate.now().minusDays(9), 0,
            null, null, null, null, 0));
        f.payDonation(mine.getId(), new CardPaymentMethod(), "4111 1111 1111 1111");
        f.registerForEvent(ramadan.getId());
        f.logout();

        // messages from the staff, by different channels
        long userId = demoUser == null ? 0 : demoUser.getId();
        asAdmin(() -> {
            f.setChannel("SMS");
            f.sendMessage(members.get(1).getId(), "Your volunteer T-shirt is ready at the Dokki branch.");
            f.setChannel("SOCIAL");
            f.sendMessage(members.get(2).getId(), "Thank you for sharing the charity run on your page!");
            f.setChannel("EMAIL");
            if (userId > 0) {
                f.sendMessage(userId, "Welcome to Resala! Check the open events and join us this Ramadan.");
            }
            f.setPolicy("Equal");
        });
    }

    private Event openEvent(String title, String typeName, String place, int capacity, int inDays) {
        return asAdminGet(() -> {
            Event ev = f.createEvent(new EventRequest(title, LocalDate.now().plusDays(inDays), place, capacity, typeId(typeName)));
            f.openEvent(ev.getId());
            return ev;
        });
    }

    // ---------------------------------------------------------------- helpers

    /**
     * Runs one moment of the past, then moves the rows it made back to that day:
     * payments, aid, impact notes, messages and audit lines (donations already carry their own date).
     */
    private void phase(int daysAgo, Runnable what) {
        long payments = maxId("payments");
        long aid = maxId("distributions");
        long notes = maxId("impact_notes");
        long messages = maxId("messages");
        long audit = maxId("audit_log");
        what.run();
        LocalDateTime when = LocalDate.now().minusDays(daysAgo).atTime(9 + random.nextInt(9), random.nextInt(60));
        LocalDate day = when.toLocalDate();
        Db.update(conn, "UPDATE payments SET date = (SELECT donation_date FROM donations WHERE donations.id = payments.donation_id) WHERE id > ?", payments);
        Db.update(conn, "UPDATE distributions SET date = ? WHERE id > ?", day, aid);
        Db.update(conn, "UPDATE impact_notes SET date = ? WHERE id > ?", day, notes);
        Db.update(conn, "UPDATE messages SET sent_at = ? WHERE id > ?", when.format(SQL_TIME), messages);
        Db.update(conn, "UPDATE audit_log SET time = ? WHERE id > ?", when.format(SQL_TIME), audit);
    }

    private long maxId(String table) {
        return Db.count(conn, "SELECT COALESCE(MAX(id), 0) FROM " + table);
    }

    private long typeId(String name) {
        for (EventType t : f.eventTypes()) {
            if (t.name().equals(name)) {
                return t.id();
            }
        }
        throw new IllegalArgumentException("No event type " + name);
    }

    private List<User> pickMembers(int n) {
        List<User> copy = new ArrayList<>(members);
        List<User> picked = new ArrayList<>();
        while (picked.size() < n && !copy.isEmpty()) {
            picked.add(copy.remove(random.nextInt(copy.size())));
        }
        return picked;
    }

    private void asAdmin(Runnable r) {
        f.logout();
        f.login("admin", "admin");
        r.run();
        f.logout();
    }

    private <T> T asAdminGet(java.util.function.Supplier<T> s) {
        f.logout();
        f.login("admin", "admin");
        T result = s.get();
        f.logout();
        return result;
    }

    private void asMember(User m, Runnable r) {
        f.logout();
        f.login(m.getUsername(), PASSWORD);
        r.run();
        f.logout();
    }
}
