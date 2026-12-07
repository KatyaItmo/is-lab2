package org.itmo.is.lab2.entities;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "coordinates")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Coordinates {

    @Id
    @SequenceGenerator(name = "coordinates_seq", sequenceName = "coordinates_id_seq", allocationSize = 50)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "coordinates_seq")
    private Integer id;

    @Column(nullable = false)
    private Double x;

    @Column(nullable = false)
    private int y;

    public Coordinates(Double x, int y) {
        this.x = x;
        this.y = y;
    }
}