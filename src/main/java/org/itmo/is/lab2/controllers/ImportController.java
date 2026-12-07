package org.itmo.is.lab2.controllers;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.EntityPart;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.itmo.is.lab2.entities.dtos.ImportHistoryDto;
import org.itmo.is.lab2.services.AuthService;
import org.itmo.is.lab2.services.ImportService;

import java.io.InputStream;
import java.util.List;

@Path("/import")
@Produces(MediaType.APPLICATION_JSON)
@ApplicationScoped
public class ImportController {

    @Inject
    private ImportService importService;

    @Inject
    private AuthService authService;

    @POST
    @Consumes(MediaType.MULTIPART_FORM_DATA)
    public Response importCsv(
            @FormParam("file") EntityPart filePart,
            @HeaderParam(HttpHeaders.AUTHORIZATION) String authHeader
    ) {
        AuthService.SessionInfo session = resolveSession(authHeader);

        if (filePart == null) {
            throw new IllegalArgumentException("csv file is required");
        }

        String fileName = filePart.getFileName().orElse("");
        if (!fileName.toLowerCase().endsWith(".csv")) {
            throw new IllegalArgumentException("only .csv files are supported");
        }

        try (InputStream content = filePart.getContent()) {
            ImportHistoryDto result = importService.importWorkersFromCsv(content, session.userId());
            return Response.status(Response.Status.CREATED).entity(result).build();
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new RuntimeException("failed to read uploaded csv file: " + e.getMessage(), e);
        }
    }

    @GET
    @Path("/history")
    public Response getImportHistory(
            @QueryParam("page") @DefaultValue("0") int page,
            @QueryParam("size") @DefaultValue("10") int size,
            @HeaderParam(HttpHeaders.AUTHORIZATION) String authHeader
    ) {
        AuthService.SessionInfo session = resolveSession(authHeader);

        List<ImportHistoryDto> history = importService.getImportHistory(session.userId(), session.role(), page, size);
        long totalCount = importService.countImportHistory(session.userId(), session.role());

        return Response.ok(history)
                .header("total-count", totalCount)
                .build();
    }

    private AuthService.SessionInfo resolveSession(String authHeader) {
        String token = (authHeader != null && authHeader.startsWith("Bearer "))
                ? authHeader.substring(7).trim()
                : null;
        return authService.getSessionInfo(token)
                .orElseThrow(() -> new IllegalArgumentException("unauthorized or session expired"));
    }
}
