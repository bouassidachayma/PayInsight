package com.payinsight.service.rest;

import com.payinsight.exception.AccessDeniedException;
import com.payinsight.exception.AuthenticationException;
import com.payinsight.security.AuthUser;
import com.payinsight.security.Role;

import jakarta.ws.rs.core.SecurityContext;
import java.security.Principal;

/** Authorization checks used at the top of every resource method. */
final class Access {

    private Access() {
    }

    static AuthUser user(SecurityContext context) {
        Principal principal = context == null ? null : context.getUserPrincipal();
        if (principal instanceof AuthUser) {
            return (AuthUser) principal;
        }
        throw new AuthenticationException("Authentication required.");
    }

    /** Dashboard operations: administrators only. */
    static AuthUser admin(SecurityContext context) {
        AuthUser user = user(context);
        if (user.getRole() != Role.ADMIN) {
            throw new AccessDeniedException("Administrator rights are required.");
        }
        return user;
    }

    /** Mobile application operations: a customer, tied to exactly one customer record. */
    static AuthUser customer(SecurityContext context) {
        AuthUser user = user(context);
        if (user.getRole() != Role.CUSTOMER || user.getCustomerId() == null) {
            throw new AccessDeniedException("This operation is reserved for customers.");
        }
        return user;
    }

    /** Non-sensitive reference data (merchants, error codes): administrators and customers. */
    static AuthUser adminOrCustomer(SecurityContext context) {
        AuthUser user = user(context);
        if (user.getRole() != Role.ADMIN && user.getRole() != Role.CUSTOMER) {
            throw new AccessDeniedException("Not allowed for this account.");
        }
        return user;
    }
}
