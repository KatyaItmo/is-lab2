package org.itmo.is.lab2.entities;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "addresses")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Address {

    @Id
    @SequenceGenerator(name = "addresses_seq", sequenceName = "addresses_id_seq", allocationSize = 50)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "addresses_seq")
    private Integer id;

    @Column(nullable = false)
    private String street;

    @ManyToOne
    @JoinColumn(name = "town_id")
    private Location town;

    public Address(String street, Location town) {
        this.street = street;
        this.town = town;
    }
}