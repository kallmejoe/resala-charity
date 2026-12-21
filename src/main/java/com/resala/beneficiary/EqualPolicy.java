package com.resala.beneficiary;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Everyone gets the same share; the remainder goes to the first people in the list. */
public class EqualPolicy implements DistributionPolicy {

    @Override
    public Map<Beneficiary, Integer> allocate(List<Beneficiary> people, int total) {
        Map<Beneficiary, Integer> out = new LinkedHashMap<>();
        if (people.isEmpty() || total <= 0) {
            return out;
        }
        int share = total / people.size();
        int extra = total % people.size();
        for (int i = 0; i < people.size(); i++) {
            int qty = share + (i < extra ? 1 : 0);
            if (qty > 0) {
                out.put(people.get(i), qty);
            }
        }
        return out;
    }

    @Override
    public String getName() { return "Equal"; }
}
