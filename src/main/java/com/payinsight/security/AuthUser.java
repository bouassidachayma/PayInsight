package com.payinsight.security;

import java.security.Principal;

/** The authenticated caller. For a CUSTOMER, customerId is the only customer whose data may be accessed. */
public final class AuthUser implements Principal {

    private final String username;
    private final Role role;
    private final String customerId;
    private final String displayName;

    public AuthUser(String username, Role role, String customerId, String displayName) {
        this.username = username;
        this.role = role;
        this.customerId = customerId;
        this.displayName = displayName;
    }

    @Override
    public String getName() {
        return username;
    }

    public String getUsername() {
        return username;
    }

    public Role getRole() {
        return role;
    }

    public String getCustomerId() {
        return customerId;
    }

    public String getDisplayName() {
        return displayName;
    }
}
