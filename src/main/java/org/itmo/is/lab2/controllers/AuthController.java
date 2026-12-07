package org.itmo.is.lab2.controllers;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.itmo.is.lab2.entities.dtos.UserDto;
import org.itmo.is.lab2.services.AuthService;

import java.util.Map;

@Path("/auth")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@ApplicationScoped
public class AuthController {

    @Inject
    private AuthService authService;

    @POST
    @Path("/register")
    public Response register(@Valid UserDto.RegisterRequest dto) {
        AuthService.AuthResult result = authService.register(dto);
        return Response.status(Response.Status.CREATED)
                .entity(Map.of(
                        "token", result.token(),
                        "id", result.user().getId(),
                        "username", result.user().getUsername(),
                        "role", result.user().getRole()
                ))
                .build();
    }

    @POST
    @Path("/login")
    public Response login(@Valid UserDto.LoginRequest dto) {
        AuthService.AuthResult result = authService.login(dto);
        return Response.ok(Map.of(
                        "token", result.token(),
                        "id", result.user().getId(),
                        "username", result.user().getUsername(),
                        "role", result.user().getRole()
                ))
                .build();
    }

    @POST
    @Path("/logout")
    public Response logout(@HeaderParam(HttpHeaders.AUTHORIZATION) String authHeader) {
        String token = extractBearerToken(authHeader);
        authService.logout(token);
        return Response.ok(Map.of("message", "logged out successfully")).build();
    }

    private String extractBearerToken(String authHeader) {
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            return authHeader.substring(7).trim();
        }
        return null;
    }
}