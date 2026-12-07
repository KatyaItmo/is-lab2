package org.itmo.is.lab2.entities;

import jakarta.persistence.*;
import jakarta.validation.constraints.Min;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.itmo.is.lab2.entities.enums.OrganizationType;

@Entity
@Table(name = "organizations")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Organization {

    @Id
    @SequenceGenerator(name = "organizations_seq", sequenceName = "organizations_id_seq", allocationSize = 50)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "organizations_seq")
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "official_address_id")
    private Address officialAddress;

    @Column(name = "annual_turnover", nullable = false)
    @Min(value = 1)
    private long annualTurnover;

    @Column(name = "employees_count")
    @Min(value = 1)
    private Integer employeesCount;

    @Column(nullable = false)
    @Min(value = 1)
    private Long rating;

    @Column
    @Enumerated(EnumType.STRING)
    private OrganizationType type;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "postal_address_id", nullable = false)
    private Address postalAddress;

    public Organization(Address officialAddress, long annualTurnover, Integer employeesCount, Long rating, OrganizationType type, Address postalAddress) {
        this.officialAddress = officialAddress;
        this.annualTurnover = annualTurnover;
        this.employeesCount = employeesCount;
        this.rating = rating;
        this.type = type;
        this.postalAddress = postalAddress;
    }
}