package com.resala.controller;

import com.resala.auth.Role;
import com.resala.auth.SessionManager;
import com.resala.auth.User;
import com.resala.donation.DonationRequest;
import org.junit.jupiter.api.Test;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.*;

// protection proxy: calls every method of every proxy as a visitor, a member and an admin
// the real controllers are fakes that only write down which method was called
class ProxyRulesTest {

    private static final Set<String> NO_LOGIN_NEEDED = Set.of("login", "logout", "register");
    private static final Set<String> ADMIN_ONLY = Set.of(
        "users", "changeRole", "setActive", "lookups", "addLookup", "updateLookup", "deleteLookup", "activityLog",
        "sendMessage", "setChannel",
        "paymentHistory", "listDonors", "addDonor", "updateDonor", "deleteDonor", "allDonations", "cancelDonation",
        "totalRaised",
        "createEvent", "updateEvent", "deleteEvent", "openEvent", "startEvent", "completeEvent", "sendReminder",
        "registrationsFor", "markAttended",
        "listVolunteers", "addVolunteer", "updateVolunteer", "deleteVolunteer", "assignVolunteer", "assignmentsFor",
        "logHours", "undoVolunteers", "nextVolunteerUndo",
        "listBeneficiaries", "addBeneficiary", "updateBeneficiary", "deleteBeneficiary", "giveAid", "shareAid",
        "setPolicy", "aidHistory", "addImpactNote", "undoAid", "nextAidUndo",
        "donationReport", "volunteerReport", "impactReport");
    // a member can use these only for their own things, AccessProxyTest checks them with real data
    private static final Set<String> OWN_ONLY = Set.of("donate", "pay", "receipt", "yearlyStatement",
        "cancelRegistration", "assignmentsOf", "certificate");

    private final SessionManager session = new SessionManager();
    private final List<String> reached = new ArrayList<>();
    private final List<Object> proxies = List.of(
        new AccountControllerProxy(fake(AccountActions.class), session),
        new AdminControllerProxy(fake(AdminActions.class), session),
        new DonationControllerProxy(fake(DonationActions.class), session),
        new EventControllerProxy(fake(EventActions.class), session),
        new VolunteerControllerProxy(fake(VolunteerActions.class), session),
        new BeneficiaryControllerProxy(fake(BeneficiaryActions.class), session),
        new ReportControllerProxy(fake(ReportActions.class), session));

    @Test
    void theListsNameRealMethods() {
        Set<String> all = new TreeSet<>();
        for (Object proxy : proxies) {
            for (Method m : proxy.getClass().getInterfaces()[0].getMethods()) {
                all.add(m.getName());
            }
        }
        assertTrue(all.containsAll(NO_LOGIN_NEEDED));
        assertTrue(all.containsAll(ADMIN_ONLY));
        assertTrue(all.containsAll(OWN_ONLY));
    }

    @Test
    void aVisitorCanOnlyLogInAndSignUp() {
        for (Object proxy : proxies) {
            for (Method m : proxy.getClass().getInterfaces()[0].getMethods()) {
                String error = call(proxy, m);
                if (NO_LOGIN_NEEDED.contains(m.getName())) {
                    assertReached(m, error);
                } else {
                    assertRefused(m, "Please log in first.", error);
                }
            }
        }
    }

    @Test
    void aMemberCannotReachAdminMethods() {
        session.start(user(Role.USER));
        for (Object proxy : proxies) {
            for (Method m : proxy.getClass().getInterfaces()[0].getMethods()) {
                if (OWN_ONLY.contains(m.getName())) {
                    continue;
                }
                String error = call(proxy, m);
                if (ADMIN_ONLY.contains(m.getName())) {
                    assertRefused(m, "Only an admin can do this.", error);
                } else {
                    assertReached(m, error);
                }
            }
        }
    }

    @Test
    void anAdminReachesEverything() {
        session.start(user(Role.ADMIN));
        for (Object proxy : proxies) {
            for (Method m : proxy.getClass().getInterfaces()[0].getMethods()) {
                assertReached(m, call(proxy, m));
            }
        }
    }

    private void assertReached(Method m, String error) {
        assertNull(error, m.getName());
        assertEquals(List.of(m.getName()), reached);
    }

    private void assertRefused(Method m, String message, String error) {
        assertEquals(message, error, m.getName());
        assertEquals(List.of(), reached, "the real controller must not be called");
    }

    // returns the error message, or null if it worked
    private String call(Object proxy, Method m) {
        reached.clear();
        Object[] args = new Object[m.getParameterCount()];
        for (int i = 0; i < args.length; i++) {
            args[i] = emptyValue(m.getParameterTypes()[i]);
        }
        try {
            m.invoke(proxy, args);
            return null;
        } catch (InvocationTargetException e) {
            return String.valueOf(e.getCause().getMessage());
        } catch (IllegalAccessException e) {
            throw new AssertionError(e);
        }
    }

    private <T> T fake(Class<T> type) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, (self, m, args) -> {
            reached.add(m.getName());
            return emptyValue(m.getReturnType());
        }));
    }

    private static Object emptyValue(Class<?> type) {
        if (type == long.class) {
            return 0L;
        } else if (type == int.class) {
            return 0;
        } else if (type == double.class) {
            return 0.0;
        } else if (type == boolean.class) {
            return false;
        } else if (type == DonationRequest.class) {
            return new DonationRequest(0, 0, 0, null, null, null, 0);
        }
        return null;
    }

    private static User user(Role role) {
        return new User(1, "someone", "someone@test.local", "hash", role, true, null);
    }
}
