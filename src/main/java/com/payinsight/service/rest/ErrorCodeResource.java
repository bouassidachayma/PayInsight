package com.payinsight.service.rest;

import com.payinsight.business.PaymentBusinessService;
import com.payinsight.model.ErrorCode;

import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.SecurityContext;

import java.util.List;

/** Read-only reference data: GET /api/error-codes. */
@Path("/error-codes")
@Produces(MediaType.APPLICATION_JSON)
public class ErrorCodeResource {

    private final PaymentBusinessService business = new PaymentBusinessService();

    @GET
    public List<ErrorCode> list(@Context SecurityContext sc) {
        Access.adminOrCustomer(sc);
        return business.listErrorCodes();
    }
}
