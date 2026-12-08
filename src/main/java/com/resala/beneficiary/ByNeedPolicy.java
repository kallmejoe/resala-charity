package com.resala.beneficiary;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Shares follow need: weight = need level x family size (largest-remainder rounding). */
public class ByNeedPolicy implements DistributionPolicy {

    @Override
    public Map<Beneficiary, Integer> allocate(List<Beneficiary> people, int total) {
        Map<Beneficiary, Integer> out = new LinkedHashMap<>();
        if (people.isEmpty() || total <= 0) {
            return out;
        }
        double weightSum = people.stream().mapToDouble(ByNeedPolicy::weight).sum();
        int given = 0;
        List<double[]> remainders = new ArrayList<>();
        for (int i = 0; i < people.size(); i++) {
            double exact = total * weight(people.get(i)) / weightSum;
            int qty = (int) Math.floor(exact);
            out.put(people.get(i), qty);
            given += qty;
            remainders.add(new double[]{exact - qty, i});
        }
        remainders.sort(Comparator.comparingDouble((double[] r) -> r[0]).reversed());
        for (int k = 0; k < total - given; k++) {
            Beneficiary b = people.get((int) remainders.get(k)[1]);
            out.merge(b, 1, Integer::sum);
        }
        out.values().removeIf(q -> q == 0);
        return out;
    }

    private static double weight(Beneficiary b) {
        return Math.max(1, b.getNeedLevel()) * Math.max(1, b.getFamilySize());
    }

    @Override
    public String getName() { return "By need"; }
}
