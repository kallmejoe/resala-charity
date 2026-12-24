package com.resala.command;

import com.resala.beneficiary.BeneficiaryService;
import com.resala.beneficiary.Aid;

// gives aid to a family, undo deletes it
public class GiveAidCommand implements Command {

    private final BeneficiaryService receiver;
    private final long beneficiaryId;
    private final String item;
    private final int quantity;
    private Aid aid;

    public GiveAidCommand(BeneficiaryService receiver, long beneficiaryId, String item, int quantity) {
        this.receiver = receiver;
        this.beneficiaryId = beneficiaryId;
        this.item = item;
        this.quantity = quantity;
    }

    @Override
    public void execute() {
        aid = receiver.giveAid(beneficiaryId, item, quantity);
    }

    @Override
    public void undo() {
        receiver.deleteAid(aid.id());
    }

    @Override
    public String describe() {
        return "give " + quantity + " " + item + " to beneficiary #" + beneficiaryId;
    }

    public Aid getAid() {
        return aid;
    }
}
