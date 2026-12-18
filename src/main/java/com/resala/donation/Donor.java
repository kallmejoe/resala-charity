package com.resala.donation;

/** A person or organisation that donates. userId links the donor to a login account (0 = none). */
public class Donor {

    private long id;
    private long userId;
    private String name;
    private String email;
    private String phone;

    public Donor(long id, long userId, String name, String email, String phone) {
        this.id = id;
        this.userId = userId;
        this.name = name;
        this.email = email;
        this.phone = phone;
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }
    public long getUserId() { return userId; }
    public void setUserId(long userId) { this.userId = userId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    @Override
    public String toString() {
        return name + " (#" + id + ")";
    }
}
