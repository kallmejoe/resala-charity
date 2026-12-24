package com.resala.beneficiary;

import com.resala.TestDb;
import com.resala.admin.NeedType;
import com.resala.command.CommandManager;
import com.resala.command.RecordDistributionCommand;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class BeneficiaryServiceTest {

    private Connection conn;
    private BeneficiaryService service;
    private NeedType food;

    @BeforeEach
    void setUp() {
        conn = TestDb.fresh();
        service = new BeneficiaryService(conn);
        food = new NeedType(TestDb.lookup(conn, "need_types", "Food"), "Food");
    }

    private Beneficiary add(String name, int family, int need, int daysAgo) {
        return service.addBeneficiary(new Beneficiary(0, name, family, food, need, LocalDate.now().minusDays(daysAgo)));
    }

    @Test
    void eachPolicySplitsDifferently() {
        Beneficiary a = add("A", 2, 1, 10);
        Beneficiary b = add("B", 4, 5, 5);
        List<Beneficiary> people = List.of(a, b);

        Map<Beneficiary, Integer> equal = new EqualPolicy().allocate(people, 11);
        assertEquals(6, equal.get(a));
        assertEquals(5, equal.get(b));

        Map<Beneficiary, Integer> byNeed = new ByNeedPolicy().allocate(people, 11);
        assertEquals(11, byNeed.values().stream().mapToInt(Integer::intValue).sum());
        assertTrue(byNeed.get(b) > byNeed.getOrDefault(a, 0));

        Map<Beneficiary, Integer> fifo = new FifoPolicy().allocate(people, 3);
        assertEquals(2, fifo.get(a));
        assertEquals(1, fifo.get(b));
    }

    @Test
    void distributeUsesThePolicyAndBlocksRepeatAidWithin30Days() {
        Beneficiary a = add("A", 2, 1, 10);
        add("B", 4, 5, 5);
        service.setPolicy(new FifoPolicy());
        List<Distribution> given = service.distribute("Food", 6);
        assertEquals(6, given.stream().mapToInt(Distribution::quantity).sum());
        assertFalse(service.canReceive(a.getId(), "Food"));
        assertThrows(IllegalStateException.class, () -> service.distribute("Food", 5));
        assertEquals(1, service.history(a.getId()).size());
    }

    @Test
    void impactNotesShowInTheSummary() {
        add("A", 2, 1, 1);
        service.distribute("Food", 3);
        service.addImpactNote("Food boxes", "Families report fewer skipped meals", 4);
        String summary = service.impactSummary();
        assertTrue(summary.contains("Beneficiaries helped: 1"), summary);
        assertTrue(summary.contains("Food boxes: rated 4.0/5"), summary);
    }

    @Test
    void summaryCountsAnItemOnceWhateverItsCase() {
        Beneficiary a = add("A", 2, 1, 1);
        Beneficiary b = add("B", 2, 1, 1);
        service.recordDistribution(a.getId(), "Food", 2);
        service.recordDistribution(b.getId(), "food", 3);
        String summary = service.impactSummary();
        assertTrue(summary.contains("Food: 5 unit(s)"), summary);
        assertFalse(summary.contains("food:"), summary);
    }

    @Test
    void recordDistributionRefusesTheSameItemWithin30Days() {
        Beneficiary a = add("A", 2, 1, 10);
        CommandManager commands = new CommandManager();
        commands.run(new RecordDistributionCommand(service, a.getId(), "Food", 1));

        IllegalStateException e = assertThrows(IllegalStateException.class,
            () -> commands.run(new RecordDistributionCommand(service, a.getId(), "food", 1)));
        assertEquals("This beneficiary already received food in the last 30 days.", e.getMessage());
        assertEquals(1, service.history(a.getId()).size());
        assertTrue(commands.peek().startsWith("give 1 Food"));

        commands.undo();
        assertNull(commands.peek());
        commands.run(new RecordDistributionCommand(service, a.getId(), "Food", 1));
        assertEquals(1, service.history(a.getId()).size());
    }

    @Test
    void distributeIgnoresSpacesAroundTheItem() {
        add("A", 2, 1, 10);
        assertEquals(1, service.distribute(" Food ", 2).size());
        assertEquals("Food", service.history(service.listBeneficiaries().get(0).getId()).get(0).item());
    }

    @Test
    void cannotDeleteABeneficiaryWithAidHistory() {
        Beneficiary a = add("A", 1, 1, 60);
        Beneficiary b = add("B", 1, 1, 60);
        service.recordDistribution(a.getId(), "Food", 1);

        IllegalStateException e = assertThrows(IllegalStateException.class, () -> service.deleteBeneficiary(a.getId()));
        assertEquals("This beneficiary has an aid history and cannot be deleted.", e.getMessage());
        assertEquals(1, service.history(a.getId()).size());

        service.deleteBeneficiary(b.getId());
        assertThrows(IllegalArgumentException.class, () -> service.getBeneficiary(b.getId()));
    }
}
