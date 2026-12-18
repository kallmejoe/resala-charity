package com.resala.beneficiary;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Shares follow need: weight = need level x family size.
 * Each family first gets the whole part of its share; the items left over go one by one
 * to the families with the biggest fraction left (largest-remainder rounding).
 */
public class ByNeedPolicy implements DistributionPolicy {

    @Override
    public Map<Beneficiary, Integer> allocate(List<Beneficiary> people, int total) {
        Map<Beneficiary, Integer> out = new LinkedHashMap<>();
        if (people.isEmpty() || total <= 0) {
            return out;
        }

        double weightSum = 0;
        for (Beneficiary b : people) {
            weightSum += weight(b);
        }

        // 1. whole part of each share
        int n = people.size();
        int[] qty = new int[n];
        double[] fraction = new double[n];
        int given = 0;
        for (int i = 0; i < n; i++) {
            double exact = total * weight(people.get(i)) / weightSum;
            qty[i] = (int) Math.floor(exact);
            fraction[i] = exact - qty[i];
            given += qty[i];
        }

        // 2. hand out the leftover items, one each, biggest fraction first
        for (int left = total - given; left > 0; left--) {
            int best = 0;
            for (int i = 1; i < n; i++) {
                if (fraction[i] > fraction[best]) {
                    best = i;
                }
            }
            qty[best]++;
            fraction[best] = -1; // this family already got its extra item
        }

        // 3. keep only families that get something
        for (int i = 0; i < n; i++) {
            if (qty[i] > 0) {
                out.put(people.get(i), qty[i]);
            }
        }
        return out;
    }

    private static double weight(Beneficiary b) {
        return Math.max(1, b.getNeedLevel()) * Math.max(1, b.getFamilySize());
    }

    @Override
    public String getName() { return "By need"; }
}
