package org.itmo.is.lab2.entities;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "locations")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Location {

    @Id
    @SequenceGenerator(name = "locations_seq", sequenceName = "locations_id_seq", allocationSize = 50)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "locations_seq")
    private Integer id;

    @Column(nullable = false)
    private Long x;

    @Column(nullable = false)
    private Integer y;

    @Column(nullable = false)
    private Integer z;

    public Location(Long x, Integer y, Integer z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }
}
