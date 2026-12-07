package org.itmo.is.lab2.entities.dtos;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.itmo.is.lab2.entities.enums.Position;
import org.itmo.is.lab2.entities.enums.Status;

import java.time.OffsetDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class WorkerDto {

    private Integer id;

    @NotBlank
    private String name;

    @NotNull
    private Integer coordinatesId;

    private OffsetDateTime creationTime;

    private Integer organizationId;

    @Min(value = 10_000)
    @Max(value = 10_000_000)
    private int salary;

    @DecimalMin(value = "0.0", inclusive = false)
    @DecimalMax(value = "10.0", inclusive = true)
    private float rating;

    @NotNull
    private OffsetDateTime startDate;

    private Position position;

    @NotNull
    private Status status;

    @NotNull
    private Integer personId;
}