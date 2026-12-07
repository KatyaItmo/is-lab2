package org.itmo.is.lab2.exceptions;

import jakarta.persistence.PersistenceException;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

import java.sql.SQLException;
import java.util.Map;

@Provider
public class PersistenceExceptionMapper implements ExceptionMapper<PersistenceException> {

    @Override
    public Response toResponse(PersistenceException exception) {
        if (isSerializationFailure(exception)) {
            return Response.status(Response.Status.CONFLICT)
                    .type(MediaType.APPLICATION_JSON)
                    .entity(Map.of("message", "transaction serialization conflict: concurrent modification or duplicate detected"))
                    .build();
        }

        String msg = exception.getMessage() != null ? exception.getMessage() : "database persistence error";
        return Response.status(Response.Status.BAD_REQUEST)
                .type(MediaType.APPLICATION_JSON)
                .entity(Map.of("message", msg))
                .build();
    }

    private boolean isSerializationFailure(Throwable throwable) {
        Throwable current = throwable;
        while (current != null) {
            if (current instanceof SQLException sqlEx && "40001".equals(sqlEx.getSQLState())) {
                return true;
            }
            String message = current.getMessage();
            if (message != null && message.contains("could not serialize access")) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }
}