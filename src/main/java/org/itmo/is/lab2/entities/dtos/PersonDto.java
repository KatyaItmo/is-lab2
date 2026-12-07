package org.itmo.is.lab2.entities.dtos;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.itmo.is.lab2.entities.enums.Color;
import org.itmo.is.lab2.entities.enums.Country;

import java.time.OffsetDateTime;

public class PersonDto {

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Short {
        private Integer id;
        private String passportId;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Full {
        private Integer id;

        @NotNull
        private Color eyeColor;

        private Color hairColor;

        @NotNull
        private Integer locationId;

        @NotNull
        private OffsetDateTime birthday;

        @NotNull
        @Min(value = 50)
        @Max(value = 250)
        private Integer height;

        @NotBlank
        @Size(min = 8, max = 20)
        private String passportId;

        private Country nationality;
    }
}
