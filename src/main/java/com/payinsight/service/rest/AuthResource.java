package com.payinsight.service.rest;

import com.payinsight.exception.ValidationException;
import com.payinsight.security.LoginResult;
import com.payinsight.security.Security;

import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

/**
 * POST /api/auth/login  {"username":"...","password":"..."}
 *   200 {"token":"...","expiresIn":28800,"role":"ADMIN|CUSTOMER","customerId":...,"name":"..."}
 *   401 wrong credentials, 429 too many failed attempts.
 * Send the token afterwards as  "Authorization: Bearer <token>".
 */
@Path("/auth")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class AuthResource {

    @POST
    @Path("/login")
    public LoginResult login(LoginRequest request) {
        if (request == null || request.getUsername() == null || request.getPassword() == null) {
            throw new ValidationException("username and password are required.");
        }
        return Security.authService().login(request.getUsername(), request.getPassword().toCharArray());
    }
}
