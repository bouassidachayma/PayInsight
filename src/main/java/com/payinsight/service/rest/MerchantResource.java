package com.payinsight.service.rest;

import com.payinsight.business.PaymentBusinessService;
import com.payinsight.model.Merchant;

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

/** Resource /api/merchants (full CRUD). DELETE answers 409 while terminals or transactions reference the merchant. */
@Path("/merchants")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class MerchantResource {

    private final PaymentBusinessService business = new PaymentBusinessService();

    @GET
    public List<Merchant> list(@Context SecurityContext sc) {
        Access.adminOrCustomer(sc);
        return business.listMerchants();
    }

    @GET
    @Path("/{id}")
    public Merchant get(@PathParam("id") String id,
                                  @Context SecurityContext sc) {
        Access.adminOrCustomer(sc);
        return business.getMerchant(id);
    }

    @POST
    public Response create(Merchant merchant, @Context UriInfo uriInfo,
                                  @Context SecurityContext sc) {
        Access.admin(sc);
        Merchant created = business.createMerchant(merchant);
        return Response.created(uriInfo.getAbsolutePathBuilder().path(created.getId()).build())
                .entity(created)
                .build();
    }

    @PUT
    @Path("/{id}")
    public Merchant update(@PathParam("id") String id, Merchant merchant,
                                  @Context SecurityContext sc) {
        Access.admin(sc);
        return business.updateMerchant(id, merchant);
    }

    @DELETE
    @Path("/{id}")
    public Response delete(@PathParam("id") String id,
                                  @Context SecurityContext sc) {
        Access.admin(sc);
        business.deleteMerchant(id);
        return Response.noContent().build();
    }
}
