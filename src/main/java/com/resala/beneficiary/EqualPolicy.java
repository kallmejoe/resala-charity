package com.resala.beneficiary;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// same share for everyone, the first ones take the leftover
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
