package com.payinsight.security;

/** A login account. Only a salted PBKDF2 hash of the password is stored, never the password. */
public class Account {

    private String username;
    private String passwordHash;
    private Role role;
    private String customerId;
    private String displayName;

    public Account(String username, String passwordHash, Role role, String customerId, String displayName) {
        this.username = username;
        this.passwordHash = passwordHash;
        this.role = role;
        this.customerId = customerId;
        this.displayName = displayName;
    }

    public String getUsername() { return username; }
    public String getPasswordHash() { return passwordHash; }
    public Role getRole() { return role; }
    public String getCustomerId() { return customerId; }
    public String getDisplayName() { return displayName; }

    public AuthUser toUser() {
        return new AuthUser(username, role, customerId, displayName);
    }
}
