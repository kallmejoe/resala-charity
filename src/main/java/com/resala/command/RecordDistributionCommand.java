package com.resala.command;

import com.resala.beneficiary.BeneficiaryService;
import com.resala.beneficiary.Distribution;

// gives aid to a family, undo deletes it
public class RecordDistributionCommand implements Command {

    private final BeneficiaryService receiver;
    private final long beneficiaryId;
    private final String item;
    private final int quantity;
    private Distribution distribution;

    public RecordDistributionCommand(BeneficiaryService receiver, long beneficiaryId, String item, int quantity) {
        this.receiver = receiver;
        this.beneficiaryId = beneficiaryId;
        this.item = item;
        this.quantity = quantity;
    }

    @Override
    public void execute() {
        distribution = receiver.recordDistribution(beneficiaryId, item, quantity);
    }

    @Override
    public void undo() {
        receiver.deleteDistribution(distribution.id());
    }

    @Override
    public String describe() {
        return "give " + quantity + " " + item + " to beneficiary #" + beneficiaryId;
    }

    public Distribution getDistribution() {
        return distribution;
    }
}
