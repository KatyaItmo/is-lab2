package org.itmo.is.lab2.configs;

import jakarta.inject.Inject;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerRequestFilter;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.Provider;
import org.itmo.is.lab2.services.AuthService;

import java.io.IOException;
import java.util.Map;
import java.util.Optional;

@Provider
public class AuthFilter implements ContainerRequestFilter {

    public static final String SESSION_INFO_PROPERTY = "sessionInfo";

    @Inject
    private AuthService authService;

    @Override
    public void filter(ContainerRequestContext requestContext) throws IOException {
        if ("OPTIONS".equalsIgnoreCase(requestContext.getMethod())) {
            return;
        }

        String path = requestContext.getUriInfo().getPath();
        if (path.endsWith("/auth/login") || path.endsWith("/auth/register")
                || path.equals("auth/login") || path.equals("auth/register")) {
            return;
        }

        String authHeader = requestContext.getHeaderString(HttpHeaders.AUTHORIZATION);
        String token = null;
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            token = authHeader.substring(7).trim();
        }

        Optional<AuthService.SessionInfo> sessionOpt = authService.getSessionInfo(token);
        if (sessionOpt.isEmpty()) {
            requestContext.abortWith(
                    Response.status(Response.Status.UNAUTHORIZED)
                            .type(MediaType.APPLICATION_JSON)
                            .entity(Map.of("message", "forbidden: unauthorized or session expired"))
                            .build()
            );
        }
    }
}