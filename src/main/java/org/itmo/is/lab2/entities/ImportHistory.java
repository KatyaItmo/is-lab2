package org.itmo.is.lab2.entities;

import jakarta.persistence.*;
import jakarta.validation.constraints.Min;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.itmo.is.lab2.converters.ZonedDateTimeConverter;
import org.itmo.is.lab2.entities.enums.ImportStatus;

import java.time.ZonedDateTime;

@Entity
@Table(name = "import_history")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ImportHistory {

    @Id
    @SequenceGenerator(name = "import_history_seq", sequenceName = "import_history_id_seq", allocationSize = 50)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "import_history_seq")
    private Integer id;

    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    private ImportStatus status;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "added_count")
    @Min(value = 0)
    private Integer addedCount;

    @Column(nullable = false, name = "created_at")
    @Convert(converter = ZonedDateTimeConverter.class)
    private ZonedDateTime createdAt;

    public ImportHistory(ImportStatus status, User user, Integer addedCount) {
        this.status = status;
        this.user = user;
        this.addedCount = (status == ImportStatus.SUCCESS) ? addedCount : null;
        this.createdAt = ZonedDateTime.now();
    }
}
