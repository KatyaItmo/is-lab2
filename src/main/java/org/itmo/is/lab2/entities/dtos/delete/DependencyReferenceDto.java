package org.itmo.is.lab2.entities.dtos.delete;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class DependencyReferenceDto {

    public enum DeleteResult {
        DELETED,
        NOT_FOUND,
        IN_USE
    }

    public enum EntityType {
        WORKER,
        ORGANIZATION,
        ORGANIZATION_OFFICIAL_ADDRESS,
        ORGANIZATION_POSTAL_ADDRESS,
        PERSON,
        ADDRESS,
        LOCATION,
        COORDINATES
    }

    private EntityType entityType;
    private Integer entityId;
    private Integer replacementId;

    public DependencyReferenceDto(EntityType entityType, Integer entityId) {
        this.entityType = entityType;
        this.entityId = entityId;
    }
}