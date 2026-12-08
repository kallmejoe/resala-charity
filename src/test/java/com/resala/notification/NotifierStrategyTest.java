package com.resala.notification;

import com.resala.TestDb;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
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
}
