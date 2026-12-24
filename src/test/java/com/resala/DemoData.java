package com.resala;

import com.resala.admin.AdminService;
import com.resala.admin.EventType;
import com.resala.admin.NeedType;
import com.resala.admin.Skill;
import com.resala.auth.AuthService;
import com.resala.auth.Role;
import com.resala.auth.SessionManager;
import com.resala.auth.User;
import com.resala.beneficiary.Beneficiary;
import com.resala.beneficiary.BeneficiaryService;
import com.resala.beneficiary.SharePolicy;
import com.resala.core.DatabaseManager;
import com.resala.core.Db;
import com.resala.donation.Donation;
import com.resala.donation.DonationFacade;
import com.resala.donation.DonationRequest;
import com.resala.donation.DonationType;
import com.resala.donation.DonationService;
import com.resala.donation.Donor;
import com.resala.event.AttendeeNotificationObserver;
import com.resala.event.Event;
import com.resala.event.EventRegistration;
import com.resala.event.EventRequest;
import com.resala.event.EventService;
import com.resala.event.LogObserver;
import com.resala.notification.EmailStrategy;
import com.resala.notification.Notifier;
import com.resala.payment.FakePaymentGatewayAdapter;
import com.resala.payment.FakePaymentProvider;
import com.resala.payment.PaymentService;
import com.resala.volunteer.Volunteer;
import com.resala.volunteer.VolunteerAssignment;
import com.resala.volunteer.VolunteerService;

import java.sql.Connection;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

// fills an empty database with about 13 months of demo data
// run it with: mvn test-compile exec:java@demo-data
// it uses the real services, so all the rules still apply, then moves the dates back
public class DemoData {

    static final String PASSWORD = "demo1234";
    private static final int FIRST_DAY = 395;

    // username is made from the name: "Sharqawy Wael" logs in as sharqawy.wael
    static final String[] MEMBERS = {
        "Sharqawy Wael", "Youssef Tarek", "Mohamed Osama", "Islam Nashaat", "Fady Joseph", "Ziyad El Nemer",
        "Ahmed Nasri", "Hady Abdelaziz", "Saif Amjad", "Youssef Haddad", "Ahmed Mostafa", "Naira Wasseem",
        "Mariam Tarek", "Loay Khaled", "Kevin David", "Salma Moussa", "Renad Ibrahim", "Sara Mahmoud",
        "Ali Ashraf", "Habiba Sherif", "Jana Tamer", "Omar Tarek"};

    private static final String[] COMPANIES = {
        "Nile Foods Co.", "Delta Textiles", "Al-Amal Pharmacy", "Green Valley Farms", "Horizon Schools", "Sunrise Bakery"};

    private static final String[] FAMILIES = {
        "Abdelrahman", "Samir", "El-Masry", "Hamdy", "Shawky", "Ragab", "Fawzy", "Soliman", "Zaki", "Gaber",
        "Nassar", "Barakat", "Hegazy", "Salem", "Kamel", "Ezzat", "Mansour", "Badawy", "Wahba", "Darwish",
        "Hafez", "Lotfy", "Ramadan", "Seif", "Tawfik", "Zidan", "Gomaa", "Anwar"};

    // days ago is negative for events in the future
    private record DemoEvent(String title, String type, String place, int capacity, int daysAgo) {}

    private static final DemoEvent[] EVENTS = {
        new DemoEvent("Winter blankets drive", "Outreach", "Shubra branch", 80, 340),
        new DemoEvent("Teaching day for kids", "Workshop", "Maadi branch", 40, 300),
        new DemoEvent("Ramadan food boxes", "Iftar", "Dokki branch", 120, 262),
        new DemoEvent("Iftar tables", "Iftar", "Sayeda Zeinab", 200, 240),
        new DemoEvent("Spring charity bazaar", "Fundraiser", "Heliopolis club", 150, 190),
        new DemoEvent("Medical convoy to Fayoum", "Medical convoy", "Fayoum villages", 40, 145),
        new DemoEvent("Back to school fair", "Fundraiser", "Nasr City branch", 150, 105),
        new DemoEvent("Orphans fun day", "Outreach", "Zamalek club", 60, 62),
        new DemoEvent("Clothes sorting day", "Outreach", "Mohandessin branch", 30, 25),
        new DemoEvent("First aid workshop", "Workshop", "Maadi branch", 30, 0),
        new DemoEvent("Winter coats drive", "Outreach", "Shubra branch", 100, -6),
        new DemoEvent("Charity run", "Fundraiser", "Zamalek club", 300, -10),
        new DemoEvent("Small cooking class", "Workshop", "Dokki branch", 8, -13),
        new DemoEvent("Medical convoy to Minya", "Medical convoy", "Minya villages", 40, -45),
        new DemoEvent("Ramadan planning day", "Workshop", "Maadi branch", 50, -60)};

