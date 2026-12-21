package com.resala.beneficiary;

import java.util.List;
import java.util.Map;

// strategy pattern: a way to split items between families
public interface DistributionPolicy {

    Map<Beneficiary, Integer> allocate(List<Beneficiary> people, int total);

    String getName();
}
