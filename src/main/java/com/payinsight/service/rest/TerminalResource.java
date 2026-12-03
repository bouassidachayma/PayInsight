package com.payinsight.service.rest;

import com.payinsight.business.PaymentBusinessService;
import com.payinsight.model.Terminal;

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

/** Resource /api/terminals (full CRUD). DELETE answers 409 while transactions reference the terminal. */
@Path("/terminals")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class TerminalResource {

    private final PaymentBusinessService business = new PaymentBusinessService();

    @GET
    public List<Terminal> list(@Context SecurityContext sc) {
        Access.admin(sc);
        return business.listTerminals();
    }

    @GET
    @Path("/{id}")
    public Terminal get(@PathParam("id") String id,
                                  @Context SecurityContext sc) {
        Access.admin(sc);
        return business.getTerminal(id);
    }

    @POST
    public Response create(Terminal terminal, @Context UriInfo uriInfo,
                                  @Context SecurityContext sc) {
        Access.admin(sc);
        Terminal created = business.createTerminal(terminal);
        return Response.created(uriInfo.getAbsolutePathBuilder().path(created.getId()).build())
                .entity(created)
                .build();
    }

    @PUT
    @Path("/{id}")
    public Terminal update(@PathParam("id") String id, Terminal terminal,
                                  @Context SecurityContext sc) {
        Access.admin(sc);
        return business.updateTerminal(id, terminal);
    }

    @DELETE
    @Path("/{id}")
    public Response delete(@PathParam("id") String id,
                                  @Context SecurityContext sc) {
        Access.admin(sc);
        business.deleteTerminal(id);
        return Response.noContent().build();
    }
}