    private static final String[] DATED_TABLES = {"donations.donation_date", "payments.date", "distributions.date",
        "impact_notes.date", "beneficiaries.registered_on"};
    private static final String[] TIMED_TABLES = {"users.created_at", "messages.sent_at", "audit_log.time"};

    private final Connection conn;
    private final Random random = new Random(2026);   // the same data every time
    private final AuthService auth;
    private final AdminService admin;
    private final DonationService donations;
    private final DonationFacade donationFacade;
    private final EventService events;
    private final VolunteerService volunteers;
    private final BeneficiaryService beneficiaries;

    private final List<User> members = new ArrayList<>();
    private final List<Donor> memberDonors = new ArrayList<>();
    private final List<Donor> companies = new ArrayList<>();
    private final long[] eventIds = new long[EVENTS.length];

    public DemoData(Connection conn) {
        this.conn = conn;
        SessionManager session = new SessionManager();
        // no api key, so no real email is ever sent
        Notifier notifier = new Notifier(conn, new EmailStrategy(null, null, null));
        auth = new AuthService(conn, session);
        admin = new AdminService(conn, session);
        donations = new DonationService(conn, notifier);
        PaymentService payments = new PaymentService(conn, new FakePaymentGatewayAdapter(new FakePaymentProvider()), donations);
        donationFacade = new DonationFacade(donations, payments);
        events = new EventService(conn);
        new AttendeeNotificationObserver(events, notifier, conn);
        new LogObserver(events, conn, session);
        volunteers = new VolunteerService(conn, events);
        beneficiaries = new BeneficiaryService(conn);
        session.start(auth.findByUsername("admin"));
    }

    public static void main(String[] args) {
        Connection conn = DatabaseManager.getInstance().getConnection();
        if (!isEmpty(conn)) {
            System.out.println("Nothing was added: the database already has data.");
            System.out.println("To start fresh, close the app, delete data/resala-phase2.db and run this again.");
            return;
        }
        System.out.println("Adding demo data...");
        new DemoData(conn).fill();
        System.out.println("Done. Log in as admin / admin, or as a member, for example sharqawy.wael / " + PASSWORD);
    }

    // only the admin and user accounts are there
    static boolean isEmpty(Connection conn) {
        return Db.count(conn, "SELECT COUNT(*) FROM users") <= 2
            && Db.count(conn, "SELECT COUNT(*) FROM donors") == 0
            && Db.count(conn, "SELECT COUNT(*) FROM events") == 0
            && Db.count(conn, "SELECT COUNT(*) FROM volunteers") == 0
            && Db.count(conn, "SELECT COUNT(*) FROM beneficiaries") == 0
            && Db.count(conn, "SELECT COUNT(*) FROM audit_log") == 0;
    }

    // lives every day again, the oldest day first
    public void fill() {
        addListsAndCompanies();
        moveNewRowsTo(FIRST_DAY);
        for (int day = FIRST_DAY; day >= 0; day--) {
            long[] before = lastIds();
            addPeople(day);
            addDonations(day);
            shareAid(day);
            runEvents(day);
            addImpactNotes(day);
            moveNewRowsTo(day, before);
        }
    }

    private void addListsAndCompanies() {
        for (String skill : new String[] {"Cooking", "Driving", "First aid", "Photography"}) {
            admin.addLookup("skills", skill);
        }
        admin.addLookup("event_types", "Medical convoy");
        admin.addLookup("event_types", "Iftar");
        for (int i = 0; i < COMPANIES.length; i++) {
            companies.add(donations.addDonor(new Donor(0, 0, COMPANIES[i], "company" + (i + 1) + "@demo.local", "022000000" + i)));
        }
    }

