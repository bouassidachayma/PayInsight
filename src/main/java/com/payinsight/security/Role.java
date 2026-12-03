package com.payinsight.security;

/** ADMIN: dashboard and full REST access. CUSTOMER: own data through the mobile app only. AGENT: SOAP nodes (channel agents). */
public enum Role {
    ADMIN, CUSTOMER, AGENT
}
