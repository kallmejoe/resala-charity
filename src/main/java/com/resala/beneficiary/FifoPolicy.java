package com.resala.beneficiary;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// oldest families first, one item for each family member
public class FifoPolicy implements DistributionPolicy {

    @Override
    public Map<Beneficiary, Integer> allocate(List<Beneficiary> people, int total) {
        List<Beneficiary> queue = new ArrayList<>(people);
        queue.sort((a, b) -> {
            int byDate = a.getRegisteredOn().compareTo(b.getRegisteredOn());
            if (byDate != 0) {
                return byDate;
            }
            return Long.compare(a.getId(), b.getId());
        });

        Map<Beneficiary, Integer> out = new LinkedHashMap<>();
        int left = total;
        for (Beneficiary b : queue) {
            if (left <= 0) {
                break;
            }
            int qty = Math.min(Math.max(1, b.getFamilySize()), left);
            out.put(b, qty);
            left -= qty;
        }
        return out;
    }

    @Override
    public String getName() { return "First come, first served"; }
}
