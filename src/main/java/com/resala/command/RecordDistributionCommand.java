package com.resala.command;

import com.resala.beneficiary.BeneficiaryService;
import com.resala.beneficiary.Distribution;

/** Records aid given to a beneficiary; undo deletes that record. */
public class RecordDistributionCommand implements Command {

    private final BeneficiaryService receiver;
    private final long beneficiaryId;
    private final Long donationId;
    private final String item;
    private final int quantity;
    private Distribution distribution;

    public RecordDistributionCommand(BeneficiaryService receiver, long beneficiaryId, Long donationId, String item, int quantity) {
        this.receiver = receiver;
        this.beneficiaryId = beneficiaryId;
        this.donationId = donationId;
        this.item = item;
        this.quantity = quantity;
    }

    @Override
    public void execute() {
        distribution = receiver.recordDistribution(beneficiaryId, donationId, item, quantity);
    }

    @Override
    public void undo() {
        receiver.deleteDistribution(distribution.id());
    }

    @Override
    public String describe() {
        return "give " + quantity + " " + item + " to beneficiary #" + beneficiaryId;
    }

    @Override
    public String scope() {
        return "BENEFICIARIES";
    }

    public Distribution getDistribution() {
        return distribution;
    }
}