    // a new member every 8 days and a new family every 12 days, until they are all in
    private void addPeople(int day) {
        int passed = FIRST_DAY - day;
        int m = passed / 8;
        if (passed % 8 == 0 && m < MEMBERS.length) {
            String username = MEMBERS[m].toLowerCase().replace(' ', '.');
            User user = auth.register(username, username + "@demo.local", PASSWORD, Role.USER);
            String phone = String.format("010000000%02d", m + 1);
            members.add(user);
            memberDonors.add(donations.addDonor(new Donor(0, user.getId(), MEMBERS[m], user.getEmail(), phone)));
            // the first six and every second one after them also volunteer
            if (m < 6 || m % 2 == 0) {
                List<Skill> skills = volunteers.listSkills();
                List<Skill> mine = List.of(skills.get(m % skills.size()), skills.get((m + 2) % skills.size()));
                volunteers.becomeVolunteer(user.getId(), MEMBERS[m], phone, mine, List.of());
            }
        }
        int f = passed / 12;
        if (passed % 12 == 0 && f < FAMILIES.length) {
            List<NeedType> needs = beneficiaries.listNeedTypes();
            beneficiaries.addBeneficiary(new Beneficiary(0, FAMILIES[f] + " family", 2 + random.nextInt(6),
                needs.get(f % needs.size()), 1 + random.nextInt(5), LocalDate.now()));
        }
    }

    private void addDonations(int day) {
        // members give online
        if (random.nextInt(3) == 0) {
            Donor donor = memberDonors.get(random.nextInt(memberDonors.size()));
            Donation d = donationFacade.donate(DonationType.ONLINE,
                new DonationRequest(donor.getId(), 50 + random.nextInt(40) * 50, 0, null, null, null, 0));
            if (random.nextInt(12) == 0) {
                donationFacade.cancel(d.getId());
            } else if (day > 10 || random.nextInt(2) == 0) {   // some of the last ones are not paid yet
                pay(d);
            }
        }
        // companies give checks and goods
        if (day % 16 == 5) {
            String[] banks = {"National Bank of Egypt", "Banque Misr", "CIB"};
            Donor donor = companies.get(random.nextInt(companies.size()));
            donationFacade.donate(DonationType.CHECK, new DonationRequest(donor.getId(), 5000 + random.nextInt(30) * 1000, 0,
                "CHK-" + (10000 + random.nextInt(90000)), banks[random.nextInt(banks.length)], null, 0));
        }
        if (day % 20 == 9) {
            String[] goods = {"Food boxes", "Winter blankets", "School bags", "Medicine kits", "Clothes bags"};
            Donor donor = companies.get(random.nextInt(companies.size()));
            int quantity = 20 + random.nextInt(60);
            donationFacade.donate(DonationType.IN_KIND, new DonationRequest(donor.getId(), quantity * 150, 0, null, null,
                goods[random.nextInt(goods.length)], quantity));
        }
        // the fake bank refuses more than 100,000, so this payment fails
        if (day == 3) {
            Donation big = donationFacade.donate(DonationType.ONLINE,
                new DonationRequest(memberDonors.get(0).getId(), 120000, 0, null, null, null, 0));
            donationFacade.pay(big.getId(), "CARD", "4111 1111 1111 1111");
        }
    }

    private void pay(Donation d) {
        int choice = random.nextInt(3);
        if (choice == 0) {
            donationFacade.pay(d.getId(), "CARD", "4111 1111 1111 1111");
        } else if (choice == 1) {
            donationFacade.pay(d.getId(), "WALLET", "01000000000");
        } else {
            donationFacade.pay(d.getId(), "CASH", "");
        }
    }

    // every 12 days one kind of aid is shared, each time with the next kind and the next policy
    private void shareAid(int day) {
        if (day > 330 || day % 12 != 4) {
            return;
        }
        int round = day / 12;
        List<NeedType> needs = beneficiaries.listNeedTypes();
        List<SharePolicy> policies = beneficiaries.availablePolicies();
        beneficiaries.setPolicy(policies.get(round % policies.size()));
        beneficiaries.shareAid(needs.get(round % needs.size()).name(), 15 + random.nextInt(25));
    }

    private void runEvents(int day) {
        for (int i = 0; i < EVENTS.length; i++) {
            DemoEvent e = EVENTS[i];
            // events are planned 20 days before, open 14 days before
            if (day == e.daysAgo() + 20 || (day == 0 && e.daysAgo() < -20)) {
                eventIds[i] = plan(e);
            }
            if (day == e.daysAgo() + 14) {
                events.openEvent(eventIds[i]);
                fillSeats(e, eventIds[i]);
            }
            if (day == e.daysAgo() + 2) {
                events.sendReminder(eventIds[i]);
            }
            if (day == e.daysAgo()) {
                events.startEvent(eventIds[i]);
                takeAttendance(eventIds[i], day);
                if (day > 0) {   // the event of today is still running
                    events.completeEvent(eventIds[i]);
                }
            }
        }
    }

