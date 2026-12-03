package com.payinsight.service.rest;

import com.payinsight.business.PaymentBusinessService;
import com.payinsight.model.ChannelStatistics;

import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.SecurityContext;

import java.util.List;

/** Monitoring figures for the dashboard: GET /api/stats/channels. */
@Path("/stats")
@Produces(MediaType.APPLICATION_JSON)
public class StatsResource {

    private final PaymentBusinessService business = new PaymentBusinessService();

    @GET
    @Path("/channels")
    public List<ChannelStatistics> channels(@Context SecurityContext sc) {
        Access.admin(sc);
        return business.channelStatistics();
    }
}
