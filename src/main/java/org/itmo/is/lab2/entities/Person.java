package org.itmo.is.lab2.entities;

import jakarta.persistence.*;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.itmo.is.lab2.converters.ZonedDateTimeConverter;
import org.itmo.is.lab2.entities.enums.Color;
import org.itmo.is.lab2.entities.enums.Country;

import java.time.ZonedDateTime;

@Entity
@Table(name = "persons")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Person {

    @Id
    @SequenceGenerator(name = "persons_seq", sequenceName = "persons_id_seq", allocationSize = 50)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "persons_seq")
    private Integer id;

    @Column(nullable = false, name = "eye_color")
    @Enumerated(EnumType.STRING)
    private Color eyeColor;

    @Column(name = "hair_color")
    @Enumerated(EnumType.STRING)
    private Color hairColor;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "location_id", nullable = false)
    private Location location;

    @Column(nullable = false)
    @Convert(converter = ZonedDateTimeConverter.class)
    private ZonedDateTime birthday;

    @Column(nullable = false)
    @Min(value = 1)
    private Integer height;

    @Column(nullable = false, name = "passport_id")
    @NotBlank
    @Size(min = 8)
    private String passportID;

    @Column
    @Enumerated(EnumType.STRING)
    private Country nationality;

    public Person(Color eyeColor, Color hairColor, Location location, ZonedDateTime birthday, Integer height, String passportID, Country nationality) {
        this.eyeColor = eyeColor;
        this.hairColor = hairColor;
        this.location = location;
        this.birthday = birthday;
        this.height = height;
        this.passportID = passportID;
        this.nationality = nationality;
    }
}