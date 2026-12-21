package com.resala.notification;

import com.resala.TestDb;
import com.resala.core.Db;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** STRATEGY: the Notifier delegates to whichever channel is set, and the channel can change at runtime. */
class NotifierStrategyTest {

    @Test
    void sendsThroughTheCurrentChannelAndSavesToInbox() {
        Connection conn = TestDb.fresh();
        long user = TestDb.user(conn, "mona");
        Notifier notifier = new Notifier(conn, new EmailStrategy());

        notifier.send(user, "hello by email");
        notifier.setStrategy(new SmsStrategy());
        notifier.send(user, "hello by sms");

        List<Message> inbox = notifier.inbox(user);
        assertEquals(2, inbox.size());
        assertEquals("SMS", inbox.get(0).channel());
        assertEquals("EMAIL", inbox.get(1).channel());
        assertEquals("hello by email", inbox.get(1).text());
    }

    @Test
    void smsGoesToThePhoneNumberNotTheEmail() {
        Connection conn = TestDb.fresh();
        long user = TestDb.user(conn, "mona");
        Db.insert(conn, "INSERT INTO volunteers (user_id, name, phone) VALUES (?, ?, ?)", user, "Mona", "01012345678");
        List<String> sentTo = new ArrayList<>();
        NotificationStrategy fakeSms = new NotificationStrategy() {
            @Override
            public void send(String to, String message) { sentTo.add(to); }

            @Override
            public String getName() { return "SMS"; }
        };
        new Notifier(conn, fakeSms).send(user, "hi");
        assertEquals(List.of("01012345678"), sentTo);
    }
}