    private long plan(DemoEvent e) {
        long typeId = 0;
        for (EventType t : events.listEventTypes()) {
            if (t.name().equals(e.type())) {
                typeId = t.id();
            }
        }
        LocalDate today = LocalDate.now();
        LocalDate realDate = today.minusDays(e.daysAgo());
        // the app refuses a new event in the past, so make it today and then move it
        long id = events.createEvent(new EventRequest(e.title(), today, e.place(), e.capacity(), typeId)).getId();
        Db.update(conn, "UPDATE events SET date = ? WHERE id = ?", realDate, id);
        Db.update(conn, "UPDATE audit_log SET action = REPLACE(action, ?, ?) WHERE id = (SELECT MAX(id) FROM audit_log)",
            today, realDate);
        return id;
    }

    private void fillSeats(DemoEvent e, long eventId) {
        int seats = e.capacity();
        for (User member : members) {
            if (seats > 0 && random.nextInt(10) < 6) {
                events.register(eventId, member.getId());
                seats--;
            }
        }
        // the first volunteers help the most, so some of them get a certificate (20 hours)
        String[] tasks = {"Packing boxes", "Registration desk", "Driving the van", "Serving food", "Taking photos"};
        int helpers = 0;
        for (Volunteer v : volunteers.listVolunteers()) {
            if (helpers < tasks.length && v.isQualifiedFor(events.getEvent(eventId)) && random.nextInt(10) < 6) {
                volunteers.assign(v.getId(), eventId, tasks[helpers]);
                helpers++;
            }
        }
    }

    private void takeAttendance(long eventId, int day) {
        for (EventRegistration r : events.registrationsFor(eventId)) {
            if (random.nextInt(10) < 8) {
                events.markAttended(r.id());
            }
        }
        if (day > 0) {
            for (VolunteerAssignment a : volunteers.assignmentsFor(eventId)) {
                volunteers.logHours(a.id(), 4 + random.nextInt(5));
            }
        }
    }

    private void addImpactNotes(int day) {
        if (day == 330) {
            beneficiaries.addImpactNote("Winter blankets", "Every family in Shubra had enough blankets for the children.", 5);
        } else if (day == 235) {
            beneficiaries.addImpactNote("Food boxes", "Families skipped fewer meals at the end of the month.", 4);
        } else if (day == 140) {
            beneficiaries.addImpactNote("Medical convoy", "120 check-ups in two days, 14 people sent to hospital.", 5);
        } else if (day == 98) {
            beneficiaries.addImpactNote("School bags", "More children came to school after the fair.", 4);
        } else if (day == 20) {
            beneficiaries.addImpactNote("Clothes bags", "Some sizes did not fit, sort by age next time.", 3);
        }
    }

    // ---- moving the dates back

    // the last id of every table that has a date
    private long[] lastIds() {
        long[] ids = new long[DATED_TABLES.length + TIMED_TABLES.length];
        for (int i = 0; i < ids.length; i++) {
            ids[i] = Db.count(conn, "SELECT COALESCE(MAX(id), 0) FROM " + column(i)[0]);
        }
        return ids;
    }

    private void moveNewRowsTo(int daysAgo) {
        moveNewRowsTo(daysAgo, new long[DATED_TABLES.length + TIMED_TABLES.length]);
    }

    private void moveNewRowsTo(int daysAgo, long[] before) {
        for (int i = 0; i < before.length; i++) {
            String table = column(i)[0];
            String column = column(i)[1];
            if (i < DATED_TABLES.length) {
                Db.update(conn, "UPDATE " + table + " SET " + column + " = ? WHERE id > ?",
                    LocalDate.now().minusDays(daysAgo), before[i]);
            } else {
                Db.update(conn, "UPDATE " + table + " SET " + column + " = datetime('now', ?) WHERE id > ?",
                    "-" + daysAgo + " days", before[i]);
            }
        }
    }

    // "donations.donation_date" -> table and column
    private static String[] column(int i) {
        String name = i < DATED_TABLES.length ? DATED_TABLES[i] : TIMED_TABLES[i - DATED_TABLES.length];
        return name.split("\\.");
    }
}
