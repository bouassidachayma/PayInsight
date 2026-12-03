package com.payinsight.service.rest;

import com.payinsight.business.PaymentBusinessService;
import com.payinsight.exception.ValidationException;
import com.payinsight.model.Customer;
import com.payinsight.model.Transaction;
import com.payinsight.security.AuthUser;

import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.SecurityContext;

import java.util.List;

/**
 * Everything the mobile application may do. The customer is identified by the signed token, never by a request
 * parameter, so a customer can only ever see and create HIS OWN transactions.
 *
 *   GET  /api/me                      the customer's profile
 *   GET  /api/me/transactions         his transactions (?status=approved|pending|declined)
 *   POST /api/me/payments             {"merchantId":"M001","amount":"12.50"} -> 201 + the recorded transaction
 */
@Path("/me")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class MeResource {

    private final PaymentBusinessService business = new PaymentBusinessService();

    @GET
    public Customer profile(@Context SecurityContext sc) {
        AuthUser user = Access.customer(sc);
        return business.getCustomer(user.getCustomerId());
    }

    @GET
    @Path("/transactions")
    public List<Transaction> transactions(@QueryParam("status") String status, @Context SecurityContext sc) {
        AuthUser user = Access.customer(sc);
        return business.listCustomerTransactions(user.getCustomerId(), status == null || status.isBlank() ? null : status.trim());
    }

    @POST
    @Path("/payments")
    public Response pay(PaymentRequest request, @Context SecurityContext sc) {
        AuthUser user = Access.customer(sc);
        if (request == null) {
            throw new ValidationException("merchantId and amount are required.");
        }
        Transaction created = business.createMobilePayment(user.getCustomerId(), request.getMerchantId(), request.getAmount());
        return Response.status(201).entity(created).build();
    }
}
