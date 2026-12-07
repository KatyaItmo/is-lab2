package org.itmo.is.lab2.entities.dtos;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.itmo.is.lab2.entities.enums.ImportStatus;

import java.time.OffsetDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ImportHistoryDto {

    private Integer id;
    private ImportStatus status;
    private String username;
    private Integer addedCount;
    private OffsetDateTime createdAt;
}