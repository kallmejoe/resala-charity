package com.resala.beneficiary;

import com.resala.admin.NeedType;
import com.resala.core.Db;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Beneficiaries module. STRATEGY context: the DistributionPolicy decides how items are split.
 * The "item" of a distribution is the kind of aid (a need type such as Food or Clothing).
 */
public class BeneficiaryService {

    private static final int DAYS_BETWEEN_SAME_AID = 30;

    private final Connection conn;
    private DistributionPolicy policy = new EqualPolicy();

    public BeneficiaryService(Connection conn) {
        this.conn = conn;
    }

    public Beneficiary addBeneficiary(Beneficiary data) {
        validate(data);
        LocalDate registered = data.getRegisteredOn() == null ? LocalDate.now() : data.getRegisteredOn();
        long id = Db.insert(conn,
            "INSERT INTO beneficiaries (name, family_size, need_type_id, need_level, registered_on) VALUES (?, ?, ?, ?, ?)",
            data.getName().trim(), data.getFamilySize(), data.getNeedType() == null ? null : data.getNeedType().id(),
            data.getNeedLevel(), registered);
        return getBeneficiary(id);
    }

    public void updateBeneficiary(long id, Beneficiary data) {
        validate(data);
        if (Db.update(conn, "UPDATE beneficiaries SET name = ?, family_size = ?, need_type_id = ?, need_level = ? WHERE id = ?",
                data.getName().trim(), data.getFamilySize(), data.getNeedType() == null ? null : data.getNeedType().id(),
                data.getNeedLevel(), id) == 0) {
            throw new IllegalArgumentException("Beneficiary #" + id + " not found.");
        }
    }

    public void deleteBeneficiary(long id) {
        // CR5: keep the aid history, so a beneficiary who received aid cannot be deleted
        if (Db.count(conn, "SELECT COUNT(*) FROM distributions WHERE beneficiary_id = ?", id) > 0) {
            throw new IllegalStateException("This beneficiary has an aid history and cannot be deleted.");
        }
        if (Db.update(conn, "DELETE FROM beneficiaries WHERE id = ?", id) == 0) {
            throw new IllegalArgumentException("Beneficiary #" + id + " not found.");
        }
    }

    public void setPolicy(DistributionPolicy p) {
        this.policy = p;
    }

    public DistributionPolicy getPolicy() {
        return policy;
    }

