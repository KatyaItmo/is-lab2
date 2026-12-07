package org.itmo.is.lab2.entities.dtos;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.itmo.is.lab2.entities.enums.OrganizationType;

public class OrganizationDto {

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Short {
        private Integer id;
        private OrganizationType type;
        private long annualTurnover;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Full {
        private Integer id;

        private Integer officialAddressId;

        @NotNull
        @Min(value = 100_000)
        @Max(value = 100_000_000_000L)
        private long annualTurnover;

        @Min(value = 1)
        private Integer employeesCount;

        @NotNull
        @Min(value = 1)
        @Max(value = 10)
        private Long rating;

        private OrganizationType type;

        @NotNull
        private Integer postalAddressId;
    }
}
