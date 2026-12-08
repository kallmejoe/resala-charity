package com.resala.beneficiary;

import com.resala.admin.NeedType;

import java.time.LocalDate;

/** A family or person Resala helps. needLevel: 1 (low) to 5 (urgent). */
public class Beneficiary {

    private long id;
    private String name;
    private int familySize;
    private NeedType needType;
    private int needLevel;
    private LocalDate registeredOn;

    public Beneficiary(long id, String name, int familySize, NeedType needType, int needLevel, LocalDate registeredOn) {
        this.id = id;
        this.name = name;
        this.familySize = familySize;
        this.needType = needType;
        this.needLevel = needLevel;
        this.registeredOn = registeredOn;
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public int getFamilySize() { return familySize; }
    public void setFamilySize(int familySize) { this.familySize = familySize; }
    public NeedType getNeedType() { return needType; }
    public void setNeedType(NeedType needType) { this.needType = needType; }
    public int getNeedLevel() { return needLevel; }
    public void setNeedLevel(int needLevel) { this.needLevel = needLevel; }
    public LocalDate getRegisteredOn() { return registeredOn; }

    @Override
    public String toString() {
        return name + " (#" + id + ")";
    }
}
