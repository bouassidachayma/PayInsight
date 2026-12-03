package com.payinsight.service.rest;

import com.payinsight.business.PaymentBusinessService;
import com.payinsight.model.Customer;

import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.SecurityContext;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;

import java.util.List;

/** Resource /api/customers (full CRUD). DELETE answers 409 while the customer still has transactions. */
@Path("/customers")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class CustomerResource {

    private final PaymentBusinessService business = new PaymentBusinessService();

    @GET
    public List<Customer> list(@Context SecurityContext sc) {
        Access.admin(sc);
        return business.listCustomers();
    }

    @GET
    @Path("/{id}")
    public Customer get(@PathParam("id") String id,
                                  @Context SecurityContext sc) {
        Access.admin(sc);
        return business.getCustomer(id);
    }

    @POST
    public Response create(Customer customer, @Context UriInfo uriInfo,
                                  @Context SecurityContext sc) {
        Access.admin(sc);
        Customer created = business.createCustomer(customer);
        return Response.created(uriInfo.getAbsolutePathBuilder().path(created.getId()).build())
                .entity(created)
                .build();
    }

    @PUT
    @Path("/{id}")
    public Customer update(@PathParam("id") String id, Customer customer,
                                  @Context SecurityContext sc) {
        Access.admin(sc);
        return business.updateCustomer(id, customer);
    }

    @DELETE
    @Path("/{id}")
    public Response delete(@PathParam("id") String id,
                                  @Context SecurityContext sc) {
        Access.admin(sc);
        business.deleteCustomer(id);
        return Response.noContent().build();
    }
}
