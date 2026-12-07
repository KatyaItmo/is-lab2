package org.itmo.is.lab2.exceptions;

import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

import java.util.Map;

@Provider
public class WebApplicationExceptionMapper implements ExceptionMapper<WebApplicationException> {

    @Override
    public Response toResponse(WebApplicationException exception) {
        int status = exception.getResponse() != null
                ? exception.getResponse().getStatus()
                : Response.Status.BAD_REQUEST.getStatusCode();

        String msg = exception.getMessage() != null ? exception.getMessage() : "request error";

        return Response.status(status)
                .type(MediaType.APPLICATION_JSON)
                .entity(Map.of("message", msg))
                .build();
    }
}