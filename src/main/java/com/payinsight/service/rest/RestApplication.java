package com.payinsight.service.rest;

import jakarta.ws.rs.ApplicationPath;
import org.glassfish.jersey.server.ResourceConfig;

/** REST entry point: every resource is available under /api. */
@ApplicationPath("/api")
public class RestApplication extends ResourceConfig {

    public RestApplication() {

        register(AuthFilter.class);
        register(SecurityHeadersFilter.class);
        register(AuthResource.class);
        register(MeResource.class);
        register(TransactionResource.class);
        register(CustomerResource.class);
        register(MerchantResource.class);
        register(TerminalResource.class);
        register(ErrorCodeResource.class);
        register(StatsResource.class);

        register(ApiExceptionMappers.Unauthenticated.class);
        register(ApiExceptionMappers.Forbidden.class);
        register(ApiExceptionMappers.TooMany.class);
        register(ApiExceptionMappers.Validation.class);
        register(ApiExceptionMappers.NotFound.class);
        register(ApiExceptionMappers.Conflict.class);
        register(ApiExceptionMappers.Internal.class);
        register(ApiExceptionMappers.Web.class);
    }
}
