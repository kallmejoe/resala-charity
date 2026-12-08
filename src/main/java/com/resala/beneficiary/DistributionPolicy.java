package com.resala.beneficiary;

import java.util.List;
import java.util.Map;

/** STRATEGY: how a number of items is split between beneficiaries. */
public interface DistributionPolicy {

    Map<Beneficiary, Integer> allocate(List<Beneficiary> people, int total);

    String getName();
}
