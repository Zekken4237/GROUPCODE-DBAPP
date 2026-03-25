package models;

import java.sql.Date;

public class Admin {
    private final int adminId;
    private final String firstName;
    private final String lastName;
    private final String email;
    private final String role;
    private final String accountStatus;
    private final Date dateCreated;

    public Admin(int adminId, String firstName, String lastName, String email, String role, String accountStatus, Date dateCreated) {
        this.adminId = adminId;
        this.firstName = firstName;
        this.lastName = lastName;
        this.email = email;
        this.role = role;
        this.accountStatus = accountStatus;
        this.dateCreated = dateCreated;
    }

    public int getAdminId() {
        return adminId;
    }

    public String getFirstName() {
        return firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public String getEmail() {
        return email;
    }

    public String getRole() {
        return role;
    }

    public String getAccountStatus() {
        return accountStatus;
    }

    public Date getDateCreated() {
        return dateCreated;
    }
}
