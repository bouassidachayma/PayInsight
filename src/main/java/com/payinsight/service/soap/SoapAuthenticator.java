package com.payinsight.service.soap;

import com.payinsight.exception.AccessDeniedException;
import com.payinsight.exception.AuthenticationException;
import com.payinsight.exception.PayInsightException;
import com.payinsight.security.AuthService;
import com.payinsight.security.AuthUser;
import com.payinsight.security.Role;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Map;

/**
 * Checks the HTTP Basic credentials sent with every SOAP call. Only AGENT (channel nodes) and ADMIN accounts may use
 * the SOAP service; customers use the REST API through the mobile application.
 * It works on a plain header map, so it can be tested without any SOAP runtime.
 */
public final class SoapAuthenticator {

    private SoapAuthenticator() {
    }

    public static AuthUser authenticate(AuthService auth, Map<String, List<String>> headers) {
        String[] credentials = parseBasic(headers);
        if (credentials == null) {
            throw new AuthenticationException("Authentication required: send HTTP Basic credentials.");
        }
        AuthUser user = auth.authenticateBasic(credentials[0], credentials[1].toCharArray());
        if (user.getRole() != Role.AGENT && user.getRole() != Role.ADMIN) {
            throw new AccessDeniedException("This account is not allowed to use the SOAP service.");
        }
        return user;
    }

    /** Returns {username, password} or null when the header is missing or malformed. */
    static String[] parseBasic(Map<String, List<String>> headers) {
        if (headers == null) {
            return null;
        }
        for (Map.Entry<String, List<String>> entry : headers.entrySet()) {
            if ("authorization".equalsIgnoreCase(entry.getKey()) && entry.getValue() != null) {
                for (String value : entry.getValue()) {
                    if (value != null && value.regionMatches(true, 0, "Basic ", 0, 6)) {
                        try {
                            String decoded = new String(Base64.getDecoder().decode(value.substring(6).trim()), StandardCharsets.UTF_8);
                            int colon = decoded.indexOf(':');
                            if (colon > 0) {
                                return new String[]{decoded.substring(0, colon), decoded.substring(colon + 1)};
                            }
                        } catch (IllegalArgumentException e) {
                            return null;
                        }
                    }
                }
            }
        }
        return null;
    }

    /** Used by the service to know whether a failure is an authentication problem. */
    public static boolean isSecurityProblem(PayInsightException e) {
        return e instanceof AuthenticationException || e instanceof AccessDeniedException;
    }
}
