package com.payinsight.security;

/** Decides whether a request may be served over the connection it arrived on. */
public final class TransportPolicy {

    private TransportPolicy() {
    }

    /**
     * @param requireHttps  setting "require.https"
     * @param secureConnection  the request arrived over TLS
     * @param forwardedProto  value of X-Forwarded-Proto when a reverse proxy terminates TLS (may be null)
     */
    public static boolean isAcceptable(boolean requireHttps, boolean secureConnection, String forwardedProto) {
        if (!requireHttps) {
            return true;
        }
        return secureConnection || "https".equalsIgnoreCase(forwardedProto == null ? "" : forwardedProto.trim());
    }
}
