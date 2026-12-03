package com.payinsight.security;

/** Answer of a successful login: the token to send in "Authorization: Bearer ..." and who the caller is. */
public class LoginResult {

    private final String token;
    private final long expiresIn;
    private final String role;
    private final String customerId;
    private final String name;

    public LoginResult(String token, long expiresIn, String role, String customerId, String name) {
        this.token = token;
        this.expiresIn = expiresIn;
        this.role = role;
        this.customerId = customerId;
        this.name = name;
    }

    public String getToken() { return token; }
    public long getExpiresIn() { return expiresIn; }
    public String getRole() { return role; }
    public String getCustomerId() { return customerId; }
    public String getName() { return name; }
}
