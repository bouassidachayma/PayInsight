package com.payinsight.service.rest;

import com.payinsight.business.PaymentBusinessService;
import com.payinsight.dao.TransactionFilter;
import com.payinsight.exception.ValidationException;
import com.payinsight.model.Transaction;
import com.payinsight.model.ValidationResult;

import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.SecurityContext;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;

import java.math.BigDecimal;
import java.util.List;

/**
 * Resource /api/transactions.
 *
 *   GET    /api/transactions?channel=&status=&customerId=&merchantId=&minAmount=   200 list (filters optional)
 *   GET    /api/transactions/{id}                                                 200 | 404
 *   POST   /api/transactions                                                      201 + Location | 400 | 409
 *   PUT    /api/transactions/{id}                                                 200 | 400 | 404
 *   DELETE /api/transactions/{id}                                                 204 | 404
 *   POST   /api/transactions/validate    checks a transaction without saving it  200
 */
@Path("/transactions")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class TransactionResource {

    private final PaymentBusinessService business = new PaymentBusinessService();

    @GET
    public List<Transaction> list(@QueryParam("channel") String channel,
                                  @QueryParam("status") String status,
                                  @QueryParam("customerId") String customerId,
                                  @QueryParam("merchantId") String merchantId,
                                  @QueryParam("minAmount") String minAmount,
                                  @Context SecurityContext sc) {
        Access.admin(sc);

        TransactionFilter filter = new TransactionFilter()
                .channel(emptyToNull(channel))
                .status(emptyToNull(status))
                .customerId(emptyToNull(customerId))
                .merchantId(emptyToNull(merchantId));

        if (emptyToNull(minAmount) != null) {
            try {
                filter.minAmount(new BigDecimal(minAmount.trim()));
            } catch (NumberFormatException e) {
                throw new ValidationException("minAmount must be a number.");
            }
        }
        return business.listTransactions(filter);
    }

    @GET
    @Path("/{id}")
    public Transaction get(@PathParam("id") String id,
                                  @Context SecurityContext sc) {
        Access.admin(sc);
        return business.getTransaction(id);
    }

    @POST
    public Response create(Transaction transaction, @Context UriInfo uriInfo,
                                  @Context SecurityContext sc) {
        Access.admin(sc);
        Transaction created = business.createTransaction(transaction);
        return Response.created(uriInfo.getAbsolutePathBuilder().path(created.getId()).build())
                .entity(created)
                .build();
    }

    @PUT
    @Path("/{id}")
    public Transaction update(@PathParam("id") String id, Transaction transaction,
                                  @Context SecurityContext sc) {
        Access.admin(sc);
        return business.updateTransaction(id, transaction);
    }

    @DELETE
    @Path("/{id}")
    public Response delete(@PathParam("id") String id,
                                  @Context SecurityContext sc) {
        Access.admin(sc);
        business.deleteTransaction(id);
        return Response.noContent().build();
    }

    @POST
    @Path("/validate")
    public ValidationResult validate(Transaction transaction,
                                  @Context SecurityContext sc) {
        Access.admin(sc);
        return business.validateTransaction(transaction);
    }

    private static String emptyToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
