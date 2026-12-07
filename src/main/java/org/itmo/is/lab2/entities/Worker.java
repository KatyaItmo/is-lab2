package org.itmo.is.lab2.entities;

import jakarta.persistence.*;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.itmo.is.lab2.converters.ZonedDateTimeConverter;
import org.itmo.is.lab2.entities.enums.Position;
import org.itmo.is.lab2.entities.enums.Status;

import java.time.ZonedDateTime;

@Entity
@Table(name = "workers")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Worker {

    @Id
    @SequenceGenerator(name = "workers_seq", sequenceName = "workers_id_seq", allocationSize = 50)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "workers_seq")
    private Integer id;

    @Column(nullable = false)
    @NotBlank
    private String name;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "coordinates_id", nullable = false)
    private Coordinates coordinates;

    @Column(nullable = false, name = "creation_date")
    @Convert(converter = ZonedDateTimeConverter.class)
    private ZonedDateTime creationTime;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "organization_id")
    private Organization organization;

    @Column
    @Min(value = 1)
    private int salary;

    @Column(nullable = false)
    @DecimalMin(value = "0.0", inclusive = false)
    private float rating;

    @Column(nullable = false, name = "start_date")
    @Convert(converter = ZonedDateTimeConverter.class)
    private ZonedDateTime startDate;

    @Column
    @Enumerated(EnumType.STRING)
    private Position position;

    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    private Status status;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "person_id", nullable = false)
    private Person person;

    public Worker(String name, Coordinates coordinates, Organization organization, int salary, float rating, ZonedDateTime startDate, Position position, Status status, Person person) {
        this.name = name;
        this.coordinates = coordinates;
        this.creationTime = makeCreationTime();
        this.organization = organization;
        this.salary = salary;
        this.rating = rating;
        this.startDate = startDate;
        this.position = position;
        this.status = status;
        this.person = person;
    }

    private ZonedDateTime makeCreationTime() {
        return ZonedDateTime.now();
    }
}