    /** Splits `quantity` units of an aid type between the beneficiaries who need it and may receive it now. */
    public List<Distribution> distribute(String itemTyped, int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("Quantity must be more than zero.");
        }
        String item = itemTyped == null ? "" : itemTyped.trim(); // " Food " is the same item as "Food"
        List<Beneficiary> eligible = listBeneficiaries().stream()
            .filter(b -> b.getNeedType() != null && b.getNeedType().name().equalsIgnoreCase(item))
            .filter(b -> canReceive(b.getId(), item))
            .toList();
        if (eligible.isEmpty()) {
            throw new IllegalStateException("Nobody needing " + item + " can receive it right now.");
        }
        List<Distribution> given = new ArrayList<>();
        for (Map.Entry<Beneficiary, Integer> share : policy.allocate(eligible, quantity).entrySet()) {
            given.add(recordDistribution(share.getKey().getId(), null, item, share.getValue()));
        }
        return given;
    }

    public Distribution recordDistribution(long beneficiaryId, Long donationId, String item, int quantity) {
        if (item == null || item.isBlank() || quantity <= 0) {
            throw new IllegalArgumentException("Item and a positive quantity are required.");
        }
        getBeneficiary(beneficiaryId);
        if (!canReceive(beneficiaryId, item)) {
            throw new IllegalStateException("This beneficiary already received " + item.trim() + " in the last 30 days.");
        }
        LocalDate today = LocalDate.now();
        long id = Db.insert(conn, "INSERT INTO distributions (beneficiary_id, donation_id, item, quantity, date) VALUES (?, ?, ?, ?, ?)",
            beneficiaryId, donationId, item.trim(), quantity, today);
        return new Distribution(id, beneficiaryId, donationId, item.trim(), quantity, today);
    }

    /** Used by RecordDistributionCommand.undo(). */
    public void deleteDistribution(long id) {
        Db.update(conn, "DELETE FROM distributions WHERE id = ?", id);
    }

    /** CR5: one aid history per beneficiary. */
    public List<Distribution> history(long beneficiaryId) {
        return Db.list(conn, "SELECT id, beneficiary_id, donation_id, item, quantity, date FROM distributions WHERE beneficiary_id = ? ORDER BY date DESC, id DESC",
            BeneficiaryService::distribution, beneficiaryId);
    }

    /** CR4/CR5: no one receives the same kind of aid twice within 30 days. */
    public boolean canReceive(long benId, String needType) {
        if (needType != null) {
            needType = needType.trim(); // items are stored trimmed
        }
        String since = LocalDate.now().minusDays(DAYS_BETWEEN_SAME_AID).toString();
        return Db.count(conn, "SELECT COUNT(*) FROM distributions WHERE beneficiary_id = ? AND LOWER(item) = LOWER(?) AND date > ?",
            benId, needType, since) == 0;
    }

    public ImpactNote addImpactNote(String program, String note, int rating) {
        if (program == null || program.isBlank() || note == null || note.isBlank()) {
            throw new IllegalArgumentException("Program and note are required.");
        }
        if (rating < 1 || rating > 5) {
            throw new IllegalArgumentException("Rating must be from 1 to 5.");
        }
        LocalDate today = LocalDate.now();
        long id = Db.insert(conn, "INSERT INTO impact_notes (program, note, rating, date) VALUES (?, ?, ?, ?)",
            program.trim(), note.trim(), rating, today);
        return new ImpactNote(id, program.trim(), note.trim(), rating, today);
    }

    public String impactSummary() {
        StringBuilder s = new StringBuilder();
        long helped = Db.count(conn, "SELECT COUNT(DISTINCT beneficiary_id) FROM distributions");
        s.append("Beneficiaries helped: ").append(helped).append('\n');
        for (String line : Db.list(conn, "SELECT MIN(item), SUM(quantity) FROM distributions GROUP BY LOWER(item) ORDER BY LOWER(item)",
                rs -> "  " + rs.getString(1) + ": " + rs.getLong(2) + " unit(s)")) {
            s.append(line).append('\n');
        }
        for (String line : Db.list(conn, "SELECT program, ROUND(AVG(rating), 1), COUNT(*) FROM impact_notes GROUP BY program ORDER BY program",
                rs -> "  " + rs.getString(1) + ": rated " + rs.getDouble(2) + "/5 (" + rs.getLong(3) + " note(s))")) {
            s.append(line).append('\n');
        }
        return s.toString().trim();
    }

    // ---------------------------------------------------------------- queries

    public Beneficiary getBeneficiary(long id) {
        return Db.one(conn, SELECT_BENEFICIARY + " WHERE b.id = ?", BeneficiaryService::beneficiary, id)
            .orElseThrow(() -> new IllegalArgumentException("Beneficiary #" + id + " not found."));
    }

    public List<Beneficiary> listBeneficiaries() {
        return Db.list(conn, SELECT_BENEFICIARY + " ORDER BY b.registered_on, b.id", BeneficiaryService::beneficiary);
    }

    public List<ImpactNote> listImpactNotes() {
        return Db.list(conn, "SELECT id, program, note, rating, date FROM impact_notes ORDER BY id DESC",
            rs -> new ImpactNote(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getInt(4), LocalDate.parse(rs.getString(5))));
    }

    public List<DistributionPolicy> availablePolicies() {
        return List.of(new EqualPolicy(), new ByNeedPolicy(), new FifoPolicy());
    }

    /** Read-only list of need types for forms (editing them is admin-only, through the proxy). */
    public List<NeedType> listNeedTypes() {
        return Db.list(conn, "SELECT id, name FROM need_types ORDER BY name", rs -> new NeedType(rs.getLong(1), rs.getString(2)));
    }

    // ---------------------------------------------------------------- helpers

    private static final String SELECT_BENEFICIARY = """
        SELECT b.id, b.name, b.family_size, b.need_level, b.registered_on, n.id AS need_id, n.name AS need_name
        FROM beneficiaries b LEFT JOIN need_types n ON n.id = b.need_type_id""";

    private static Beneficiary beneficiary(ResultSet rs) throws SQLException {
        long needId = rs.getLong("need_id");
        NeedType need = rs.wasNull() ? null : new NeedType(needId, rs.getString("need_name"));
        return new Beneficiary(rs.getLong("id"), rs.getString("name"), rs.getInt("family_size"), need,
            rs.getInt("need_level"), LocalDate.parse(rs.getString("registered_on")));
    }

    private static Distribution distribution(ResultSet rs) throws SQLException {
        long donation = rs.getLong(3);
        Long donationId = rs.wasNull() ? null : donation;
        return new Distribution(rs.getLong(1), rs.getLong(2), donationId, rs.getString(4), rs.getInt(5), LocalDate.parse(rs.getString(6)));
    }

    private static void validate(Beneficiary b) {
        if (b == null || b.getName() == null || b.getName().isBlank()) {
            throw new IllegalArgumentException("Name is required.");
        }
        if (b.getFamilySize() < 1) {
            throw new IllegalArgumentException("Family size must be at least 1.");
        }
        if (b.getNeedLevel() < 1 || b.getNeedLevel() > 5) {
            throw new IllegalArgumentException("Need level must be from 1 to 5.");
        }
    }
}
