package com.resala.controller;

import com.resala.admin.NeedType;
import com.resala.beneficiary.Beneficiary;
import com.resala.beneficiary.BeneficiaryService;
import com.resala.beneficiary.Distribution;
import com.resala.beneficiary.DistributionPolicy;
import com.resala.beneficiary.ImpactNote;
import com.resala.command.CommandManager;
import com.resala.command.RecordDistributionCommand;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

// mvc controller: families, giving aid and the distribution policy
public class BeneficiaryController implements Controller {

    public static final List<String> ACTIONS = List.of("listBeneficiaries", "addBeneficiary", "updateBeneficiary",
        "deleteBeneficiary", "giveAid", "distribute", "setPolicy", "policyName", "policies", "aidHistory",
        "addImpactNote", "impactSummary", "needTypes", "undoAid", "nextAidUndo");
    public static final List<String> ADMIN_ONLY = List.of("listBeneficiaries", "addBeneficiary", "updateBeneficiary",
        "deleteBeneficiary", "giveAid", "distribute", "setPolicy", "aidHistory", "addImpactNote", "impactSummary",
        "undoAid", "nextAidUndo");

    private final BeneficiaryService beneficiaries;
    private final ModelSubject model;
    // command pattern: this page has its own undo list
    private final CommandManager commands = new CommandManager();

    public BeneficiaryController(BeneficiaryService beneficiaries, ModelSubject model) {
        this.beneficiaries = beneficiaries;
        this.model = model;
    }

    @Override
    public Object handle(String action, Map<String, Object> in) {
        switch (action) {
            case "listBeneficiaries":
                return beneficiaries.listBeneficiaries();
            case "addBeneficiary":
                Beneficiary added = beneficiaries.addBeneficiary(beneficiary(in, 0));
                model.notifyObservers();
                return added;
            case "updateBeneficiary":
                beneficiaries.updateBeneficiary(Input.lng(in, "id"), beneficiary(in, Input.lng(in, "id")));
                model.notifyObservers();
                return null;
            case "deleteBeneficiary":
                beneficiaries.deleteBeneficiary(Input.lng(in, "id"));
                model.notifyObservers();
                return null;
            case "giveAid":
                RecordDistributionCommand cmd = new RecordDistributionCommand(beneficiaries, Input.lng(in, "beneficiaryId"),
                    null, Input.str(in, "item"), Input.integer(in, "quantity"));
                commands.run(cmd);
                model.notifyObservers();
                return cmd.getDistribution();
            case "distribute":
                List<Distribution> given = beneficiaries.distribute(Input.str(in, "item"), Input.integer(in, "quantity"));
                model.notifyObservers();
                return given;
            case "setPolicy":
                beneficiaries.setPolicy(policyNamed(Input.str(in, "policy")));
                model.notifyObservers();
                return null;
            case "policyName":
                return beneficiaries.getPolicy().getName();
            case "policies":
                return beneficiaries.availablePolicies();
            case "aidHistory":
                return beneficiaries.history(Input.lng(in, "beneficiaryId"));
            case "addImpactNote":
                ImpactNote note = beneficiaries.addImpactNote(Input.str(in, "program"), Input.str(in, "note"),
                    Input.integer(in, "rating"));
                model.notifyObservers();
                return note;
            case "impactSummary":
                return beneficiaries.impactSummary();
            case "needTypes":
                return beneficiaries.listNeedTypes();
            case "undoAid":
                String undone = commands.undo();
                model.notifyObservers();
                return undone;
            case "nextAidUndo":
                return commands.peek();
            default:
                throw new IllegalArgumentException("Unknown action: " + action);
        }
    }

    // called on login and logout, so no one undoes someone else's work
    public void clearUndo() {
        commands.clear();
    }

    // strategy pattern: the admin picks how items are split
    private DistributionPolicy policyNamed(String name) {
        for (DistributionPolicy p : beneficiaries.availablePolicies()) {
            if (p.getName().equalsIgnoreCase(name)) {
                return p;
            }
        }
        throw new IllegalArgumentException("Unknown policy: " + name);
    }

    private static Beneficiary beneficiary(Map<String, Object> in, long id) {
        Object need = in.get("needType");
        NeedType needType = null;
        if (need instanceof NeedType) {
            needType = (NeedType) need;
        }
        return new Beneficiary(id, Input.str(in, "name"), Input.integer(in, "familySize"), needType,
            Input.integer(in, "needLevel"), LocalDate.now());
    }
}
