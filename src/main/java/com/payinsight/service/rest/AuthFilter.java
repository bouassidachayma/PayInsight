package com.payinsight.service.rest;

import com.payinsight.config.AppSettings;
import com.payinsight.exception.AccessDeniedException;
import com.payinsight.exception.AuthenticationException;
import com.payinsight.security.AuthUser;
import com.payinsight.security.Security;
import com.payinsight.security.TransportPolicy;

import jakarta.annotation.Priority;
import jakarta.ws.rs.Priorities;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerRequestFilter;
import jakarta.ws.rs.core.SecurityContext;
import jakarta.ws.rs.ext.Provider;

import java.security.Principal;

/**
 * Runs before every REST call:
 *  1. optional HTTPS enforcement (setting require.https=true refuses plain HTTP),
 *  2. checks the "Authorization: Bearer ..." token, except for POST /api/auth/login,
 *  3. exposes the authenticated user to the resources through the SecurityContext.
 */
@Provider
@Priority(Priorities.AUTHENTICATION)
public class AuthFilter implements ContainerRequestFilter {

    private static final boolean REQUIRE_HTTPS = AppSettings.getBoolean("require.https", false);

    @Override
    public void filter(ContainerRequestContext request) {

        SecurityContext original = request.getSecurityContext();
        boolean secure = original != null && original.isSecure();
        if (!TransportPolicy.isAcceptable(REQUIRE_HTTPS, secure, request.getHeaderString("X-Forwarded-Proto"))) {
            throw new AccessDeniedException("HTTPS is required.");
        }

        String path = request.getUriInfo().getPath();
        if (path.startsWith("/")) {
            path = path.substring(1);
        }
        if ("POST".equals(request.getMethod()) && path.equals("auth/login")) {
            return;
        }

        String header = request.getHeaderString("Authorization");
        if (header == null || header.length() < 8 || !header.regionMatches(true, 0, "Bearer ", 0, 7)) {
            throw new AuthenticationException("Authentication required.");
        }
        AuthUser user = Security.authService().verifyToken(header.substring(7).trim());

        request.setSecurityContext(new SecurityContext() {
            @Override
            public Principal getUserPrincipal() {
                return user;
            }

            @Override
            public boolean isUserInRole(String role) {
                return user.getRole().name().equals(role);
            }

            @Override
            public boolean isSecure() {
                return secure;
            }

            @Override
            public String getAuthenticationScheme() {
                return "Bearer";
            }
        });
    }
}
